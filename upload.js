#!/usr/bin/env node
/**
 * upload.js — upload seluruh proyek ini ke GitHub (tanpa git, tanpa dependency).
 * Hanya butuh Node.js 18+ (Termux: pkg install nodejs).
 *
 * Pakai:
 *   export GITHUB_TOKEN=ghp_xxx          # token dengan scope "repo"
 *   node upload.js <username/repo> [branch]
 *   contoh: node upload.js snowi/smartpanel main
 *
 * Repo dibuat otomatis (private) jika belum ada.
 * Setelah selesai, GitHub Actions otomatis build APK (tab Actions -> Artifacts).
 */
const fs = require("fs");
const path = require("path");

const token = process.env.GITHUB_TOKEN;
const [repoArg, branch = "main"] = process.argv.slice(2);
if (!token || !repoArg || !repoArg.includes("/")) {
  console.log("Pakai: GITHUB_TOKEN=xxx node upload.js <username/repo> [branch]");
  process.exit(1);
}
const [owner, repo] = repoArg.split("/");
const API = "https://api.github.com";
const IGNORE = new Set([".git", "node_modules", "build", ".gradle", ".idea", "local.properties"]);

async function gh(method, url, body) {
  const res = await fetch(API + url, {
    method,
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: "application/vnd.github+json",
      "Content-Type": "application/json",
      "User-Agent": "smartpanel-upload",
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let json = null;
  try { json = JSON.parse(text); } catch {}
  if (!res.ok && res.status !== 404) throw new Error(`${method} ${url} -> ${res.status} ${text}`);
  return { status: res.status, json };
}

function walk(dir, base = dir, out = []) {
  for (const f of fs.readdirSync(dir)) {
    if (IGNORE.has(f)) continue;
    const p = path.join(dir, f);
    if (fs.statSync(p).isDirectory()) walk(p, base, out);
    else out.push(path.relative(base, p).split(path.sep).join("/"));
  }
  return out;
}

(async () => {
  const me = await gh("GET", "/user");
  console.log("Login sebagai:", me.json.login);

  const exists = await gh("GET", `/repos/${owner}/${repo}`);
  if (exists.status === 404) {
    console.log("Membuat repo baru...");
    const create = me.json.login.toLowerCase() === owner.toLowerCase()
      ? await gh("POST", "/user/repos", { name: repo, private: true })
      : await gh("POST", `/orgs/${owner}/repos`, { name: repo, private: true });
    if (create.status >= 300) throw new Error("Gagal membuat repo: " + JSON.stringify(create.json));
  }

  // Repo kosong tidak punya commit; seed dulu lewat Contents API.
  const ref = await gh("GET", `/repos/${owner}/${repo}/git/ref/heads/${branch}`);
  let parent = null;
  if (ref.status === 404) {
    console.log("Inisialisasi branch", branch);
    await gh("PUT", `/repos/${owner}/${repo}/contents/.init`, {
      message: "init", content: Buffer.from("init").toString("base64"), branch,
    });
    const r2 = await gh("GET", `/repos/${owner}/${repo}/git/ref/heads/${branch}`);
    parent = r2.json.object.sha;
  } else parent = ref.json.object.sha;

  const root = __dirname;
  const files = walk(root).filter((f) => f !== "upload.js" || true);
  const tree = [];
  let n = 0;
  for (const f of files) {
    const blob = await gh("POST", `/repos/${owner}/${repo}/git/blobs`, {
      content: fs.readFileSync(path.join(root, f)).toString("base64"),
      encoding: "base64",
    });
    tree.push({ path: f, mode: "100644", type: "blob", sha: blob.json.sha });
    process.stdout.write(`\r[${++n}/${files.length}] ${f.slice(-50).padEnd(50)}`);
  }
  console.log();

  const t = await gh("POST", `/repos/${owner}/${repo}/git/trees`, { tree });
  const c = await gh("POST", `/repos/${owner}/${repo}/git/commits`, {
    message: "Upload Smart Panel", tree: t.json.sha, parents: [parent],
  });
  await gh("PATCH", `/repos/${owner}/${repo}/git/refs/heads/${branch}`, { sha: c.json.sha, force: true });

  console.log(`\nSelesai! https://github.com/${owner}/${repo}`);
  console.log(`Build APK: https://github.com/${owner}/${repo}/actions`);
})().catch((e) => { console.error("\nERROR:", e.message); process.exit(1); });

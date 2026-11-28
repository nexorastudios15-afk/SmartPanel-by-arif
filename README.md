# Smart Panel

Panel samping untuk Android (mirip Transsion Smart Panel): futuristik, minimalis, dan anti-kill.

## Fitur
- Onboarding izin otomatis saat pertama dibuka (tampil di atas aplikasi, notifikasi, abaikan optimasi baterai).
- Tombol ON/OFF di menu utama. Saat ON muncul garis di tepi layar.
- Geser garis ke arah dalam layar (kiri → kanan, atau kanan → kiri) untuk membuka panel.
- Panel aplikasi bergaya roda: atas/bawah memudar, tengah jelas. Bisa di-scroll.
- Tombol **+** di bawah panel untuk memilih aplikasi (centang lalu Selesai).
- Tap aplikasi → buka. **Tekan lama** → menu: Freeform, Freeform potret, Layar penuh, Keluar (tutup app), Hapus dari panel.
- Freeform default **mati** (layar penuh); bisa dihidupkan di Pengaturan atau per aplikasi lewat menu.
- Tab **Klip**: seret teks/file ke panel untuk menyimpan; tap untuk menyalin/membuka; geser kiri/kanan untuk menghapus. Tombol + di tab ini menempel isi clipboard.
- Garis `---` di atas panel: tekan dan seret untuk memindah posisi panel (atas/tengah/bawah).
- Pengaturan: sisi layar, lebar/tinggi garis (5–120 dp), lebar/tinggi panel (5–120; lebar 1 satuan = 3 dp, tinggi 1 satuan = 5 dp), aplikasi per baris (1–3), freeform.
- Anti-kill: foreground service, START_STICKY, restart otomatis via alarm, auto start saat boot, watchdog JobScheduler tiap 15 menit.

## Build lewat GitHub (tanpa Android Studio)
1. Buat token GitHub (Settings → Developer settings → Tokens, scope `repo`).
2. Di Termux:
   ```bash
   pkg install nodejs unzip
   unzip SmartPanel.zip && cd SmartPanel
   export GITHUB_TOKEN=ghp_xxxxx
   node upload.js usernameKamu/smartpanel main
   ```
   Repo dibuat otomatis (private) bila belum ada.
3. Buka `https://github.com/usernameKamu/smartpanel/actions`, tunggu build hijau.
4. Unduh artifact **SmartPanel-debug** (isinya `app-debug.apk`), install.

Build ulang kapan saja: jalankan `node upload.js ...` lagi, atau Actions → Run workflow.

## Catatan penting (batasan Android)
- **Freeform** butuh Opsi Pengembang: aktifkan *Aktifkan jendela freeform* dan *Paksa aktivitas dapat diubah ukurannya*, lalu reboot. Jika ROM tidak mendukung, aplikasi tetap terbuka layar penuh.
- **Keluar (tutup app)** memakai `killBackgroundProcesses`; hanya efektif untuk app yang sudah di latar belakang.
- **Drag & drop** dari aplikasi lain hanya bekerja jika aplikasi sumber mengirim drag global (teks terseleksi di banyak app, file dari file manager tertentu). File disimpan sebagai tautan, jadi bisa gagal dibuka bila izin sumber sudah hilang.
- Di Infinix/Transsion: aktifkan juga *Autostart* dan kunci aplikasi di Recent (ikon gembok) supaya tidak dibersihkan oleh pembersih memori.
- Build ini bertipe debug (ditandatangani otomatis, bisa langsung diinstal).

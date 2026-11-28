package com.snowi.smartpanel

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/** Periodic watchdog: restarts the panel service if the system killed it. */
class KeepAliveJob : JobService() {
    override fun onStartJob(p: JobParameters?): Boolean {
        if (Prefs(this).enabled) PanelService.start(this)
        return false
    }
    override fun onStopJob(p: JobParameters?) = true

    companion object {
        fun schedule(c: Context) {
            val js = c.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            val info = JobInfo.Builder(4242, ComponentName(c, KeepAliveJob::class.java))
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build()
            js.schedule(info)
        }
        fun cancel(c: Context) {
            (c.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler).cancel(4242)
        }
    }
}

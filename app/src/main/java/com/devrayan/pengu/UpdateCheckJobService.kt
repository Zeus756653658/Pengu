package com.devrayan.pengu

import android.annotation.SuppressLint
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.devrayan.pengu.util.PreferenceUtil
import com.devrayan.pengu.util.UpdateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Periodically checks GitHub Releases & optional custom Beta Backend in the background and fires
 * a system App Notification whenever a newer Pengu version is pushed.
 */
@SuppressLint("SpecifyJobSchedulerIdRange")
class UpdateCheckJobService : JobService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (!PreferenceUtil.isAutoUpdateEnabled()) {
            jobFinished(params, false)
            return false
        }
        activeJob?.cancel()
        activeJob =
            serviceScope.launch {
                val failed =
                    runCatching { UpdateUtil.checkAndNotifyForUpdate(applicationContext) }
                        .isFailure
                jobFinished(params, failed)
            }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        return true
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 4109
        private const val PERIODIC_INTERVAL_MS = 15L * 60L * 1000L

        fun schedule(context: Context) {
            runCatching {
                val scheduler =
                    context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                        ?: return
                if (scheduler.allPendingJobs.any { it.id == JOB_ID }) return
                val component = ComponentName(context, UpdateCheckJobService::class.java)
                val info =
                    JobInfo.Builder(JOB_ID, component)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPeriodic(PERIODIC_INTERVAL_MS)
                        .build()
                scheduler.schedule(info)
            }
        }
    }
}

package app.synckai.android.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import app.synckai.android.container
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val JOB = 1

/** Plus court que la journée que dure une lecture : un échec est retenté le jour même, et rien n'est relu entre-temps. */
private const val PERIOD_MS = 6 * 3_600_000L

/** Cherche les suites annoncées sans que l'application soit ouverte. */
class SequelJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = container
        app.scope.launch {
            app.account.account.filterNotNull().first()
            if (app.settings.filterNotNull().first().sequelNotification) app.announced.refresh()?.join()
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    companion object {
        /** Perdue au redémarrage du téléphone, la tâche est reprogrammée au démarrage de l'application, que ses deux services relancent. */
        fun schedule(context: Context) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (jobs.getPendingJob(JOB) == null) jobs.schedule(JobInfo.Builder(JOB, ComponentName(context, SequelJob::class.java)).setPeriodic(PERIOD_MS).build())
        }
    }
}

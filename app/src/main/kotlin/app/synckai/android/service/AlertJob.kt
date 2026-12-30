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

private const val PERIOD_MS = 3_600_000L

/** Cherche les épisodes sortis, une fois par jour les suites annoncées, tient le widget à jour et fait la copie de la semaine, sans que l'application soit ouverte. */
class AlertJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = container
        app.scope.launch {
            app.session.filterNotNull().first()
            val settings = app.settings.filterNotNull().first()
            app.alerts.check(settings, System.currentTimeMillis())
            // La liste lue dans la journée n'est pas relue
            if (settings.sequelNotification) app.announced.refresh()?.join()
            app.widgets.refresh()
            app.autoCopy.copyIfDue(System.currentTimeMillis())
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    companion object {
        /** Perdue au redémarrage du téléphone, la tâche est reprogrammée au démarrage de l'application, que ses deux services relancent. */
        fun schedule(context: Context) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            val pending = jobs.getPendingJob(JOB)
            // Déjà programmée comme aujourd'hui, et non par une version précédente
            if (pending?.requiredNetwork != null && pending.intervalMillis == PERIOD_MS) return
            // Sans réseau, rien à lire : le widget se redessine de lui-même, à l'heure d'un épisode et à minuit
            jobs.schedule(JobInfo.Builder(JOB, ComponentName(context, AlertJob::class.java)).setPeriodic(PERIOD_MS).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build())
        }
    }
}

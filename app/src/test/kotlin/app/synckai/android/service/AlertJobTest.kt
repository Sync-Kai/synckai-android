package app.synckai.android.service

import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AlertJobTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val jobs = app.getSystemService(JobScheduler::class.java)

    /** Le téléphone garde la tâche d'une version à l'autre : celle d'avant partait aussi sans réseau. */
    @Test fun waitsForTheNetworkEvenAfterAnUpdate() {
        jobs.schedule(JobInfo.Builder(1, ComponentName(app, AlertJob::class.java)).setPeriodic(3_600_000L).build())
        AlertJob.schedule(app)
        val job = jobs.allPendingJobs.single()
        assertNotNull(job.requiredNetwork)
        assertEquals(3_600_000L, job.intervalMillis)
    }
}

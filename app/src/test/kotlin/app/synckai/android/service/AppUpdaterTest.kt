package app.synckai.android.service

import android.app.Activity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdaterTest {
    private val play = FakeAppUpdateManager(ApplicationProvider.getApplicationContext())
    private var refused = 0
    private val updater = AppUpdater(play) { refused = it }
    private val launcher = object : ActivityResultLauncher<IntentSenderRequest>() {
        override val contract: ActivityResultContract<IntentSenderRequest, *> = ActivityResultContracts.StartIntentSenderForResult()
        override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit
        override fun unregister() = Unit
    }

    private fun check(pressed: Boolean = false) {
        updater.check(launcher, refused, pressed)
        ShadowLooper.idleMainLooper()
    }

    @Test fun nothingNew() {
        check()
        assertFalse(play.isConfirmationDialogVisible)
        assertEquals(UpdateState(), updater.state.value)
    }

    @Test fun downloadsThenRestartsOnAPress() {
        play.setUpdateAvailable(2000)
        check()
        assertTrue(play.isConfirmationDialogVisible)
        play.userAcceptsUpdate()
        updater.answered(Activity.RESULT_OK)
        play.downloadStarts()
        ShadowLooper.idleMainLooper()
        assertEquals(UpdateState(UpdateStep.DOWNLOADING), updater.state.value)
        play.downloadCompletes()
        ShadowLooper.idleMainLooper()
        assertEquals(UpdateState(UpdateStep.READY), updater.state.value)
        assertFalse("jamais sans un appui", play.isInstallSplashScreenVisible)
        updater.later()
        check()
        assertEquals("le bandeau ne revient pas", UpdateState(UpdateStep.READY, later = true), updater.state.value)
        updater.restart()
        assertTrue(play.isInstallSplashScreenVisible)
    }

    @Test fun aRefusedVersionIsNotOfferedAgain() {
        play.setUpdateAvailable(2000)
        check()
        play.userRejectsUpdate()
        updater.answered(Activity.RESULT_CANCELED)
        assertEquals(2000, refused)
        // Une nouvelle ouverture de l'application
        val next = AppUpdater(play) {}
        next.check(launcher, refused)
        ShadowLooper.idleMainLooper()
        assertFalse(play.isConfirmationDialogVisible)
        assertEquals("elle reste proposée dans les réglages", UpdateStep.NEW, next.state.value.step)
        next.check(launcher, refused, pressed = true)
        ShadowLooper.idleMainLooper()
        assertTrue(play.isConfirmationDialogVisible)
    }

    @Test fun theNextVersionIsOffered() {
        refused = 2000
        play.setUpdateAvailable(2001)
        check()
        assertTrue(play.isConfirmationDialogVisible)
    }
}

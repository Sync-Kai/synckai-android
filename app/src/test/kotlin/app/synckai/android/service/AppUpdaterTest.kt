package app.synckai.android.service

import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.SyncKaiApp
import app.synckai.android.data.Release
import app.synckai.android.data.ReleaseSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr")
class AppUpdaterTest {
    private val app = ApplicationProvider.getApplicationContext<SyncKaiApp>()
    private var refused = 0
    private var asked = 0
    private var opened = 0
    private var latest: Release? = Release(90_000, "https://github.com/apk", 4)
    private var file = "abcd"
    private val source = object : ReleaseSource {
        override suspend fun latest() = this@AppUpdaterTest.latest.also { asked++ }
        override fun open(release: Release): InputStream {
            opened++
            return file.byteInputStream()
        }
    }

    private fun updater(version: Int? = 89_000) = AppUpdater(app, CoroutineScope(Dispatchers.Unconfined), version, source) { refused = it }
    private fun AppUpdater.step() = state.value.step

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < end) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
        assertTrue(condition())
    }

    @Test fun nothingNew() {
        latest = Release(89_000, "https://github.com/apk", 4)
        val updater = updater()
        updater.check(refused)
        updater.check(refused)
        assertEquals(UpdateState(), updater.state.value)
        assertEquals("une demande par heure au plus", 1, asked)
    }

    @Test fun withoutAnAnswerTheNextOpeningAsksAgain() {
        latest = null
        val updater = updater()
        updater.check(refused)
        updater.check(refused)
        assertEquals(2, asked)
        assertEquals(UpdateState(), updater.state.value)
    }

    @Test fun aTestVersionIsNeverReplaced() {
        updater(version = null).check(refused)
        assertEquals(0, asked)
    }

    @Test fun downloadsOnAPressAndInstallsOnAnother() {
        val updater = updater()
        updater.check(refused)
        assertEquals(UpdateState(UpdateStep.NEW), updater.state.value)
        assertEquals("rien sans un appui", 0, opened)
        updater.advance()
        waitFor { updater.step() == UpdateStep.READY }
        assertEquals(1, opened)
        assertFalse("l'installation attend un appui", AppUpdater.marker(app).exists())
        updater.advance()
        assertTrue(AppUpdater.marker(app).exists())
        updater.installed(PackageInstaller.STATUS_FAILURE_ABORTED)
        assertEquals("dire non à Android n'est pas une erreur", UpdateStep.NEW, updater.step())
        assertFalse(AppUpdater.marker(app).exists())
        updater.installed(PackageInstaller.STATUS_FAILURE_CONFLICT)
        assertEquals(UpdateStep.FAILED, updater.step())
    }

    @Test fun aCutDownloadIsNotInstalled() {
        file = "ab"
        val updater = updater()
        updater.check(refused)
        updater.advance()
        waitFor { updater.step() == UpdateStep.FAILED }
        file = "abcd"
        updater.advance()
        waitFor { updater.step() == UpdateStep.READY }
    }

    @Test fun aRefusedVersionStaysInTheSettings() {
        val updater = updater()
        updater.check(refused)
        updater.later()
        assertEquals(90_000, refused)
        // Une nouvelle ouverture de l'application
        val next = updater()
        next.check(refused)
        assertEquals(UpdateState(UpdateStep.NEW, later = true), next.state.value)
        latest = Release(91_000, "https://github.com/apk", 4)
        val after = updater()
        after.check(refused)
        assertEquals("la suivante est proposée", UpdateState(UpdateStep.NEW), after.state.value)
    }

    @Test fun theNewVersionSaysItIsThere() {
        fun wake() = UpdateReceiver().onReceive(app, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        fun shown() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.map { it.extras.getString("android.title") }
        wake()
        assertEquals("installée autrement", emptyList<String>(), shown())
        AppUpdater.marker(app).createNewFile()
        wake()
        assertEquals(listOf("SyncKai est à jour"), shown())
        assertFalse(AppUpdater.marker(app).exists())
    }
}

package app.synckai.android.ui

import android.content.Context
import android.content.pm.ShortcutManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr", application = android.app.Application::class)
class ShortcutsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun names() = context.getSystemService(ShortcutManager::class.java).dynamicShortcuts.sortedBy { it.rank }.map { it.shortLabel.toString() }

    @Test fun fourShortcuts() {
        publishShortcuts(context, aniList = true)
        assertEquals(listOf("Rechercher un anime", "Laisser Kai choisir", "J'ai du temps", "Agenda"), names())
    }

    /** « Pour toi » vient d'AniList. */
    @Test fun withoutAniList() {
        publishShortcuts(context, aniList = false)
        assertEquals(listOf("Rechercher un anime", "J'ai du temps", "Agenda"), names())
    }
}

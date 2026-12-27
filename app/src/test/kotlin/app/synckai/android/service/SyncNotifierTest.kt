package app.synckai.android.service

import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.SyncKaiApp
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.verdictOf
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr")
class SyncNotifierTest {
    private val app = ApplicationProvider.getApplicationContext<SyncKaiApp>()
    private val container = app.container
    private val entry = EntryChoice(3588, "Soul Eater", "TV", 51, 2008, 1)
    private val watched = Watched(Platform.ADN, "Soul Eater", Episode(null, 1, null), Confidence.SURE, 1)

    private fun shown() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.map { it.extras.getString("android.title") to it.extras.getString("android.text") }

    @Test fun saysWhatWasAdded() {
        waitFor { container.settings.value != null }
        container.syncNotifier.saved(watched, entry, toRate = false)
        assertEquals(listOf("Ajouté à AniList" to "Soul Eater · E1"), shown())
        // Une seule notification par série
        container.syncNotifier.saved(watched, entry, toRate = true)
        assertEquals(listOf("Série terminée ! Ta note ?"), shown().map { it.first })
    }

    @Test fun nothingOnceTurnedOff() {
        container.scope.launch { container.settingsStore.updateData { it.copy(syncNotification = false) } }
        waitFor { container.settings.value?.syncNotification == false }
        container.syncNotifier.saved(watched, entry, toRate = false)
        assertEquals(emptyList<Any>(), shown())
    }

    /** Exclue par sa fiche, la série l'est sous son titre de plateforme ; réactivée, l'épisode vu entre-temps ne part pas. */
    @Test fun excludedThenReactivated() {
        waitFor { container.animes.value != null }
        container.scope.launch {
            container.historyStore.updateData { listOf(watched) }
            container.entries.choose(EntryAnswer(Platform.ADN, "Soul Eater", 1, 1, null, listOf(entry)), entry)
        }
        container.exclude(entry.id, entry.title)
        fun verdict() = container.animes.value?.verdictOf(Platform.ADN, "Soul Eater")
        waitFor { verdict() == AnimeVerdict.NOT_ANIME }
        container.reactivate(entry.id)
        waitFor { verdict() == AnimeVerdict.ANIME }
        var history = emptyList<Watched>()
        container.scope.launch { container.historyStore.data.collect { history = it } }
        waitFor { history.singleOrNull()?.ignored == true }
    }

    private fun waitFor(condition: () -> Boolean) {
        repeat(200) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("Condition jamais remplie")
    }
}

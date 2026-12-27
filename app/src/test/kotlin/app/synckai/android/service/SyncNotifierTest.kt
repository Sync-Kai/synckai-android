package app.synckai.android.service

import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.SyncKaiApp
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.list.Announced
import app.synckai.android.core.list.NewEpisode
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.Upcoming
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListStatus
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
        container.syncNotifier.saved(watched, entry, toRate = false, service = "AniList")
        assertEquals(listOf("Ajouté à AniList" to "Soul Eater · E1"), shown())
        // Une seule notification par série
        container.syncNotifier.saved(watched, entry, toRate = true, service = "AniList")
        assertEquals(listOf("Série terminée ! Ta note ?"), shown().map { it.first })
    }

    @Test fun nothingOnceTurnedOff() {
        container.scope.launch { container.settingsStore.updateData { it.copy(syncNotification = false) } }
        waitFor { container.settings.value?.syncNotification == false }
        container.syncNotifier.saved(watched, entry, toRate = false, service = "AniList")
        assertEquals(emptyList<Any>(), shown())
    }

    @Test fun saysWhichSequelsAreNew() {
        waitFor { container.settings.value != null }
        val sequel = Upcoming(9, "Frieren 3", format = "TV", year = 2027, month = 10, sequelOf = "Frieren 2")
        container.syncNotifier.sequels(listOf(sequel))
        assertEquals(listOf("Suite annoncée : Frieren 3" to "octobre 2027 · suite de Frieren 2"), shown())
        // Plusieurs suites : une seule notification
        container.syncNotifier.sequels(listOf(sequel, sequel.copy(id = 10, title = "Dandadan 3")))
        assertEquals(listOf("2 suites annoncées" to "Frieren 3, Dandadan 3"), shown())
    }

    @Test fun saysWhichEpisodesAreOut() {
        waitFor { container.settings.value != null }
        val frieren = Series(1, "Frieren", links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/frieren")))
        container.syncNotifier.episodes(listOf(NewEpisode(10, frieren, 6), NewEpisode(20, Series(2, "Dandadan"), 3)))
        assertEquals(setOf("Ép. 6 de Frieren est sorti" to "Diffusé au Japon · en général déjà sur Crunchyroll", "Ép. 3 de Dandadan est sorti" to "Diffusé au Japon"), shown().toSet())
        // Au-delà de trois, un résumé
        container.syncNotifier.episodes((30..33).map { NewEpisode(it, frieren, it) })
        assertEquals(true, ("4 nouveaux épisodes" to "Frieren") in shown())
    }

    @Test fun aSequelIsNewOnlyOnce() {
        val (first, second) = listOf(1, 2).map { Announced(Upcoming(it, "Suite $it", format = "TV")) }
        fun AnnouncedCache.new(session: Long, vararg items: Announced) = readAgain(session, 100, items.toList()).let { (cache, new) -> cache to new.map { it.id } }
        // Première lecture : tout est déjà connu
        val (seeded, none) = AnnouncedCache().new(7, first)
        assertEquals(emptyList<Int>(), none)
        val (read, new) = seeded.new(7, first, second, Announced(Upcoming(3, "À regarder", format = "TV"), ListStatus.PLANNING))
        assertEquals(listOf(2), new)
        // Disparue puis revenue, elle n'est plus annoncée ; une autre connexion repart de zéro
        assertEquals(emptyList<Int>(), read.new(7).first.new(7, second).second)
        assertEquals(emptyList<Int>(), seeded.new(8, first, second).second)
        // Cache d'une version sans « seen »
        assertEquals(listOf(2), AnnouncedCache(7, 50, listOf(first)).new(7, first, second).second)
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

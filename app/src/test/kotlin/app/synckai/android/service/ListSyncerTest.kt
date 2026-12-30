package app.synckai.android.service

import androidx.test.core.app.ApplicationProvider
import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.with
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.ListUpdate
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.sync.onMal
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.AnimeAnswers
import app.synckai.android.data.Journal
import app.synckai.android.data.ListMedia
import app.synckai.android.data.Reading
import app.synckai.android.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val SINCE = 100L
private const val EPISODES = 12

/** L'envoi écrit dans les vraies listes de la personne : chaque refus d'écrire a son test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ListSyncerTest {
    private class Service(override val name: String) : EpisodeService {
        override val account = MutableStateFlow<Account?>(Account(token = "x", expiresAt = Long.MAX_VALUE, since = SINCE))
        override val writing = Mutex()
        val listed = mutableMapOf<Int, ListEntry>()
        val unreadable = mutableSetOf<Int>()
        val written = mutableListOf<Pair<Int, ListUpdate.Write>>()
        var absent = false
        var refuses = false
        var onRead: () -> Unit = {}
        private val isMal = name == "MyAnimeList"

        override fun view(watched: Watched) = if (isMal) watched.onMal() else watched
        override fun withResult(watched: Watched, sync: ListSync) = if (isMal) watched.copy(mal = sync) else watched.copy(sync = sync)
        override suspend fun read(session: Account, mediaId: Int): Reading {
            onRead()
            return if (absent) Reading.Absent else if (mediaId in unreadable) Reading.Failed else Reading.Found(ListMedia(EPISODES, listed[mediaId]))
        }

        override suspend fun save(session: Account, mediaId: Int, update: ListUpdate.Write): Boolean {
            if (refuses) return false
            written += mediaId to update
            listed[mediaId] = ListEntry(update.status, update.progress)
            return true
        }
    }

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val aniList = Service("AniList")
    private val mal = Service("MyAnimeList")
    private val history = MemoryStore(emptyList<Watched>())
    private val anime = MutableStateFlow<AnimeAnswers?>(emptyMap())
    private val settings = MutableStateFlow<Settings?>(Settings())
    private val toRate = mutableListOf<String>()
    private val entries = MutableStateFlow<EntryAnswers?>(
        listOf(1 to "Frieren", 2 to "Bleach").fold(emptyMap<String, EntryAnswer>()) { all, (id, series) ->
            val entry = EntryChoice(id, series, "TV", EPISODES, 2023, 1)
            Platform.entries.fold(all) { known, platform -> known.with(EntryAnswer(platform, series, 1, 1, entry, listOf(entry))) }
        },
    )
    private val syncer = ListSyncer(scope, history, entries, anime, settings, aniList, mal, Journal(ApplicationProvider.getApplicationContext()) { false }) { service, _, _, _, rate -> if (rate) toRate += service.name }

    @After fun stop() = scope.cancel()

    private fun watched(number: Int, at: Long = SINCE + number, series: String = "Frieren", platform: Platform = Platform.CRUNCHYROLL, confidence: Confidence = Confidence.SURE) =
        Watched(platform, series, Episode(1, number, "Épisode $number"), confidence, at)

    /** Du plus récent au plus ancien, comme l'historique. */
    private fun send(vararg all: Watched) {
        history.data.value = all.sortedByDescending { it.at }
        syncer.start()
    }

    private fun Service.progress() = written.map { it.second.progress }

    @Test fun oldestFirstToBothLists() {
        send(watched(1), watched(2), watched(3))
        for (service in listOf(aniList, mal)) assertEquals(service.name, listOf(1, 2, 3), service.progress())
        assertTrue(history.data.value.all { it.sync?.result == SyncResult.SAVED && it.mal?.result == SyncResult.SAVED })
        assertTrue("la date de l'envoi, pour « Le pouls de Kai »", history.data.value.all { it.sync?.at != null && it.mal?.at != null })
        assertEquals(ListUpdate.Write(1, ListStatus.CURRENT), aniList.written.first().second)
        syncer.retry()
        assertEquals("rien ne part deux fois", 3, aniList.written.size)
    }

    /** Chaque liste a sa propre progression : l'une en avance n'empêche pas l'autre d'avancer. */
    @Test fun neverGoesBack() {
        aniList.listed[1] = ListEntry(ListStatus.CURRENT, 5)
        send(watched(3))
        assertTrue(aniList.written.isEmpty())
        assertEquals(SyncResult.ALREADY_THERE, history.data.value.single().sync?.result)
        assertEquals(listOf(3), mal.progress())
    }

    @Test fun aFinishedSeriesIsNotTouched() {
        aniList.listed[1] = ListEntry(ListStatus.COMPLETED, EPISODES)
        mal.absent = true
        send(watched(EPISODES))
        assertTrue(aniList.written.isEmpty() && mal.written.isEmpty())
        assertEquals("sans fiche sur MyAnimeList, ce n'est pas un échec", SyncResult.NOT_LISTED, history.data.value.single().mal?.result)
    }

    @Test fun aFailureDoesNotHoldTheOthers() {
        aniList.unreadable += 1
        send(watched(1), watched(2, series = "Bleach"))
        assertEquals(listOf(2), aniList.written.map { it.first })
        assertNull("toujours à envoyer", history.data.value.last().sync)
        aniList.unreadable.clear()
        syncer.retry()
        assertEquals(listOf(2, 1), aniList.written.map { it.first })
    }

    @Test fun aRefusedWriteIsNotSaved() {
        aniList.refuses = true
        send(watched(1))
        assertNull(history.data.value.single().sync)
        aniList.refuses = false
        syncer.retry()
        assertEquals(SyncResult.SAVED, history.data.value.single().sync?.result)
    }

    @Test fun signedOutWhileReading() {
        aniList.onRead = { aniList.account.value = Account() }
        send(watched(1))
        assertTrue(aniList.written.isEmpty())
        assertNull(history.data.value.single().sync)
    }

    @Test fun anotherAccountWhileReading() {
        aniList.onRead = { aniList.account.value = Account(token = "y", expiresAt = Long.MAX_VALUE, since = SINCE + 50) }
        send(watched(1))
        assertTrue("vu avant cette connexion", aniList.written.isEmpty())
    }

    @Test fun whatIsNotSentAlone() {
        anime.value = mapOf(animeKey(Platform.NETFLIX, "Frieren") to AnimeAnswer(Platform.NETFLIX, "Frieren", anime = false, byUser = true))
        settings.value = Settings(excluded = mapOf(2 to "Bleach"))
        send(
            watched(1, confidence = Confidence.TO_CONFIRM),
            watched(2, at = SINCE - 1),
            watched(3).copy(ignored = true),
            watched(4, platform = Platform.NETFLIX),
            watched(5, platform = Platform.PRIME),
            watched(6, series = "Bleach"),
            watched(7, series = "Inconnue"),
        )
        assertTrue("${aniList.written}", aniList.written.isEmpty() && mal.written.isEmpty())
    }

    @Test fun pausedThenAsked() {
        settings.value = Settings().withAutoSync(false, 0)
        val episode = watched(1)
        send(episode)
        assertTrue(aniList.written.isEmpty())
        syncer.confirm(episode)
        assertEquals(listOf(1), aniList.progress())
    }

    @Test fun theLastEpisodeAsksForAScore() {
        aniList.listed[1] = ListEntry(ListStatus.CURRENT, 11, score = 8.0)
        mal.listed[1] = ListEntry(ListStatus.CURRENT, 11)
        send(watched(EPISODES))
        assertEquals(ListUpdate.Write(EPISODES, ListStatus.COMPLETED), aniList.written.single().second)
        assertEquals("celle déjà notée n'est pas redemandée", listOf("MyAnimeList"), toRate)
    }
}

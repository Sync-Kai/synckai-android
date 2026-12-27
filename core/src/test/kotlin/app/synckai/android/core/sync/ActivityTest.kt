package app.synckai.android.core.sync

import org.junit.Assert.assertNull
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.with
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import org.junit.Assert.assertEquals
import org.junit.Test

private const val DAY = 86_400_000L
private const val SINCE = 100 * DAY
private const val NOW = 110 * DAY

class ActivityTest {
    private val entry = EntryChoice(10, "Fiche", "TV", 12, 2024, 1)
    private val known: EntryAnswers = emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.DISNEY, "Série", 1, 1, entry, emptyList()))

    private fun seen(number: Int?, at: Long = NOW - number!!, series: String? = "Série", confidence: Confidence = Confidence.SURE, sync: SyncResult? = null) =
        Watched(Platform.DISNEY, series, Episode(1, number, null), confidence, at, sync?.let { ListSync(10, it, number) })

    private fun List<Watched>.shown(entries: EntryAnswers = known, verdict: AnimeVerdict = AnimeVerdict.ANIME) = activity(entries, SINCE, NOW) { verdict }
    private fun Activity.doubts() = reviews.map { it.watched.episode.number to it.doubt }

    /** Synchro automatique en pause : rien ne part seul, et rien n'est oublié. */
    @Test fun waitsForAnAgreementWhilePaused() {
        val watched = listOf(seen(2, NOW - 1), seen(1, NOW - 2))
        fun List<Watched>.paused(until: Long) = activity(known, SINCE, NOW, SINCE, until) { AnimeVerdict.ANIME }
        assertEquals(listOf(2 to Doubt.MANUAL), watched.paused(Long.MAX_VALUE).doubts())
        assertNull(watched.nextToSend(known, SINCE, Long.MAX_VALUE))
        assertEquals("confirmé", 2, listOf(watched[0].copy(confirmedAt = NOW)).nextToSend(known, SINCE, Long.MAX_VALUE)?.first?.episode?.number)
        assertEquals("réactivée : seuls les suivants partent seuls", 2, watched.nextToSend(known, SINCE, NOW - 1)?.first?.episode?.number)
        val onAniList = watched[0].copy(sync = ListSync(10, SyncResult.SAVED, 2))
        assertEquals("reste MyAnimeList", listOf(2 to Doubt.MANUAL), listOf(onAniList).paused(Long.MAX_VALUE).doubts())
    }

    @Test fun oneCardPerSeasonOnItsLastEpisode() {
        val doubtful = listOf(1, 2, 3).map { seen(it, NOW + it, confidence = Confidence.TO_CONFIRM) }
        assertEquals(listOf(3 to Doubt.EPISODE), doubtful.shown().doubts())
        val otherSeason = doubtful[0].copy(episode = Episode(2, 1, null))
        assertEquals(2, (doubtful + otherSeason).shown(known.with(EntryAnswer(Platform.DISNEY, "Série", 2, 1, null, listOf(entry)))).reviews.size)
    }

    @Test fun eachReasonToAsk() {
        fun doubt(watched: Watched, entries: EntryAnswers = known, verdict: AnimeVerdict = AnimeVerdict.ANIME) = listOf(watched).shown(entries, verdict).reviews.singleOrNull()?.doubt
        assertEquals(Doubt.SERIES, doubt(seen(1, series = null)))
        assertEquals(Doubt.SERIES, doubt(seen(null, NOW)))
        assertEquals(Doubt.ANIME, doubt(seen(1), verdict = AnimeVerdict.UNKNOWN))
        assertEquals(null, doubt(seen(1), verdict = AnimeVerdict.NOT_ANIME))
        val asked = { choices: List<EntryChoice> -> emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.DISNEY, "Série", 1, 1, null, choices)) }
        assertEquals(Doubt.NOT_FOUND, doubt(seen(1), asked(emptyList())))
        assertEquals(Doubt.ENTRY, doubt(seen(1), asked(listOf(entry))))
        assertEquals(Doubt.JUMP, doubt(seen(1, sync = SyncResult.ASK)))
        assertEquals(Doubt.OLD, doubt(seen(1, SINCE - 1)))
        assertEquals(null, doubt(seen(1, confidence = Confidence.TO_CONFIRM).copy(ignored = true)))
    }

    @Test fun waitingUntilItLeaves() {
        assertEquals(listOf(1), listOf(seen(1)).shown().waiting.map { it.episode.number })
        assertEquals("fiche cherchée", 1, listOf(seen(1)).shown(emptyMap()).waiting.size)
        assertEquals("fiche plus cherchée", Activity(), listOf(seen(1, NOW - 8 * DAY), seen(1, SINCE - 1)).shown(emptyMap()))
    }

    @Test fun theLastEpisodeSentOfEachSeason() {
        val sent = listOf(seen(1, NOW, sync = SyncResult.SAVED), seen(2, NOW + 1, sync = SyncResult.ALREADY_THERE))
        // L'épisode 1 vu en double et resté douteux est déjà couvert par le 2
        val activity = (sent + seen(1, NOW - 5, confidence = Confidence.TO_CONFIRM)).shown()
        assertEquals(listOf(2), activity.recent.map { it.episode.number })
        assertEquals(emptyList<Review>(), activity.reviews)
    }

    @Test fun correctingTheNumberSendsAgain() {
        val sent = seen(1, sync = SyncResult.SAVED)
        val corrected = known.with(EntryAnswer(Platform.DISNEY, "Série", 1, 1, entry.copy(progress = 4), emptyList(), byUser = true))
        assertEquals(SendState.READY, sent.sendState(corrected, SINCE))
        assertEquals(SendState.DONE, sent.copy(sync = ListSync(10, SyncResult.SAVED, 4)).sendState(corrected, SINCE))
    }

    /** AniList déjà réglé : la carte reste tant que MyAnimeList attend ou demande. Sans AniList, seul MyAnimeList compte. */
    @Test fun myAnimeListIsShownToo() {
        fun shown(watched: Watched, since: Long? = SINCE) = listOf(watched).activity(known, since, NOW, SINCE) { AnimeVerdict.ANIME }
        val sent = seen(1, sync = SyncResult.SAVED)
        assertEquals(1, shown(sent).waiting.size)
        assertEquals("sans compte MyAnimeList", 0, listOf(sent).shown().waiting.size)
        assertEquals(listOf(1 to Doubt.JUMP), shown(sent.copy(mal = ListSync(10, SyncResult.ASK, 1))).doubts())
        val done = shown(sent.copy(mal = ListSync(10, SyncResult.SAVED, 1)))
        assertEquals(0 to 0, done.waiting.size to done.reviews.size)
        val alone = shown(seen(1).copy(mal = ListSync(10, SyncResult.SAVED, 1)), since = null)
        assertEquals(0 to 1, alone.waiting.size to alone.recent.size)
        assertEquals(Activity(), listOf(sent).activity(known, null, NOW) { AnimeVerdict.ANIME })
    }
}

package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.tracking.TrackingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Textes relevés sur ADN 8.3.6 le 2026-12-27 : cette application n'ouvre aucune session de lecture. */
class AdnDetectorTest {
    private val engine = TrackingEngine()

    private fun controls(position: String, playing: Boolean, subtitle: String = "S2 E1 : Le Titan bestial") = listOfNotNull(
        ScreenNode(null, "Masquer les commandes du lecteur", "playerView"),
        ScreenNode("L'Attaque des Titans", null, "episode_title"),
        ScreenNode(subtitle, null, "episode_subtitle"),
        if (playing) null else ScreenNode(null, "text", "play"),
        ScreenNode(null, position, "exo_progress"),
        ScreenNode(position, null, "exo_position"),
        ScreenNode("Revenir au début", null, "back_to_beginning_text"),
        ScreenNode("Épisode suivant", null, "next_episode_text"),
        ScreenNode("24:20", null, "exo_duration"),
    )
    private val hidden = listOf(ScreenNode(null, "Afficher les commandes du lecteur", "playerView"))
    private val page = listOf(
        ScreenNode("L'Attaque des Titans", null, "episode-show-title-text"),
        ScreenNode("S2 E1   Le Titan bestial", null, "episode-title-episode-label"),
        ScreenNode("ÉPISODE SUIV.", null, "episode-navigation-next-title"),
    )

    private fun screen(nodes: List<ScreenNode>, seconds: Int) = engine.onScreen(Platform.ADN, nodes, seconds * 1000L)

    /** Le lecteur, relu chaque seconde de `from` à `to`, commandes cachées. */
    private fun watch(from: Int, to: Int) = (from..to).mapNotNull { second -> screen(hidden, second).finished?.let { second } }

    @Test fun readsThePlayer() {
        val now = screen(controls("00:32", playing = false), 0).nowPlaying!!
        assertEquals(Verdict.Sure("L'Attaque des Titans", Episode(2, 1, "Le Titan bestial"), Reason.PLAYER_SCREEN), now.verdict)
        assertFalse(now.playing)
        assertEquals(32_000L, now.positionMs)
        assertEquals(1_460_000L, now.durationMs)
        assertTrue(screen(controls("00:33", playing = true), 5).nowPlaying!!.playing)
        assertEquals("commandes cachées", 34_000L, screen(hidden, 6).nowPlaying!!.positionMs)
    }

    @Test fun thePageOfAnEpisodeIsNotAPlayback() {
        assertNull(screen(page, 0).nowPlaying)
        screen(controls("00:33", playing = true), 1)
        assertNull("retour à la page", screen(page, 2).nowPlaying)
    }

    @Test fun finishedAtTheThreshold() {
        // 85 % de 24:20 : 20:41
        screen(controls("20:00", playing = true), 0)
        assertEquals(listOf(41), watch(1, 100))
    }

    @Test fun pausedOrOutOfSightDoesNotCount() {
        screen(controls("20:00", playing = false), 0)
        assertEquals(emptyList<Int>(), watch(1, 100))
        screen(controls("20:00", playing = true), 101)
        // Une autre application passe devant, sans que rien ne le dise
        assertFalse(engine.onTimer(Platform.ADN, 110_000).nowPlaying!!.playing)
        val lost = engine.onTimer(Platform.ADN, 140_000)
        assertNull(lost.nowPlaying)
        assertNull(lost.finished)
        assertEquals("la position reprend où elle était", 1_200_000L, screen(hidden, 900).nowPlaying!!.positionMs)
        assertEquals(listOf(941), watch(901, 1000))
    }

    @Test fun nothingIsGuessedBeforeTheControlsShow() {
        val now = screen(hidden, 0)
        assertEquals(Verdict.Unknown(null, Reason.EPISODE_NEVER_SHOWN), now.nowPlaying!!.verdict)
        assertNotNull(now.nextCheckMs)
    }

    @Test fun theNextEpisodeIsNotTheOldOne() {
        screen(controls("24:10", playing = true), 0)
        assertEquals(1, watch(1, 10).size)
        assertEquals(Reason.EPISODE_ENDED, screen(hidden, 12).nowPlaying!!.verdict.reason)
        val next = screen(controls("00:05", playing = true, subtitle = "S2 E2 : Je suis rentrée"), 20)
        assertEquals(Episode(2, 2, "Je suis rentrée"), (next.nowPlaying!!.verdict as Verdict.Sure).episode)
        assertEquals("jamais terminé avant d'être vu", emptyList<Int>(), watch(21, 60))
    }

    /** Série à une seule saison : le lecteur ne nomme pas la saison. */
    @Test fun singleSeason() {
        val now = screen(controls("00:06", playing = false, subtitle = "E1 : Épisode 1"), 0).nowPlaying!!
        val episode = (now.verdict as Verdict.Sure).episode
        assertNull(episode.season)
        assertEquals(1, episode.number)
    }

    @Test fun aMessageOverThePlayerKeepsTheEpisode() {
        screen(controls("10:00", playing = true), 0)
        screen(listOf(ScreenNode("Une erreur est survenue", null, "alertTitle"), ScreenNode("Abonnement requis", null, "message")), 1)
        assertTrue(screen(hidden, 3).nowPlaying!!.verdict is Verdict.Sure)
    }

    /** L'écran d'abonnement s'ouvre à la place du lecteur. */
    @Test fun theSubscriptionScreenIsNotAPlayback() {
        assertNull(screen(listOf(ScreenNode("Commencer mon essai gratuit"), ScreenNode("Déjà client ? Connectez-vous !")), 0).nowPlaying)
    }
}

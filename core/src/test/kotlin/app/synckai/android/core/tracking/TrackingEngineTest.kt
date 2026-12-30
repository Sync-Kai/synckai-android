package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import org.junit.Assert.*
import org.junit.Test

private const val MINUTE = 60_000L

class TrackingEngineTest {
    private val engine = TrackingEngine()

    private fun disney(number: Int, position: Long, at: Long, playing: Boolean = true) =
        Playback("ISHURA", "S1:E$number Titre $number", playing, positionMs = position, positionAt = at, durationMs = 20 * MINUTE)

    @Test fun finishedAtTheThresholdOnce() {
        val start = engine.onPlayback(Platform.DISNEY, disney(1, 0, 0), 0)
        assertNull(start.finished)
        assertEquals(17 * MINUTE, start.nextCheckMs)
        val end = engine.onTimer(Platform.DISNEY, 17 * MINUTE)
        assertEquals("ISHURA", (end.finished as Verdict.Sure).series)
        assertNull("une seule fois", engine.onTimer(Platform.DISNEY, 18 * MINUTE).finished)
        // Retour en arrière dans le même épisode, puis épisode suivant
        assertNull(engine.onPlayback(Platform.DISNEY, disney(1, 0, 19 * MINUTE), 19 * MINUTE).finished)
        engine.onPlayback(Platform.DISNEY, disney(2, 0, 40 * MINUTE), 40 * MINUTE)
        assertNotNull(engine.onTimer(Platform.DISNEY, 57 * MINUTE).finished)
    }

    /** À l'enchaînement, le nouveau titre arrive avant la nouvelle position. */
    @Test fun stalePositionOfThePreviousEpisode() {
        engine.onPlayback(Platform.DISNEY, disney(1, 19 * MINUTE, 0), 0)
        engine.onTimer(Platform.DISNEY, 10_000)
        assertNull(engine.onPlayback(Platform.DISNEY, disney(2, 20 * MINUTE, 11_000), 11_000).finished)
        assertNull(engine.onPlayback(Platform.DISNEY, disney(2, 0, 12_000), 12_000).finished)
        assertNull(engine.onTimer(Platform.DISNEY, 25_000).finished)
    }

    @Test fun pauseAndSpeed() {
        assertNull("en pause, aucun rappel", engine.onPlayback(Platform.DISNEY, disney(1, 0, 0, playing = false), 0).nextCheckMs)
        assertNull(engine.onTimer(Platform.DISNEY, 60 * MINUTE).finished)
        val fast = engine.onPlayback(Platform.DISNEY, disney(1, 0, 60 * MINUTE).copy(speed = 2f), 60 * MINUTE)
        assertEquals(17 * MINUTE / 2, fast.nextCheckMs)
    }

    /** L'écran lu après la fin : l'épisode est signalé de nouveau, avec sa série. */
    @Test fun seriesLearnedAfterTheEnd() {
        val playback = Playback("Choix tabou", null, true, positionMs = 20 * MINUTE, positionAt = 0, durationMs = 20 * MINUTE)
        engine.onPlayback(Platform.CRUNCHYROLL, playback, 0)
        assertTrue(engine.onTimer(Platform.CRUNCHYROLL, 10_000).finished is Verdict.Unknown)
        val screen = listOf(ScreenNode("Black Clover", null, "show_title"), ScreenNode("E182 - Choix tabou", null, "asset_title"))
        assertEquals(Verdict.Sure::class, engine.onScreen(Platform.CRUNCHYROLL, screen, 20_000).finished!!::class)
    }

    private val session = Playback(null, null, true)
    private fun controls(bar: String) = listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode(null, bar), ScreenNode("X-Ray"), ScreenNode("TOUGEN ANKI"), ScreenNode("S. 1 Ép. 2 T"))

    /** Prime Video : la fin vient du temps restant lu à l'écran, qui ne diminue pas en pause. */
    @Test fun primeRemainingTime() {
        engine.onPlayback(Platform.PRIME, session, 0)
        val shown = engine.onScreen(Platform.PRIME, controls("Il reste 10 minutes"), 0)
        assertEquals(10 * MINUTE - 216_000, shown.nextCheckMs)
        engine.onPlayback(Platform.PRIME, session.copy(playing = false), MINUTE)
        assertNull(engine.onTimer(Platform.PRIME, 60 * MINUTE).finished)
        engine.onPlayback(Platform.PRIME, session, 61 * MINUTE)
        assertNull(engine.onTimer(Platform.PRIME, 65 * MINUTE).finished)
        assertEquals(Episode(1, 2, "T"), (engine.onTimer(Platform.PRIME, 67 * MINUTE).finished as Verdict.Sure).episode)
    }

    /** Relevé sur le téléphone le 2026-12-28 : la barre de la carte restait à 0. */
    @Test fun primePosition() {
        val still = session.copy(positionMs = 0, positionAt = 1)
        assertNull("rien de lu", engine.onPlayback(Platform.PRIME, still, 0).nowPlaying?.positionMs)
        engine.onScreen(Platform.PRIME, controls("Barre de progression du lecteur. À 5 minutes. Il reste 15 minutes"), 0)
        val shown = engine.onTimer(Platform.PRIME, MINUTE).nowPlaying!!
        assertEquals(6 * MINUTE to 20 * MINUTE, shown.positionMs to shown.durationMs)
    }

    /** Lecteur fermé avant que la page dise l'épisode : « Lire S. 1 Ép. 6 » après « Reprendre S. 1 Ép. 5 ». */
    @Test fun primeFinishedAfterThePlayerIsClosed() {
        fun page(button: String) = listOf(ScreenNode("High School DXD"), ScreenNode(null, "Prime Video"), ScreenNode(button), ScreenNode(null, "Back"))
        engine.onScreen(Platform.PRIME, page("Reprendre S. 1 Ép. 5"), 0)
        engine.onPlayback(Platform.PRIME, session, 500)
        engine.onScreen(Platform.PRIME, listOf(ScreenNode(null, "Lecteur vidéo")), 1_000)
        engine.onStopped(Platform.PRIME, 2_000)
        val update = engine.onScreen(Platform.PRIME, page("Lire S. 1 Ép. 6"), 3_000)
        assertNull(update.nowPlaying)
        assertEquals(5, (update.finished as Verdict.Proposed).episode.number)
        assertNull("une seule fois", engine.onScreen(Platform.PRIME, page("Lire S. 1 Ép. 6"), 4_000).finished)
    }

    private val video = listOf(ScreenNode(null, "Lecteur vidéo"))
    private val nextCard = video + ScreenNode("Épisode suivant: Overlord") + ScreenNode("S. 1 Ép. 2 Les gardiens de niveaux")
    private fun overlord(episode: String, bar: String) = video + ScreenNode(null, bar) + ScreenNode("Overlord") + ScreenNode(episode)

    /** Essai du 2026-12-26, 22 h 33 : avance rapide jusqu'au carton, sans que le temps restant ait été relu. */
    @Test fun primeNextCardMeansFinished() {
        val engine = TrackingEngine()
        engine.onPlayback(Platform.PRIME, session, 0)
        engine.onScreen(Platform.PRIME, overlord("S. 1 Ép. 1 La Fin et le Commencement", "Il reste 23 minutes, 50 secondes"), 1_000)
        val finished = engine.onScreen(Platform.PRIME, nextCard, 30_000).finished as Verdict.Sure
        assertEquals("Overlord" to 1, finished.series to finished.episode.number)
        assertNull("une seule fois", engine.onScreen(Platform.PRIME, nextCard, 31_000).finished)
        // L'épisode suivant commence : le temps restant du précédent ne le termine pas
        assertNull(engine.onScreen(Platform.PRIME, video, 32_000).finished)
        assertNull(engine.onTimer(Platform.PRIME, 60_000).finished)
    }

    /** Pendant l'avance rapide, seule la barre est à l'écran. */
    @Test fun primeBarAloneUpdatesTheRemainingTime() {
        val engine = TrackingEngine()
        engine.onPlayback(Platform.PRIME, session, 0)
        engine.onScreen(Platform.PRIME, overlord("S. 1 Ép. 1 A", "Il reste 23 minutes"), 1_000)
        assertNull(engine.onScreen(Platform.PRIME, video + ScreenNode(null, "Il reste 10 minutes"), 20_000).finished)
        assertEquals(1, engine.onScreen(Platform.PRIME, video + ScreenNode(null, "Il reste 2 minutes"), 25_000).finished?.episodeOrNull()?.number)
    }

    /** Épisode court et film : la durée est celle de la barre, pas 24 minutes. */
    @Test fun primeUsesTheRealDuration() {
        fun finished(bar: String) = TrackingEngine().run {
            onPlayback(Platform.PRIME, session, 0)
            onScreen(Platform.PRIME, controls("À 0 seconde. Il reste 9 minutes"), 0)
            onScreen(Platform.PRIME, controls(bar), 20_000).finished != null
        }
        assertFalse("court", finished("Barre de progression du lecteur. À 9 minutes. Il reste 3 minutes"))
        assertTrue("court, fin", finished("Barre de progression du lecteur. À 10 minutes, 30 secondes. Il reste 1 minute, 30 secondes"))
        assertTrue("film", finished("Barre de progression du lecteur. À 1 heure, 30 minutes. Il reste 10 minutes"))
    }

    /** Essai du 2026-12-26, 23 h 23 : la barre est lue, mais Android écrit « 2\u00a0minutes », avec une espace insécable. */
    @Test fun primeBarWithNoBreakSpaces() {
        for (space in listOf("\u00a0", "\u202f")) {
            val engine = TrackingEngine()
            fun bar(text: String) = controls(text.replace("_", space))
            engine.onPlayback(Platform.PRIME, session, 0)
            engine.onScreen(Platform.PRIME, bar("Barre de progression du lecteur. À 34_secondes. Il reste 23_minutes, 6_secondes"), 0)
            assertEquals("lecteur « TOUGEN ANKI », reste 23 min", engine.memory(Platform.PRIME))
            assertNotNull(engine.onScreen(Platform.PRIME, bar("Barre de progression du lecteur. À 21_minutes, 40_secondes. Il reste 2_minutes"), 20_000).finished)
        }
    }

    /** Essai du 2026-12-26, 23 h 44 : lecteur quitté, Prime Video laisse sa session ouverte en pause. */
    @Test fun primeSessionLeftOpenOutsideThePlayerIsNotNowPlaying() {
        val engine = TrackingEngine()
        val home = listOf(ScreenNode(text = "Accueil"))
        engine.onPlayback(Platform.PRIME, session, 0)
        engine.onScreen(Platform.PRIME, controls("Barre de progression du lecteur. À 21 minutes. Il reste 2 minutes"), 0)
        val paused = session.copy(playing = false)
        assertNotNull(engine.onPlayback(Platform.PRIME, paused, 1_000).nowPlaying)
        assertNull(engine.onScreen(Platform.PRIME, home, 2_000).nowPlaying)
        assertNotNull(engine.onScreen(Platform.PRIME, controls("Barre de progression du lecteur. À 21 minutes. Il reste 2 minutes"), 3_000).nowPlaying)
    }

    @Test fun openedNearTheEndButNeverPlayed() {
        val engine = TrackingEngine()
        val paused = Playback("ISHURA", "S1:E1 T", false, positionMs = 1_080_000, durationMs = 1_200_000)
        engine.onPlayback(Platform.DISNEY, paused, 0)
        assertNull(engine.onTimer(Platform.DISNEY, 15_000).finished)
        engine.onPlayback(Platform.DISNEY, paused.copy(playing = true, positionAt = 20_000), 20_000)
        assertNotNull(engine.onTimer(Platform.DISNEY, 31_000).finished)
    }

    private fun crunchyroll(title: String, next: String? = null, playing: Boolean = true, duration: Long = 24 * MINUTE) = Playback(title, null, playing, next, 5 * MINUTE, 0, durationMs = duration)

    /** Relevé le 2026-12-27 : épisode 11 enchaîné, mis en pause, puis SyncKai mis à jour ; la session ne redonne que « Cher Shinpei ». */
    @Test fun pausedEpisodeSurvivesARestart() {
        val screen = listOf(ScreenNode("Les Noces des Lucioles", null, "show_title"), ScreenNode("E10 - Avant", null, "asset_title"))
        engine.onPlayback(Platform.CRUNCHYROLL, crunchyroll("Avant", "Cher Shinpei"), 0)
        engine.onScreen(Platform.CRUNCHYROLL, screen, 1)
        val before = engine.onPlayback(Platform.CRUNCHYROLL, crunchyroll("Cher Shinpei", "Après"), 2).nowPlaying!!.verdict
        assertEquals(Verdict.Proposed("Les Noces des Lucioles", Episode(null, 11, "Cher Shinpei"), Reason.QUEUE_CHAIN), before)
        val kept = listOfNotNull(engine.remember(Platform.CRUNCHYROLL, at = 1_000))

        fun restarted(playback: Playback, at: Long = 2_000) = TrackingEngine().run { restore(kept, at); onPlayback(Platform.CRUNCHYROLL, playback, 0).nowPlaying!!.verdict }
        assertEquals(before, restarted(crunchyroll("Cher Shinpei", playing = false)))
        assertTrue("autre épisode du même titre", restarted(crunchyroll("Cher Shinpei", duration = 23 * MINUTE)) is Verdict.Unknown)
        assertTrue("autre titre", restarted(crunchyroll("Prologue")) is Verdict.Unknown)
        assertTrue("trop vieux", restarted(crunchyroll("Cher Shinpei"), at = 13 * 60 * MINUTE) is Verdict.Unknown)

        // La file continue après le redémarrage
        val next = TrackingEngine().run {
            restore(kept, 2_000)
            onPlayback(Platform.CRUNCHYROLL, crunchyroll("Cher Shinpei", "Après"), 0)
            onPlayback(Platform.CRUNCHYROLL, crunchyroll("Après"), 1).nowPlaying!!.verdict
        }
        assertEquals(12, next.episodeOrNull()?.number)
    }

    @Test fun netflixEpisodeSurvivesARestart() {
        val playback = Playback("Fool Night", "S1:E1 « Un titre »", true, positionMs = 0, durationMs = 24 * MINUTE)
        engine.onTap(Platform.NETFLIX, "Regarder Fool Night, il reste 23 minutes", 0)
        engine.onPlayback(Platform.NETFLIX, playback, 1)
        val kept = listOfNotNull(engine.remember(Platform.NETFLIX, 1_000))
        val after = TrackingEngine().run { restore(kept, 2_000); onPlayback(Platform.NETFLIX, playback, 0) }.nowPlaying!!.verdict
        assertEquals("Fool Night", (after as Verdict.Sure).series)
        assertTrue(TrackingEngine().onPlayback(Platform.NETFLIX, playback, 0).nowPlaying!!.verdict is Verdict.Unknown)
    }

    @Test fun nothingToRememberWithoutASeries() {
        engine.onPlayback(Platform.CRUNCHYROLL, crunchyroll("Cher Shinpei"), 0)
        assertNull(engine.remember(Platform.CRUNCHYROLL, 0))
    }

    /** Audit du 2026-12-27 : deux séries, ou deux saisons, ont le même « Épisode 1 ». */
    @Test fun sharedEpisodeTitle() {
        fun first(series: String, season: Int, at: Long) = Playback(series, "S$season:E1 Épisode 1", true, positionMs = 0, positionAt = at, durationMs = 20 * MINUTE)
        listOf("Série A" to 1, "Série B" to 1, "Série B" to 2).forEachIndexed { i, (series, season) ->
            val start = i * 30 * MINUTE
            assertNull(engine.onPlayback(Platform.DISNEY, first(series, season, start), start).finished)
            val finished = engine.onTimer(Platform.DISNEY, start + 17 * MINUTE).finished as Verdict.Sure
            assertEquals(series to season, finished.series to finished.episode.season)
        }
    }

    /** Plateforme désactivée pendant la lecture, puis réactivée deux heures plus tard. */
    @Test fun aForgottenPlaybackDoesNotGoOn() {
        engine.onPlayback(Platform.DISNEY, disney(3, 0, 0), 0)
        engine.forget(Platform.DISNEY)
        val update = engine.onScreen(Platform.DISNEY, listOf(ScreenNode("Accueil")), 120 * MINUTE)
        assertNull(update.finished)
        assertNull(update.nowPlaying)
    }

    /** Épisode téléchargé, sans titre : terminé une fois, et jamais à la place de celui ouvert ensuite près de sa fin. */
    @Test fun downloadedEpisodeIsFinished() {
        fun untitled(position: Long, at: Long) = Playback(null, null, true, null, position, at, durationMs = 24 * MINUTE)
        fun screen(label: String) = listOf(ScreenNode("Slime", null, "show_title"), ScreenNode(label, null, "asset_title"))
        val e = TrackingEngine()
        e.onPlayback(Platform.CRUNCHYROLL, untitled(0, 0), 0)
        e.onScreen(Platform.CRUNCHYROLL, screen("E2 - Le donjon évolue"), 1_000)
        assertNull("à mi-chemin", e.onTimer(Platform.CRUNCHYROLL, 12 * MINUTE).finished)
        e.onStopped(Platform.CRUNCHYROLL, 12 * MINUTE)
        // Une autre session reprend à 95 %, avant que l'écran soit relu
        assertNull(e.onPlayback(Platform.CRUNCHYROLL, untitled(23 * MINUTE, 13 * MINUTE), 13 * MINUTE).finished)
        e.onScreen(Platform.CRUNCHYROLL, screen("E3 - Autre titre"), 13 * MINUTE + 1_000)
        val finished = e.onTimer(Platform.CRUNCHYROLL, 13 * MINUTE + 12_000).finished
        assertEquals(3, (finished as Verdict.Sure).episode.number)
        assertNull("une seule fois", e.onTimer(Platform.CRUNCHYROLL, 13 * MINUTE + 13_000).finished)
    }
}

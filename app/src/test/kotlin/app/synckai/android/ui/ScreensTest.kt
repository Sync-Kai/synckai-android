package app.synckai.android.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.SeriesSort
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.with
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Settings
import app.synckai.android.data.with
import app.synckai.android.service.Permissions
import app.synckai.android.service.SeriesState
import app.synckai.android.ui.theme.SyncKaiTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Vérifie chaque écran et enregistre son image dans `build/outputs/roborazzi`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi", application = android.app.Application::class)
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val connected = Account(token = "x", expiresAt = Long.MAX_VALUE, since = 1_798_250_000_000)
    private val granted = Permissions(playback = true, screen = true)

    private fun show(name: String, content: @Composable () -> Unit) {
        compose.setContent { SyncKaiTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content) } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun welcome() {
        show("welcome") { WelcomeScreen(Permissions(playback = true, screen = false)) {} }
        compose.onNodeWithText("Autorisé").assertExists()
        // Le consentement passe avant les réglages d'Android
        compose.onNodeWithText("Autoriser").performScrollTo().performClick()
        compose.onNodeWithText("J'accepte").assertIsDisplayed()
    }

    @Test fun homeWithoutAnything() {
        show("home-empty") { HomeScreen(null, null, emptyList(), granted, emptyMap(), emptyMap(), Account(), HomeActions()) }
        compose.onNodeWithText("Lance un épisode dans une de tes applications, il apparaîtra ici.").assertIsDisplayed()
    }

    @Test fun homeWhilePlaying() {
        val episode = Episode(3, 3, "Les massifs lointains")
        val playing = NowPlaying(Platform.NETFLIX, Verdict.Sure("Sword Art Online", episode, Reason.SERIES_PAGE), true, 409_000, 1_426_000)
        val finished = listOf(
            Watched(Platform.CRUNCHYROLL, "Black Clover", Episode(null, 181, "Partenaires"), Confidence.TO_CONFIRM, 1_798_300_000_000),
            Watched(Platform.PRIME, "TOUGEN ANKI", Episode(1, 3, null), Confidence.SURE, 1_798_200_000_000),
            Watched(Platform.PRIME, "The Boys", Episode(1, 1, null), Confidence.SURE, 1_798_150_000_000),
            Watched(Platform.NETFLIX, null, Episode(1, 5, "Le lièvre et la tortue"), Confidence.UNKNOWN, 1_798_100_000_000),
        )
        val hidden = AnimeAnswer(Platform.PRIME, "The Boys", anime = false, byUser = true)
        val answers = emptyMap<String, AnimeAnswer>().with(hidden).with(AnimeAnswer(Platform.PRIME, "TOUGEN ANKI", anime = true, byUser = false))
        var answered: Pair<String, Boolean>? = null
        show("home-playing") { HomeScreen(playing, playing, finished, granted, answers, emptyMap(), Account(), HomeActions(onAnswer = { _, series, anime -> answered = series to anime })) }
        compose.onNodeWithText("Sword Art Online").assertIsDisplayed()
        compose.onNodeWithText("Saison 3, épisode 3 · « Les massifs lointains »").assertIsDisplayed()
        compose.onNodeWithText("À confirmer").assertIsDisplayed()
        compose.onNodeWithText("The Boys").assertDoesNotExist()
        // Seule la série en cours est inconnue d'AniList : Crunchyroll et TOUGEN ANKI ont déjà leur réponse
        compose.onNodeWithText("Est-ce un anime ?").assertIsDisplayed()
        compose.onNodeWithText("Non").performClick()
        assertEquals("Sword Art Online" to false, answered)
    }

    @Test fun settings() {
        var settings = Settings(ignored = setOf(Platform.DISNEY))
        val hidden = AnimeAnswer(Platform.PRIME, "The Boys", anime = false, byUser = true)
        var shown: AnimeAnswer? = null
        show("settings") { SettingsScreen(settings, granted, listOf(hidden), connected, SettingsActions(onChange = { settings = it(settings) }, onShowAgain = { shown = it })) }
        compose.onNodeWithText("Disney+").assertIsOff().performClick()
        assertTrue(settings.ignored.isEmpty())
        compose.onNodeWithText("Netflix").performClick()
        assertEquals(setOf(Platform.NETFLIX), settings.ignored)
        compose.onNodeWithContentDescription("Afficher The Boys").performScrollTo().performClick()
        assertEquals(hidden, shown)
    }

    @Test fun clearingTheHistoryAsksFirst() {
        var cleared = 0
        show("settings-clear") { SettingsScreen(Settings(), granted, emptyList(), Account(), SettingsActions(onClearHistory = { cleared++ })) }
        compose.onNodeWithText("Effacer les épisodes terminés").performScrollTo().performClick()
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(0, cleared)
        compose.onNodeWithText("Effacer les épisodes terminés").performClick()
        compose.onNodeWithText("Effacer").performClick()
        assertEquals(1, cleared)
    }

    @Test fun playbackAccessOpensTheAppPage() {
        show("welcome-playback") { WelcomeScreen(Permissions(playback = false, screen = true)) {} }
        compose.onNodeWithText("Autoriser").performScrollTo().performClick()
        val opened = shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>()).nextStartedActivity
        assertEquals(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, opened.action)
    }

    @Test fun choosingTheAniListEntry() {
        val first = EntryChoice(154587, "Sousou no Frieren", "TV", 28, 2023, 5)
        val second = EntryChoice(182255, "Sousou no Frieren 2nd Season", "TV", 10, 2026, 5)
        val question = EntryAnswer(Platform.CRUNCHYROLL, "Frieren", null, 5, null, listOf(first, second))
        val settled = EntryAnswer(Platform.PRIME, "KILL BLUE", 1, 1, EntryChoice(1, "Kill Ao", "TV", 13, 2026, 1), emptyList())
        val playing = NowPlaying(Platform.CRUNCHYROLL, Verdict.Sure("Frieren", Episode(null, 5, "Fantômes"), Reason.PLAYER_SCREEN), true, 409_000, 1_426_000)
        val finished = listOf(Watched(Platform.PRIME, "KILL BLUE", Episode(1, 1, "Au collège !"), Confidence.SURE, 1_798_300_000_000))
        val anime = emptyMap<String, AnimeAnswer>().with(AnimeAnswer(Platform.PRIME, "KILL BLUE", anime = true, byUser = false))
        var chosen: EntryChoice? = null
        show("home-entry") {
            HomeScreen(playing, playing, finished, granted, anime, emptyMap<String, EntryAnswer>().with(question).with(settled), connected, HomeActions(onChoose = { _, choice -> chosen = choice }))
        }
        compose.onNodeWithText("AniList : Kill Ao, épisode 1").assertIsDisplayed()
        compose.onNodeWithText("Choisir").performClick()
        compose.onNodeWithText("Sousou no Frieren 2nd Season").performClick()
        assertEquals(second, chosen)
        compose.onNodeWithText("Sousou no Frieren").assertDoesNotExist()
    }

    /** « Ippo le challenger » sur Netflix : aucune fiche à ce titre. */
    @Test fun searchingWithAnotherTitle() {
        val question = EntryAnswer(Platform.NETFLIX, "Ippo le challenger", 1, 1, null, emptyList())
        val finished = listOf(Watched(Platform.NETFLIX, "Ippo le challenger", Episode(1, 1, "Épisode 1"), Confidence.SURE, 1_798_337_036_728))
        val anime = emptyMap<String, AnimeAnswer>().with(AnimeAnswer(Platform.NETFLIX, "Ippo le challenger", anime = true, byUser = true))
        val found = EntryChoice(263, "Hajime no Ippo: THE FIGHTING!", "TV", 75, 2000, 1)
        var searched: Pair<EntryAnswer, String>? = null
        var chosen: Pair<EntryAnswer, EntryChoice>? = null
        val actions = HomeActions(
            onSearch = { asked, title -> searched = asked to title; if (title == "Hajime no Ippo") listOf(found) else emptyList() },
            onChoose = { asked, choice -> chosen = asked to choice },
        )
        show("home-search") { HomeScreen(null, null, finished, granted, anime, emptyMap<String, EntryAnswer>().with(question), connected, actions) }
        compose.onNodeWithText("Rechercher").performClick()
        compose.onNodeWithText("Autre titre").performTextInput("Hajime")
        compose.onNode(hasText("Rechercher") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Aucune fiche pour ce titre. Essaies-en un autre.").assertIsDisplayed()
        compose.onNodeWithText("Hajime").performTextInput(" no Ippo")
        compose.onNode(hasText("Rechercher") and hasAnyAncestor(isDialog())).performClick()
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/entry-search.png")
        compose.onNodeWithText("Hajime no Ippo: THE FIGHTING!").performClick()
        assertEquals(question to "Hajime no Ippo", searched)
        assertEquals(question.copy(choices = listOf(found)) to found, chosen)
    }

    @Test fun episodesSentToTheList() {
        val entry = EntryChoice(1, "Kill Ao", "TV", 13, 2026, 1)
        val entries = emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.PRIME, "KILL BLUE", 1, 1, entry, emptyList()))
        val anime = emptyMap<String, AnimeAnswer>().with(AnimeAnswer(Platform.PRIME, "KILL BLUE", anime = true, byUser = false))
        fun seen(number: Int, sync: ListSync? = null, confidence: Confidence = Confidence.SURE) =
            Watched(Platform.PRIME, "KILL BLUE", Episode(1, number, null), confidence, 1_798_300_000_000 + number, sync)
        val doubtful = seen(2, confidence = Confidence.TO_CONFIRM)
        var confirmed: Watched? = null
        show("home-list") {
            HomeScreen(null, null, listOf(doubtful, seen(1, ListSync(1, SyncResult.SAVED))), granted, anime, entries, connected, HomeActions(onConfirm = { confirmed = it }))
        }
        compose.onNodeWithText("Ajouté à ta liste AniList").assertExists()
        compose.onNodeWithText("Ajouter").performClick()
        assertEquals(doubtful, confirmed)
    }

    @Test fun signingInAndOut() {
        var opened = 0
        show("home-signed-out") { HomeScreen(null, null, emptyList(), granted, emptyMap(), emptyMap(), Account(), HomeActions(onSignIn = { opened++ })) }
        compose.onNodeWithText("Connecter AniList").performClick()
        assertEquals(1, opened)
    }

    private val frieren = Series(1, "Frieren", progress = 5, episodes = 28, airing = AiringStatus.FINISHED, score = 85.0, links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/series/x")))

    @Test fun mySeries() {
        val now = 1_798_340_000_000
        val upcoming = Series(2, "One Piece", progress = 1180, next = NextEpisode(1181, now + 7_200_000), airing = AiringStatus.RELEASING)
        val state = SeriesState(listOf(upcoming, frieren), ScoreFormat.POINT_100, busy = setOf(2))
        val edits = mutableListOf<Pair<Int, ListEdit>>()
        var opened: String? = null
        show("series") { SeriesScreen(state, connected, SeriesSort.NEXT_EPISODE, now, SeriesActions(onEdit = { series, edit -> edits += series.id to edit }, onOpen = { opened = it })) }
        compose.onNodeWithText("Ép. 6 disponible").assertIsDisplayed()
        compose.onNodeWithText("Ép. 1181 dans 2 h").assertIsDisplayed()
        compose.onNodeWithText("Ép. 5 / 28").assertIsDisplayed()
        compose.onNodeWithContentDescription("Marquer l'épisode suivant comme vu : One Piece").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Marquer l'épisode suivant comme vu : Frieren").performClick()
        compose.onNodeWithText("Frieren").performClick()
        compose.onNodeWithText("8,5 / 10").assertIsDisplayed()
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/series-dialog.png")
        compose.onNodeWithText("Ouvrir sur Crunchyroll").performClick()
        assertEquals(frieren.links.first().url, opened)
        // Un changement de statut attend la confirmation
        compose.onNodeWithText("Abandonner").performClick()
        assertEquals(1, edits.size)
        compose.onNodeWithText("Confirmer").performClick()
        assertEquals(listOf(1 to ListEdit.Step(1), 1 to ListEdit.Status(ListStatus.DROPPED)), edits)
    }

    @Test fun mySeriesSignedOut() {
        show("series-signed-out") { SeriesScreen(SeriesState(listOf(frieren)), Account(), SeriesSort.TITLE, 0, SeriesActions()) }
        compose.onNodeWithText("Connecter AniList").assertIsDisplayed()
        compose.onNodeWithText("Frieren").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "en-w411dp-h891dp-xhdpi") fun homeInEnglish() {
        val playing = NowPlaying(Platform.PRIME, Verdict.Sure("KILL BLUE", Episode(1, 1, "Let's Go to School"), Reason.PLAYER_SCREEN), true, 136_000, 1_500_000)
        show("home-english") { HomeScreen(playing, playing, emptyList(), granted, emptyMap(), emptyMap(), Account(), HomeActions()) }
        compose.onNodeWithText("Now playing").assertIsDisplayed()
        compose.onNodeWithText("Season 1, episode 1 · “Let's Go to School”").assertIsDisplayed()
    }
}

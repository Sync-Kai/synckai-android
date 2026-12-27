package app.synckai.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.Release
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.SeriesSort
import app.synckai.android.core.list.byDay
import app.synckai.android.core.list.weekOf
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.with
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.profile.Tally
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Profile
import app.synckai.android.data.Settings
import app.synckai.android.data.with
import app.synckai.android.service.Permissions
import app.synckai.android.service.ProfileState
import app.synckai.android.service.SeriesState
import app.synckai.android.ui.theme.SyncKaiTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Vérifie chaque écran et enregistre son image dans `build/outputs/roborazzi`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi", application = android.app.Application::class)
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val connected = Account(token = "x", expiresAt = Long.MAX_VALUE, since = 1_798_250_000_000)
    private val granted = Permissions(playback = true, screen = true)

    private fun isCut(text: String): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().isLineEllipsized(0)
    }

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
    @Test fun anUnknownTitleCanBeSearched() {
        val question = EntryAnswer(Platform.NETFLIX, "Ippo le challenger", 1, 1, null, emptyList())
        val finished = listOf(Watched(Platform.NETFLIX, "Ippo le challenger", Episode(1, 1, "Épisode 1"), Confidence.SURE, 1_798_337_036_728))
        val anime = emptyMap<String, AnimeAnswer>().with(AnimeAnswer(Platform.NETFLIX, "Ippo le challenger", anime = true, byUser = true))
        show("home-search") { HomeScreen(null, null, finished, granted, anime, emptyMap<String, EntryAnswer>().with(question), connected, HomeActions()) }
        compose.onNodeWithText("Introuvable sur AniList").assertIsDisplayed()
        compose.onNodeWithText("Rechercher").assertIsDisplayed()
    }

    @Test fun pickingAnEntryFoundWithAnotherTitle() {
        val found = EntryChoice(263, "Hajime no Ippo: THE FIGHTING!", "TV", 75, 2000, 1)
        var chosen: Pair<EntryChoice, List<EntryChoice>>? = null
        show("entry-picker") { EntryPicker(emptyList(), onSearch = { if (it == "Hajime no Ippo") listOf(found) else emptyList() }) { choice, all -> chosen = choice to all } }
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("Hajime")
        compose.onNodeWithText("Rechercher").performClick()
        compose.onNodeWithText("Aucune fiche pour ce titre. Essaies-en un autre.").assertIsDisplayed()
        field.performTextReplacement("Hajime no Ippo")
        compose.onNodeWithText("Rechercher").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/entry-found.png")
        compose.onNodeWithText(found.title).performClick()
        assertEquals(found to listOf(found), chosen)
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

    private val now = 1_798_340_000_000
    private val frieren = Series(
        1, "Frieren", progress = 5, episodes = 28, minutes = 24, updatedAt = now, airing = AiringStatus.FINISHED, score = 85.0,
        links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/series/x"), PlatformLink(Platform.NETFLIX, "https://www.netflix.com/title/1")),
    )

    @Test fun mySeries() {
        val upcoming = Series(2, "Tensei Shitara Slime Datta Ken 4th Season", progress = 1180, updatedAt = now, next = NextEpisode(1181, now + 98 * 86_400_000L), airing = AiringStatus.RELEASING, links = frieren.links.take(1))
        val dormant = Series(3, "Isekai Nonbiri Nouka", progress = 3, episodes = 12, minutes = 24, updatedAt = now - 40 * 86_400_000L, airing = AiringStatus.FINISHED, links = frieren.links.drop(1))
        val state = SeriesState(listOf(upcoming, frieren, dormant), ScoreFormat.POINT_100, busy = setOf(2))
        val edits = mutableListOf<Pair<Int, ListEdit>>()
        val opened = mutableListOf<String>()
        show("series") {
            Column {
                Box(Modifier.weight(1f)) { SeriesScreen(state, connected, SeriesSort.NEXT_EPISODE, now, SeriesActions(onEdit = { series, edit -> edits += series.id to edit }, onOpen = opened::add)) }
                SectionBar(Section.WATCHING) {}
            }
        }
        compose.onNodeWithText("Ép. 6 disponible").assertIsDisplayed()
        // Vu sur l'émulateur : la date était coupée par « En diffusion » et le logo
        listOf("Ép. 1181 dans 98 j", "En diffusion").forEach { assertFalse("$it est coupé", isCut(it)) }
        compose.onNodeWithText("Ép. 5 / 28").assertIsDisplayed()
        compose.onNodeWithText("≈ 13 h à rattraper · 2 séries").assertIsDisplayed()
        compose.onNodeWithContentDescription("Marquer l'épisode suivant comme vu : Tensei Shitara Slime Datta Ken 4th Season").performClick()
        compose.onNodeWithContentDescription("Marquer l'épisode suivant comme vu : Frieren").performClick()
        assertEquals("un changement est déjà en route", listOf<Pair<Int, ListEdit>>(1 to ListEdit.Step(1)), edits)
        compose.onNodeWithContentDescription("Ouvrir Frieren sur Crunchyroll").performClick()
        assertEquals(listOf(frieren.links.first().url), opened)
        // Rien vu depuis 40 jours : repliée à part
        compose.onNodeWithText("Isekai Nonbiri Nouka").assertDoesNotExist()
        compose.onNodeWithText("Séries en sommeil").performClick()
        compose.onNodeWithText("Isekai Nonbiri Nouka").assertExists()
        // Un changement de statut attend la confirmation
        compose.onNodeWithContentDescription("Actions : Frieren").performClick()
        compose.onNodeWithText("Abandonner").performClick()
        assertEquals(1, edits.size)
        compose.onNodeWithText("Confirmer").performClick()
        assertEquals(1 to ListEdit.Status(ListStatus.DROPPED), edits.last())
    }

    @Test fun ratingASeries() {
        show("series-rated") { SeriesScreen(SeriesState(listOf(frieren), ScoreFormat.POINT_100), connected, SeriesSort.TITLE, now, SeriesActions()) }
        compose.onNodeWithContentDescription("Actions : Frieren").performClick()
        compose.onNodeWithText("Noter…").performClick()
        compose.onNodeWithText("8,5 / 10").assertIsDisplayed()
        compose.onNodeWithText("Enregistrer la note").assertIsNotEnabled()
    }

    @Test fun mySeriesSignedOut() {
        show("series-signed-out") { SeriesScreen(SeriesState(listOf(frieren)), Account(), SeriesSort.TITLE, now, SeriesActions()) }
        compose.onNodeWithText("Connecter AniList").assertIsDisplayed()
        compose.onNodeWithText("Frieren").assertDoesNotExist()
    }

    @Test fun scheduleOfTheWeek() {
        val zone = ZoneId.of("Europe/Paris")
        val today = LocalDate.of(2026, 12, 26)
        fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
        val slime = Series(2, "Tensei Shitara Slime Datta Ken 4th Season", progress = 8, links = frieren.links.drop(1))
        val bare = Series(3, "Isekai Nonbiri Nouka", progress = 3)
        // Deux épisodes de Frieren le même jour
        val releases = listOf(Release(1, 1, 5, at(26, 9)), Release(2, 1, 6, at(26, 9)), Release(3, 2, 9, at(26, 23, 30)), Release(4, 3, 4, at(26, 17)), Release(5, 2, 8, at(22, 17)))
        val days = releases.byDay(weekOf(today, DayOfWeek.MONDAY), listOf(frieren, slime, bare), at(26, 12), zone)
        val opened = mutableListOf<String>()
        show("schedule") {
            Column {
                Box(Modifier.weight(1f)) { ScheduleScreen(days, today, failed = false, connected, onRetry = {}, onOpen = opened::add, onSignIn = {}) }
                SectionBar(Section.AGENDA) {}
            }
        }
        compose.onNodeWithText("Samedi 26").assertIsDisplayed()
        compose.onNodeWithText("Vu · 10:00 Crunchyroll · Japon 09:00").assertIsDisplayed()
        compose.onNodeWithText("Sorti · 10:00 Crunchyroll · Japon 09:00").assertIsDisplayed()
        compose.onNodeWithText("À venir · dim. 00:30 Netflix · Japon 23:30").assertIsDisplayed()
        // Aucune plateforme connue : l'heure japonaise seule
        compose.onNodeWithText("À venir · Japon 17:00").assertIsDisplayed()
        assertFalse("le numéro est coupé", isCut(" · Ép. 9"))
        compose.onNodeWithContentDescription("Ouvrir Tensei Shitara Slime Datta Ken 4th Season sur Netflix").performClick()
        assertEquals(slime.links.map { it.url }, opened)
        compose.onNodeWithContentDescription("mardi 22 décembre, 1 épisode").performClick()
        compose.onNodeWithText(" · Ép. 8").assertIsDisplayed()
        compose.onNodeWithText(" · Ép. 9").assertDoesNotExist()
        compose.onNodeWithContentDescription("mercredi 23 décembre, Aucun épisode").performClick()
        compose.onNodeWithText("Aucun épisode").assertIsDisplayed()
    }

    @Test fun scheduleWithoutAnAnswer() {
        var retried = 0
        show("schedule-failed") { ScheduleScreen(null, LocalDate.of(2026, 12, 26), failed = true, connected, onRetry = { retried++ }, onOpen = {}, onSignIn = {}) }
        compose.onNodeWithText("Chargement de la semaine…").assertDoesNotExist()
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, retried)
    }

    @Test fun scheduleSignedOut() {
        show("schedule-signed-out") { ScheduleScreen(emptyList(), LocalDate.of(2026, 12, 26), failed = false, Account(), onRetry = {}, onOpen = {}, onSignIn = {}) }
        compose.onNodeWithText("Connecter AniList").assertIsDisplayed()
        compose.onNodeWithText("Aucun épisode cette semaine pour tes séries en cours.").assertDoesNotExist()
    }

    /** Écran plus haut que le téléphone : l'image montre tous les blocs. */
    @Test @Config(qualifiers = "fr-w411dp-h1700dp-xhdpi") fun profile() {
        val stats = ProfileStats(
            258, 940, 54.0, ScoreFormat.POINT_10, 76.2,
            statuses = mapOf(ListStatus.CURRENT to 12, ListStatus.COMPLETED to 215, ListStatus.PAUSED to 23, ListStatus.DROPPED to 8, ListStatus.PLANNING to 67),
            scores = (1..10).associateWith { if (it < 5) 0 else it * 3 },
            genres = listOf(Tally("Fantasy", 120, 77.0), Tally("Slice of Life", 64, 81.2), Tally("Drama", 40)),
            formats = listOf(Tally("TV", 190), Tally("MOVIE", 30)),
            decades = mapOf(1990 to 1, 2010 to 90, 2020 to 167),
        )
        val opened = mutableListOf<String>()
        var signedOut = 0
        val actions = ProfileActions(onOpen = opened::add, onSignOut = { signedOut++ })
        show("profile") {
            Column {
                Box(Modifier.weight(1f)) { ProfileScreen(listOf(ServiceProfile("AniList", connected, ProfileState(Profile("Exemple", null, "https://anilist.co/user/Exemple", stats)), actions))) }
                SectionBar(Section.PROFILE) {}
            }
        }
        listOf("Exemple", "AniList · connecté", "258", "7,6 / 10", "Tranche de vie", "8,1", "Film").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        compose.onNodeWithContentDescription("8, 24 animes").assertIsDisplayed()
        compose.onNodeWithContentDescription("1990, 1 anime").assertIsDisplayed()
        compose.onNodeWithText("STUDIOS").assertDoesNotExist()
        compose.onNodeWithText("Voir mon profil").performClick()
        assertEquals(listOf("https://anilist.co/user/Exemple"), opened)
        compose.onNodeWithText("Se déconnecter").performClick()
        assertEquals(1, signedOut)
    }

    @Test fun profileNotReadYet() {
        var state by mutableStateOf(ProfileState(loading = true))
        var account by mutableStateOf(connected)
        var retried = 0
        show("profile-loading") { ProfileScreen(listOf(ServiceProfile("AniList", account, state, ProfileActions(onRetry = { retried++ })))) }
        compose.onNodeWithText("Chargement de ton profil…").assertIsDisplayed()
        state = ProfileState(failed = true)
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, retried)
        account = Account(since = 1)
        compose.onNodeWithText("Connecter AniList").assertIsDisplayed()
        compose.onNodeWithText("Réessayer").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "en-w411dp-h891dp-xhdpi") fun homeInEnglish() {
        val playing = NowPlaying(Platform.PRIME, Verdict.Sure("KILL BLUE", Episode(1, 1, "Let's Go to School"), Reason.PLAYER_SCREEN), true, 136_000, 1_500_000)
        show("home-english") { HomeScreen(playing, playing, emptyList(), granted, emptyMap(), emptyMap(), Account(), HomeActions()) }
        compose.onNodeWithText("NOW PLAYING").assertIsDisplayed()
        compose.onNodeWithText("Season 1, episode 1 · “Let's Go to School”").assertIsDisplayed()
    }
}

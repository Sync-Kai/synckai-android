package app.synckai.android.ui

import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.foundation.Image
import android.provider.Settings as AndroidSettings
import app.synckai.android.service.UpdateStep
import app.synckai.android.service.ChoicesState
import app.synckai.android.data.TitleLanguage
import app.synckai.android.core.profile.NoticeGroup
import app.synckai.android.core.profile.AccountChoices
import app.synckai.android.core.profile.VoicedRole
import app.synckai.android.core.profile.AnimeCast
import app.synckai.android.core.list.Gap
import app.synckai.android.core.list.ListSort
import app.synckai.android.service.RecoSource
import app.synckai.android.service.CritiqueState
import app.synckai.android.core.list.Critique
import app.synckai.android.service.Around
import app.synckai.android.core.list.Topic
import app.synckai.android.core.list.Friend
import app.synckai.android.service.OriginState
import app.synckai.android.service.Heart
import app.synckai.android.core.list.Origin
import app.synckai.android.service.Members
import app.synckai.android.core.list.Crowd
import app.synckai.android.core.list.Circle
import app.synckai.android.service.MembersState
import app.synckai.android.service.MemberState
import app.synckai.android.service.Chat
import app.synckai.android.core.list.Bond
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.isSelectable
import app.synckai.android.core.matching.pick
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import app.synckai.android.ui.theme.colors
import app.synckai.android.ui.theme.dayColors
import app.synckai.android.core.profile.Guess
import app.synckai.android.core.profile.GuessChoice
import app.synckai.android.core.list.Likeable
import app.synckai.android.data.ThemeChoice
import app.synckai.android.service.DuoState
import app.synckai.android.core.list.Closeness
import app.synckai.android.core.list.Duo
import app.synckai.android.core.profile.sky
import app.synckai.android.core.profile.GuessGame
import app.synckai.android.core.list.Voice
import app.synckai.android.core.list.HeardRole
import app.synckai.android.service.BellState
import app.synckai.android.core.list.BellKind
import app.synckai.android.core.list.BellItem
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import app.synckai.android.data.ListFormat
import androidx.compose.foundation.background
import androidx.compose.ui.test.swipe
import app.synckai.android.service.SeriesUndo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.test.junit4.StateRestorationTester
import app.synckai.android.core.profile.YearReview
import app.synckai.android.core.profile.review
import app.synckai.android.core.profile.YearEntry
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlowRow
import java.time.LocalTime
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.padding
import app.synckai.android.core.kai.Costume
import app.synckai.android.core.kai.Holiday
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import app.synckai.android.service.ListsState
import app.synckai.android.core.list.SeenEpisode
import app.synckai.android.core.list.Resume
import app.synckai.android.core.list.AnimeList
import app.synckai.android.core.list.ListAnime
import app.synckai.android.service.SeriesNotice
import app.synckai.android.service.SeriesForm
import app.synckai.android.core.list.OwnEntry
import app.synckai.android.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsFocused
import app.synckai.android.service.Likers
import androidx.compose.ui.test.longClick
import androidx.compose.foundation.layout.size
import app.synckai.android.core.list.ListSide
import kotlinx.coroutines.delay
import org.junit.Assert.assertNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import app.synckai.android.data.BackupError
import app.synckai.android.data.Backup
import app.synckai.android.service.Aligning
import app.synckai.android.service.Aligned
import app.synckai.android.service.CompareState
import app.synckai.android.service.AutoCopyState
import app.synckai.android.service.CopyProblem
import app.synckai.android.core.list.Comparison
import app.synckai.android.core.list.Difference
import app.synckai.android.core.list.ListDiff
import app.synckai.android.core.list.Delays
import androidx.compose.ui.test.isPopup
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.unit.dp
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.AnimeCharacter
import app.synckai.android.core.list.AnimeDetails
import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.Birthday
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.Person
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.PersonRole
import app.synckai.android.core.list.Like
import app.synckai.android.core.list.Reply
import app.synckai.android.core.list.Ranking
import app.synckai.android.core.list.RelatedAnime
import app.synckai.android.core.list.Relation
import app.synckai.android.core.list.MediaReview
import app.synckai.android.core.list.StaffMember
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.Announced
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.Franchise
import app.synckai.android.core.list.FranchiseEntry
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.Release
import app.synckai.android.core.list.ScheduleDay
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.SearchFilters
import app.synckai.android.core.list.SearchSort
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.SeriesSort
import app.synckai.android.core.list.RecoCard
import app.synckai.android.core.list.RecoFilter
import app.synckai.android.core.list.RecoFormat
import app.synckai.android.core.list.RecoItem
import app.synckai.android.core.list.RecoReason
import app.synckai.android.core.list.Upcoming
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
import app.synckai.android.core.sync.Activity
import app.synckai.android.core.sync.Doubt
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.Review
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.FoundAnime
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Profile
import app.synckai.android.data.Settings
import app.synckai.android.service.AnimePageState
import app.synckai.android.service.SearchState
import app.synckai.android.service.AnnouncedState
import app.synckai.android.service.FeedState
import app.synckai.android.service.Talk
import app.synckai.android.service.OrderState
import app.synckai.android.service.Permissions
import app.synckai.android.service.PersonState
import app.synckai.android.service.ProfileState
import app.synckai.android.service.RecoState
import app.synckai.android.service.SeriesState
import app.synckai.android.service.SimilarState
import app.synckai.android.service.SynopsisTranslation
import app.synckai.android.service.ToRate
import app.synckai.android.service.TranslationStep
import app.synckai.android.ui.theme.SyncKaiTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasText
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
import java.util.Locale

/** Vérifie chaque écran et enregistre son image dans `build/outputs/roborazzi`. */
/** Un jour sans fête : Kai n'est pas déguisé. */
private val SPRING = LocalDate.of(2026, 5, 12)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi", application = android.app.Application::class)
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val connected = Account(token = "x", expiresAt = Long.MAX_VALUE, since = 1_798_250_000_000)
    private fun profileOf(account: Account, state: ProfileState = ProfileState(), actions: ProfileActions = ProfileActions(), service: Tracker = Tracker.ANILIST) = ServiceProfile(service, account, state, actions)
    private val granted = Permissions(playback = true, screen = true)

    private fun isCut(text: String): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().isLineEllipsized(0)
    }

    private fun show(name: String, light: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { SyncKaiTheme(light) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content) } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun welcome() {
        show("welcome") { WelcomeScreen(Permissions(playback = true, screen = false)) {} }
        compose.onNodeWithText("Autorisé").assertExists()
        // Le consentement passe avant les réglages d'Android
        compose.onNodeWithText("Autoriser").performScrollTo().performClick()
        compose.onNodeWithText("J'accepte").assertIsDisplayed()
    }

    /** Une autorisation déjà donnée garde son raccourci, sans repasser par le consentement. */
    @Test fun openingAGrantedPermission() {
        show("permissions-granted") { Column(Modifier.padding(16.dp)) { PermissionCards(granted) } }
        compose.onNodeWithText("Autoriser").assertDoesNotExist()
        val app = shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>())
        for ((title, action) in listOf("Suivi de la lecture" to AndroidSettings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, "Lecture de l'écran" to AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)) {
            compose.onNodeWithContentDescription("Ouvrir les réglages, $title").performClick()
            assertEquals(action, app.nextStartedActivity.action)
        }
        compose.onNodeWithText("J'accepte").assertDoesNotExist()
    }

    /** Entière, puis recadrée comme dans une liste, un rond et une bannière. */
    @Test fun theDrawingOfAHiddenImage() = show("cover-hidden") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (size in listOf(DpSize(140.dp, 200.dp), DpSize(44.dp, 62.dp), DpSize(44.dp, 44.dp), DpSize(300.dp, 72.dp))) {
                Image(painterResource(R.drawable.cover_hidden), null, Modifier.size(size), contentScale = ContentScale.Crop)
            }
        }
    }

    @Test fun aCopyFromTheWelcomePage() {
        var moving = false
        compose.setContent { SyncKaiTheme { WelcomeScreen(Permissions(playback = true, screen = false), { moving = true }) {} } }
        compose.onNodeWithText("J'ai déjà une copie de SyncKai").performScrollTo().performClick()
        assertTrue(moving)
    }

    @Test fun kaiLeavesHisBox() {
        var state by mutableStateOf(BackupState())
        var connected by mutableStateOf(emptySet<Tracker>())
        var permissions by mutableStateOf(Permissions(playback = false, screen = false))
        val asked = mutableListOf<Tracker>()
        var chosen = 0
        var done = 0
        show("moving-start") { MovingScreen(state, BackupActions(onImport = { chosen++ }), permissions, connected, asked::add, {}) { done++ } }
        compose.onNodeWithText("Encore 3 étapes et tout est comme avant.").assertIsDisplayed()
        compose.onNodeWithText("Choisir ma copie").performScrollTo().performClick()
        assertEquals(1, chosen)
        state = BackupState(BackupError.OTHER_FILE.message, failed = true)
        compose.onNodeWithText("Ce fichier n'est pas une sauvegarde SyncKai.").assertExists()
        state = BackupState(R.string.backup_done)
        compose.onNodeWithText("Choisir ma copie").assertDoesNotExist()
        compose.onNodeWithText("Encore 2 étapes et tout est comme avant.").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/moving-accounts.png")
        compose.onNodeWithText("Connecter AniList").performScrollTo().performClick()
        assertEquals(listOf(Tracker.ANILIST), asked)
        // Le message disparaît, l'étape reste faite
        state = BackupState()
        connected = setOf(Tracker.ANILIST)
        compose.onNodeWithText("Encore 1 étape et tout est comme avant.").assertExists()
        compose.onNodeWithText("Connecter MyAnimeList").assertExists()
        compose.onNodeWithText("Commencer").assertDoesNotExist()
        permissions = granted
        compose.onNodeWithText("Tout est comme avant.").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/moving-done.png")
        compose.onNodeWithText("Commencer").performScrollTo().performClick()
        assertEquals(1, done)
    }

    @Test fun kaiInHisBoxOnALightPage() {
        show("light-moving", light = true) { MovingScreen(BackupState(), BackupActions(), granted, emptySet(), {}, {}) {} }
        compose.onNodeWithText("Encore 2 étapes et tout est comme avant.").assertIsDisplayed()
    }

    @Test fun connectingAnAccount() {
        val asked = mutableListOf<Tracker>()
        var privacy = false
        show("connect") { ConnectScreen({ privacy = true }, asked::add) }
        compose.onNodeWithText("Connecter AniList").performClick()
        compose.onNodeWithText("Connecter MyAnimeList").performClick()
        assertEquals(listOf(Tracker.ANILIST, Tracker.MAL), asked)
        compose.onNodeWithText("Ta liste est à jour au générique").assertIsDisplayed()
        compose.onNodeWithText("Confidentialité").performScrollTo().performClick()
        assertTrue(privacy)
    }

    @Test fun theTwoAccounts() {
        var asked = 0
        val stats = ProfileStats(animes = 258, episodes = 3120, days = 54.0)
        var signedOut = 0
        val aniList = profileOf(connected, ProfileState(Profile("Exemple", null, "https://anilist.co/user/Exemple", stats)), actions = ProfileActions(onSignOut = { signedOut++ }))
        show("settings-accounts") {
            Column {
                Box(Modifier.weight(1f)) { SettingsScreen(Settings(), granted, emptyList(), listOf(aniList, profileOf(Account(), actions = ProfileActions(onSignIn = { asked++ }), service = Tracker.MAL)), SettingsActions()) }
                SectionBar(Section.SETTINGS) {}
            }
        }
        compose.onNodeWithText("Comptes").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-accounts-page.png")
        listOf("Exemple · connecté", "Non connecté").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("Connecter MyAnimeList").performClick()
        assertEquals(1, asked)
        compose.onNodeWithText("Déconnecter").performClick()
        assertEquals(1, signedOut)
        compose.onNodeWithText("Disponible quand AniList et MyAnimeList sont connectés tous les deux.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("MAL").assertIsNotEnabled()
    }

    @Test fun activityOnBothServices() {
        val both = seen("Frieren", 5, sync = ListSync(catalog.id, SyncResult.SAVED, 5, catalog.title)).copy(mal = ListSync(catalog.id, SyncResult.SAVED, 5, catalog.title))
        val missing = seen("Ranma", 3, sync = ListSync(2, SyncResult.SAVED, 3, "Ranma 1/2")).copy(mal = ListSync(2, SyncResult.NOT_LISTED, 3))
        val left = seen("Fool Night", 1, sync = ListSync(3, SyncResult.SAVED, 1, "Fool Night"))
        show("activity-both") { ActivityScreen(Activity(waiting = listOf(left), recent = listOf(both, missing)), emptyMap(), AnnouncedState(), { false }, connected, ActivityActions()) }
        listOf("AniList et MyAnimeList", "pas sur MyAnimeList", "Crunchyroll → MyAnimeList").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
    }

    private val catalog = EntryChoice(154587, "Sousou no Frieren", "TV", 28, 2023, 5)
    private val catalog2 = EntryChoice(182255, "Sousou no Frieren 2nd Season", "TV", 10, 2026, 5)
    private fun seen(series: String?, number: Int?, platform: Platform = Platform.CRUNCHYROLL, season: Int? = null, sync: ListSync? = null) =
        Watched(platform, series, Episode(season, number, null), Confidence.SURE, 1_798_300_000_000 + (number ?: 0), sync)

    @Test fun activityWithNothing() {
        show("activity-empty") {
            Column {
                Box(Modifier.weight(1f)) { ActivityScreen(Activity(), emptyMap(), AnnouncedState(), { false }, connected, ActivityActions()) }
                SectionBar(Section.ACTIVITY) {}
            }
        }
        compose.onNodeWithText("Rien à vérifier pour le moment.").assertIsDisplayed()
        compose.onNodeWithText("Aucune synchro pour l'instant.").assertIsDisplayed()
        compose.onNodeWithText("EN ATTENTE").assertDoesNotExist()
        compose.onNodeWithText("SUITES ANNONCÉES").assertDoesNotExist()
    }

    /** Écran plus haut que le téléphone : l'image montre toutes les sections. */
    @Test @Config(qualifiers = "fr-w411dp-h1500dp-xhdpi") fun activityWithEverySection() {
        val waiting = seen("Kill Blue", 2, Platform.PRIME, 1)
        val review = seen("Frieren", 5)
        val sent = seen("Mushoku Tensei", 5, Platform.NETFLIX, 2, ListSync(146065, SyncResult.SAVED, 5, "Mushoku Tensei II"))
        val question = EntryAnswer(Platform.CRUNCHYROLL, "Frieren", null, 5, null, listOf(catalog, catalog2))
        val sequels = (1..5).map { Announced(Upcoming(it, "Suite $it", format = "TV", year = 2027, month = 1, day = 10)) }
        val asked = mutableListOf<String>()
        var confirmed: Pair<Watched, EntryChoice>? = null
        show("activity") {
            Column {
                Box(Modifier.weight(1f)) {
                    ActivityScreen(
                        Activity(listOf(waiting), listOf(Review(review, Doubt.ENTRY, question)), listOf(sent)),
                        emptyMap(),
                        AnnouncedState(sequels),
                        { false },
                        connected,
                        ActivityActions(
                            onRetry = { asked += "réessayer" },
                            onAbandon = { asked += "abandonner ${it.series}" },
                            onExclude = { asked += "exclure ${it.series}" },
                            onIgnore = { asked += "ignorer ${it.series}" },
                            onConfirm = { watched, _, choice -> confirmed = watched to choice },
                        ),
                    )
                }
                SectionBar(Section.ACTIVITY, toCheck = 1) {}
            }
        }
        listOf("EN ATTENTE · 1", "À VÉRIFIER · 1", "SUITES ANNONCÉES", "DERNIÈRES SYNCHROS", "Frieren · E5 · Crunchyroll", "Mushoku Tensei · S2 · E5", "→ Mushoku Tensei II · épisode 5").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Suite 4").assertDoesNotExist()
        compose.onNodeWithText("2 autres suites annoncées").performClick()
        compose.onNodeWithText("Suite 5").assertExists()
        compose.onNodeWithText("Réessayer").performClick()
        compose.onNodeWithText("Abandonner").performClick()
        compose.onNodeWithText("Ignorer").performClick()
        compose.onNodeWithText("Ne plus synchroniser").performClick()
        assertEquals(listOf("réessayer", "abandonner Kill Blue", "ignorer Frieren", "exclure Frieren"), asked)
        // Une autre fiche et un autre numéro que ceux proposés
        compose.onNodeWithText("Sousou no Frieren 2nd Season").performClick()
        val number = compose.onNodeWithContentDescription("Épisode sur la fiche")
        number.performTextReplacement("11")
        compose.onNodeWithText("Entre 1 et 10 pour cette fiche.").assertIsDisplayed()
        compose.onNodeWithText("Confirmer").assertIsNotEnabled()
        number.performTextReplacement("4")
        // « Où commence la suite ? » s'ouvre au-dessus
        compose.onNodeWithText("Confirmer").performScrollTo().performClick()
        assertEquals(review to catalog2.copy(progress = 4), confirmed)
    }

    @Test fun correctingASync() {
        val sent = seen("Frieren", 5, sync = ListSync(catalog.id, SyncResult.SAVED, 5, catalog.title))
        val entries = emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.CRUNCHYROLL, "Frieren", null, 5, catalog, listOf(catalog, catalog2)))
        var confirmed: EntryChoice? = null
        show("activity-recent") { ActivityScreen(Activity(recent = listOf(sent)), entries, AnnouncedState(), { false }, connected, ActivityActions(onConfirm = { _, _, choice -> confirmed = choice })) }
        compose.onNodeWithContentDescription("Corriger Frieren · E5").performClick()
        compose.onNodeWithText("Pense à corriger « Sousou no Frieren » sur ta liste (épisode 5 y a été enregistré).").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/activity-correcting.png")
        compose.onNodeWithText("Sousou no Frieren 2nd Season").performClick()
        compose.onNodeWithText("Confirmer").performScrollTo().performClick()
        assertEquals(catalog2, confirmed)
        compose.onNodeWithText("Rien à vérifier pour le moment.").assertExists()
    }

    private val railgun = EntryAnswer(Platform.CRUNCHYROLL, "Railgun", null, 12, EntryChoice(1, "Railgun", "TV", 12, 2009, 12), emptyList())
    private val railgun2 = EntryChoice(2, "Railgun S", "TV", 12, 2013, null)

    /** Crunchyroll compte jusqu'à 24, AniList a deux fiches de 12. */
    @Test @Config(qualifiers = "fr-w411dp-h1200dp-xhdpi") fun whereTheSequelStarts() {
        val watched = seen("Railgun", 15)
        val question = railgun.copy(number = 15, entry = null, choices = listOf(railgun2))
        var confirmed: EntryChoice? = null
        show("activity-sequel") {
            ActivityScreen(Activity(reviews = listOf(Review(watched, Doubt.ENTRY, question))), emptyMap<String, EntryAnswer>().with(railgun), AnnouncedState(), { false }, connected, ActivityActions(onConfirm = { _, _, choice -> confirmed = choice }))
        }
        compose.onNodeWithText("Où commence la suite ?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Épisode 13").assertIsSelected()
        compose.onNodeWithText("Prochain : l'épisode 16 ira sur « Railgun S », épisode 4.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Épisode 14").performClick().assertIsSelected()
        compose.onNodeWithText("Confirmer").performScrollTo().performClick()
        assertEquals(railgun2.copy(progress = 2), confirmed)
    }

    /** Fiche trop courte et rien d'avant : préremplie, elle partirait finie dans les listes. */
    @Test @Config(qualifiers = "fr-w411dp-h1400dp-xhdpi") fun anUnknownStartIsAsked() {
        val question = railgun.copy(number = 28, entry = null, choices = listOf(railgun2))
        var confirmed: EntryChoice? = null
        show("activity-sequel-unknown") {
            ActivityScreen(Activity(reviews = listOf(Review(seen("Railgun", 28), Doubt.ENTRY, question))), emptyMap(), AnnouncedState(), { false }, connected, ActivityActions(onConfirm = { _, _, choice -> confirmed = choice }))
        }
        compose.onNodeWithText("Confirmer").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Épisode 17").assertIsNotSelected()
        compose.onNodeWithContentDescription("Épisode 25").performClick().assertIsSelected()
        compose.onNodeWithText("Confirmer").performClick()
        assertEquals(railgun2.copy(progress = 4), confirmed)
    }

    @Test fun whereTheSequelStartsWhilePlaying() {
        val playing = NowPlaying(Platform.CRUNCHYROLL, Verdict.Sure("Railgun", Episode(null, 13, null), Reason.PLAYER_SCREEN), true, 409_000, 1_426_000)
        val entries = emptyMap<String, EntryAnswer>().with(railgun).with(railgun.copy(number = 13, entry = null, choices = listOf(railgun2.copy(progress = 1))))
        var chosen: EntryChoice? = null
        show("playing-sequel") { NowPlayingCard(playing, emptyMap(), entries, NowPlayingActions(onChoose = { _, choice -> chosen = choice })) }
        compose.onNodeWithText("Choisir").performClick()
        compose.onNodeWithText("Railgun S").performClick()
        assertEquals("la question d'abord", null, chosen)
        compose.onNodeWithContentDescription("Épisode 13").assertIsSelected()
        compose.onNodeWithText("Confirmer").performClick()
        assertEquals(railgun2.copy(progress = 1), chosen)
    }

    @Test fun aRuleIsForgottenInTheSettings() {
        val rule = railgun.copy(number = 15).pick(railgun2.copy(progress = 3))
        var forgotten: EntryAnswer? = null
        show("settings-rule") { SettingsScreen(Settings(), granted, emptyList(), emptyList(), SettingsActions(onForget = { forgotten = it }), matches = listOf(rule)) }
        compose.onNodeWithText("Synchronisation", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Correspondances mémorisées", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Railgun · dès l'épisode 13").assertIsDisplayed()
        compose.onNodeWithContentDescription("Oublier Railgun · dès l'épisode 13").performClick()
        assertEquals(rule, forgotten)
    }

    @Test fun reviewsWithoutAnEntryToChoose() {
        val unknown = seen(null, 5, Platform.NETFLIX)
        val doubtful = seen("The Boys", 1, Platform.PRIME)
        val answers = mutableListOf<String>()
        show("activity-doubts") {
            ActivityScreen(
                Activity(reviews = listOf(Review(unknown, Doubt.SERIES, null), Review(doubtful, Doubt.ANIME, null))),
                emptyMap(),
                AnnouncedState(),
                { false },
                connected,
                ActivityActions(onAnime = { answers += "anime" }, onExclude = { answers += "pas un anime" }, onIgnore = { answers += "ignoré" }),
            )
        }
        compose.onNodeWithText("Série inconnue · E5 · Netflix").assertIsDisplayed()
        compose.onNodeWithText("Confirmer").assertDoesNotExist()
        listOf("Ignorer", "Pas un anime", "C'est un anime").forEach { compose.onNodeWithText(it).performClick() }
        assertEquals(listOf("ignoré", "pas un anime", "anime"), answers)
    }

    /** « Ippo le challenger » sur Netflix : aucune fiche à ce titre. */
    @Test fun searchingAnotherEntry() {
        val watched = seen("Ippo le challenger", 1, Platform.NETFLIX, 1)
        val question = EntryAnswer(Platform.NETFLIX, "Ippo le challenger", 1, 1, null, emptyList())
        val found = EntryChoice(263, "Hajime no Ippo: THE FIGHTING!", "TV", 75, 2000, 1)
        var confirmed: Pair<EntryAnswer, EntryChoice>? = null
        show("activity-search") {
            ActivityScreen(
                Activity(reviews = listOf(Review(watched, Doubt.NOT_FOUND, question))),
                emptyMap(),
                AnnouncedState(),
                { false },
                connected,
                ActivityActions(onSearch = { _, title -> if (title == "Hajime no Ippo") listOf(found) else null }, onConfirm = { _, answer, choice -> confirmed = answer to choice }),
            )
        }
        compose.onNodeWithText("Aucune fiche proposée : utilise la recherche.").assertIsDisplayed()
        compose.onNodeWithText("Confirmer").assertIsNotEnabled()
        val field = compose.onNodeWithText("Autre fiche…")
        field.performTextInput("Hajime")
        compose.onNodeWithContentDescription("Rechercher").performClick()
        compose.onNodeWithText("AniList ne répond pas. Réessaie dans un instant.").assertIsDisplayed()
        compose.onNodeWithText("Hajime").performTextReplacement("Hajime no Ippo")
        compose.onNodeWithContentDescription("Rechercher").performClick()
        compose.onNodeWithText("RÉSULTATS (1)").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/activity-found.png")
        compose.onNodeWithText(found.title).performClick()
        compose.onNodeWithText("Confirmer").performClick()
        // La fiche trouvée reste proposée pour l'épisode suivant
        assertEquals(question.copy(choices = listOf(found)) to found, confirmed)
    }

    @Test fun nowPlaying() {
        val playing = NowPlaying(Platform.NETFLIX, Verdict.Sure("Sword Art Online", Episode(3, 3, "Les massifs lointains"), Reason.SERIES_PAGE), true, 409_000, 1_426_000)
        var answered: Pair<String, Boolean>? = null
        show("series-playing") {
            SeriesScreen(SeriesState(listOf(frieren), ScoreFormat.POINT_100), connected, SeriesSort.TITLE, now, SeriesActions()) {
                item { NowPlayingCard(playing, emptyMap(), emptyMap(), NowPlayingActions(onAnswer = { _, series, anime -> answered = series to anime })) }
            }
        }
        listOf("EN LECTURE", "Sword Art Online", "Saison 3, épisode 3 · « Les massifs lointains »", "Frieren").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Non").performClick()
        assertEquals("Sword Art Online" to false, answered)
    }

    @Test fun watchOrder() {
        fun entry(id: Int, title: String, year: Int, status: AiringStatus = AiringStatus.FINISHED, format: String = "TV") =
            FranchiseEntry(id, title, format = format, status = status, year = year, month = 1, day = 10, season = AnimeSeason.WINTER, seasonYear = year, links = frieren.links.take(1))
        val entries = listOf(
            entry(1, "Sousou no Frieren", 2020), entry(2, "Sousou no Frieren Season 2", 2021), entry(3, "Sousou no Frieren Season 3", 2022), entry(4, "Sousou no Frieren Season 4", 2023),
            entry(5, "Sousou no Frieren Season 5", 2024), entry(6, "Sousou no Frieren Season 6", 2027, AiringStatus.NOT_YET_RELEASED), entry(7, "Sousou no Frieren: Marumaru no Mahou", 2023, format = "ONA"),
        )
        val franchise = Franchise(4, entries.associateBy { it.id }, (1..6).toList(), listOf(7))
        val list = (1..3).associateWith { ListEntry(ListStatus.COMPLETED) } + (4 to ListEntry(ListStatus.CURRENT, 5))
        val sequel = Announced(Upcoming(6, "Sousou no Frieren Season 6", format = "TV"))
        var announced by mutableStateOf(AnnouncedState(listOf(sequel)))
        val opened = mutableListOf<String>()
        show("watch-order") {
            WatchOrder(OrderState(4, "Sousou no Frieren Season 4", franchise, list), announced, OrderActions(onOpen = { opened += it }, onAdd = { announced = AnnouncedState(listOf(it.copy(status = ListStatus.PLANNING))) }))
        }
        listOf("3 / 5 vus", "Ensuite : Season 5", "3 vus", "Ici", "Ép. 5", "Annoncée · 10 janv. 2027", "Ordre de sortie, pas l'ordre de l'histoire").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Season 2").assertDoesNotExist()
        compose.onNodeWithText("3 vus").performClick()
        compose.onNodeWithText("Season 2").performClick()
        assertEquals(listOf("https://anilist.co/anime/2"), opened)
        compose.onNodeWithText("+ À regarder").performScrollTo().performClick()
        compose.onNodeWithText("+ À regarder").assertDoesNotExist()
        compose.onNodeWithText("À regarder").assertExists()
        compose.onNodeWithText("Tout").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/watch-order-all.png")
        compose.onNodeWithText("Marumaru no Mahou").assertExists()
    }

    @Test fun watchOrderWithNothingToShow() {
        var state by mutableStateOf(OrderState(1, "Frieren", failed = true))
        var retried = 0
        show("watch-order-failed") { WatchOrder(state, AnnouncedState(), OrderActions(onRetry = { retried++ })) }
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, retried)
        state = OrderState(1, "Frieren", Franchise(1, mapOf(1 to FranchiseEntry(1, "Frieren"))))
        compose.onNodeWithText("Cette série n'a ni suite ni histoire liée.").assertIsDisplayed()
        // Sans la liste de la personne, la frise reste lisible
        state = OrderState(1, "Frieren", Franchise(1, mapOf(1 to FranchiseEntry(1, "Frieren"), 2 to FranchiseEntry(2, "Frieren Season 2")), listOf(1, 2)))
        compose.onNodeWithText("Season 2").assertIsDisplayed()
        compose.onNodeWithText("Ensuite", substring = true).assertDoesNotExist()
    }

    @Test fun settings() {
        var settings by mutableStateOf(Settings(ignored = setOf(Platform.DISNEY)))
        show("settings") {
            Column {
                Box(Modifier.weight(1f)) { SettingsScreen(settings, granted, emptyList(), listOf(profileOf(connected), profileOf(Account(), service = Tracker.MAL)), SettingsActions(onChange = { settings = it(settings) })) }
                SectionBar(Section.SETTINGS) {}
            }
        }
        listOf("Comptes", "AniList connecté · MAL non connecté", "Afficher l'épisode en cours", "4 sur 5 actives", "Tout est autorisé").forEach { compose.onNodeWithText(it, useUnmergedTree = true).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithText("Plateformes", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-platforms.png")
        compose.onAllNodesWithText("Disney+")[0].assertIsOff().performClick()
        assertTrue(settings.ignored.isEmpty())
        compose.onAllNodesWithText("Netflix")[0].performClick()
        assertEquals(setOf(Platform.NETFLIX), settings.ignored)
        compose.onAllNodesWithText("Prime Video")[1].performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Crunchyroll : 15 minutes plus tard").performScrollTo().performClick()
        compose.onNodeWithText("75 min").assertExists()
        assertEquals(Platform.PRIME to mapOf(Platform.CRUNCHYROLL to 75), settings.preferred to settings.platformDelays)
        compose.onNodeWithContentDescription("Retour à Réglages").performClick()
        compose.onNodeWithText("Comptes", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun choosingTheLanguage() {
        var language by mutableStateOf<String?>(null)
        show("settings-language-row") { SettingsScreen(Settings(), granted, emptyList(), emptyList(), SettingsActions(onLanguage = { language = it }), language = language, phoneLanguage = "fr") }
        compose.onNodeWithText("Automatique (Français)", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-language.png")
        compose.onNodeWithText("Langue du téléphone · Français", substring = true).assertIsSelected()
        compose.onNode(hasSetTextAction()).performTextInput("alle")
        compose.onNodeWithText("Français").assertDoesNotExist()
        compose.onNodeWithText("Deutsch").performClick()
        assertEquals("de", language)
        compose.onNodeWithText("Deutsch").assertIsSelected()
        compose.onNodeWithText("Français").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-language-search.png")
        compose.onNode(hasSetTextAction()).performTextInput("xyz")
        compose.onNodeWithText("Aucune langue trouvée").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour à Réglages").performClick()
        compose.onNodeWithText("Deutsch", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1300dp-xhdpi") fun removingATranslationLanguage() {
        var left = listOf("es", "fr")
        show("settings-translations-home") { SettingsScreen(Settings(), granted, emptyList(), emptyList(), SettingsActions(translations = { left }, onRemoveTranslation = { tag -> (left - tag).also { left = it } }), phoneLanguage = "fr") }
        compose.onNodeWithText("Automatique (Français)", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Retirer Espagnol").performScrollTo()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-translations.png")
        compose.onNodeWithContentDescription("Retirer Espagnol").performClick()
        compose.onNodeWithContentDescription("Retirer Espagnol").assertDoesNotExist()
        compose.onNodeWithContentDescription("Retirer Français").performClick()
        compose.onNodeWithText("LANGUES DE TRADUCTION").assertDoesNotExist()
        assertEquals(emptyList<String>(), left)
    }

    @Test fun excludedSeries() {
        val excluded = AnimeAnswer(Platform.PRIME, "The Boys", anime = false, byUser = true)
        var reactivated: AnimeAnswer? = null
        show("settings-permission") { SettingsScreen(Settings(), Permissions(playback = true, screen = false), listOf(excluded), emptyList(), SettingsActions(onShowAgain = { reactivated = it })) }
        compose.onNodeWithText("Aucun compte connecté", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Il manque une autorisation", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Synchronisation", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-sync.png")
        compose.onNodeWithText("Séries exclues", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-excluded.png")
        compose.onNodeWithContentDescription("Réactiver The Boys").performClick()
        assertEquals(excluded, reactivated)
        compose.onNodeWithContentDescription("Retour à Synchronisation").performClick()
        compose.onNodeWithText("PAR SÉRIE").performScrollTo().assertIsDisplayed()
    }

    @Test fun comparesTheLists() {
        fun entry(progress: Int, score: Double = 0.0, status: ListStatus = ListStatus.CURRENT) = ListEntry(status, progress, score = score)
        val behind = ListDiff(1, "Sousou no Frieren", null, entry(5, 8.5), entry(3, 7.0), setOf(Difference.PROGRESS, Difference.SCORE))
        val missing = ListDiff(2, "Undead Unluck", null, entry(24, status = ListStatus.COMPLETED), null, setOf(Difference.ONLY_ANILIST))
        val only = ListDiff(3, "Zom 100", null, null, entry(2), setOf(Difference.ONLY_MAL))
        val film = ListDiff(4, "Kimetsu no Yaiba", null, entry(0, status = ListStatus.PLANNING), entry(1, 9.0, ListStatus.COMPLETED), setOf(Difference.PROGRESS, Difference.STATUS, Difference.SCORE))
        var state by mutableStateOf(CompareState())
        val asked = mutableListOf<List<ListDiff>>()
        val sides = mutableListOf<ListSide>()
        var analyses = 0
        val both = listOf(profileOf(connected), profileOf(connected, service = Tracker.MAL))
        show("compare-home") { SettingsScreen(Settings(), granted, emptyList(), both, SettingsActions(compare = CompareActions({ analyses++ }, { items, source ->
            asked += items
            sides += source
        })), compare = state) }
        compose.onNodeWithText("Mes données", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Écarts AniList ↔ MAL", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Analyser").performClick()
        assertEquals(1, analyses)
        state = CompareState(Comparison(listOf(behind, missing, only, film), 120, 2))
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/compare.png")
        listOf("120 séries comparées · 4 écarts · 2 non comparables", "Ép. AL 5 · MAL 3", "Note AL 8,5 · MAL 7", "Absente de MAL", "Absente d'AniList").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onAllNodesWithText("Garder AniList").assertCountEquals(3)
        compose.onNodeWithText("À vérifier une par une : 1").assertExists()
        compose.onNodeWithText("Ferait reculer ta liste MyAnimeList").assertExists()
        compose.onNodeWithContentDescription("Kimetsu no Yaiba : garder AniList (écrit sur MyAnimeList)").performScrollTo().performClick()
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/compare-setback.png")
        compose.onNodeWithText("Annuler").performClick()
        assertTrue("un recul se confirme", asked.isEmpty())
        compose.onNodeWithContentDescription("Sousou no Frieren : garder AniList (écrit sur MyAnimeList)").performScrollTo().performClick()
        assertTrue("toujours une confirmation", asked.isEmpty())
        compose.onNodeWithText("Aligner").performClick()
        assertEquals(listOf(listOf(behind)), asked)
        compose.onNodeWithText("Tout aligner sur AniList").performScrollTo().performClick()
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/compare-confirm.png")
        compose.onNodeWithText("Annuler").performClick()
        assertEquals("rien sans confirmation", 1, asked.size)
        compose.onNodeWithContentDescription("Inverser le sens").performScrollTo().performClick()
        compose.onNodeWithText("Écrit les valeurs MyAnimeList sur AniList").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/compare-swapped.png")
        compose.onNodeWithText("Tout aligner sur MAL").assertExists()
        compose.onNodeWithContentDescription("Zom 100 : garder MyAnimeList (écrit sur AniList)").performScrollTo().performClick()
        compose.onNodeWithText("Aligner").performClick()
        assertEquals(listOf(only) to ListSide.MAL, asked.removeAt(asked.lastIndex) to sides.last())
        compose.onNodeWithContentDescription("Inverser le sens").performScrollTo().performClick()
        compose.onNodeWithText("Progression · 2").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Undead Unluck").assertDoesNotExist()
        compose.onNodeWithText("Aligner ce filtre sur AniList").performClick()
        compose.onNodeWithText("Aligner").performClick()
        assertEquals(listOf(behind), asked.last())
        state = state.copy(aligned = Aligned(6, 1, 1, stopped = false))
        compose.onNodeWithText("Alignement terminé · 6 séries alignées · 1 ignorée · 1 échec").assertExists()
        state = CompareState(state.comparison, aligning = Aligning(3, 10))
        compose.onNodeWithText("Alignement… 3 / 10").assertExists()
        compose.onNodeWithText("Aligner ce filtre sur AniList").assertIsNotEnabled()
    }

    @Test fun backupIsConfirmedFirst() {
        val backup = Backup("f", 1, 1_798_340_000_000L, "0.32.0", Settings(excluded = mapOf(3588 to "Soul Eater")), emptyMap(), emptyMap(), listOf(seen("Frieren", 5)))
        var state by mutableStateOf(BackupState())
        var exported = 0
        var restored: Boolean? = null
        val actions = SettingsActions(backup = BackupActions({ exported++ }, { state = BackupState(pending = backup) }, { restored = it }, { state = BackupState() }))
        show("backup-home") { SettingsScreen(Settings(), granted, emptyList(), emptyList(), actions, backup = state) }
        compose.onNodeWithText("Mes données", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-data.png")
        compose.onNodeWithText("Exporter").performClick()
        assertEquals(1, exported)
        compose.onNodeWithText("Importer").performClick()
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/backup-restore.png")
        compose.onNodeWithText("Séries exclues · 1").assertIsDisplayed()
        compose.onNodeWithText("Annuler").performClick()
        assertNull(restored)
        compose.onNodeWithText("Importer").performClick()
        compose.onNodeWithText("Importer aussi les réglages").performClick()
        compose.onNode(hasText("Importer") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(false, restored)
        state = BackupState(BackupError.CORRUPTED.message, failed = true)
        compose.onNodeWithText("La sauvegarde est incomplète ou corrompue.").assertIsDisplayed()
    }

    @Test fun automaticCopy() {
        var auto by mutableStateOf(AutoCopyState())
        val asked = mutableListOf<Boolean>()
        show("auto-copy") { Column { BackupPanel(BackupState(), BackupActions(onAuto = asked::add), auto) } }
        compose.onNodeWithText("Copie automatique").assertIsOff().performClick()
        assertEquals("éteinte tant qu'aucun dossier n'est choisi", listOf(true), asked)
        auto = AutoCopyState(on = true, folder = "x", last = 1_798_340_000_000L)
        compose.onNodeWithText("Dernière copie le 27 décembre 2026", substring = true).assertIsOn()
        compose.onNodeWithText("Choisir un autre dossier").assertDoesNotExist()
        auto = auto.copy(problem = CopyProblem.LOST)
        compose.onNodeWithText("Le dossier n'est plus accessible").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/auto-copy-lost.png")
        compose.onNodeWithText("Choisir un autre dossier").performClick()
        compose.onNodeWithText("Copie automatique").performClick()
        assertEquals(listOf(true, true, false), asked)
    }

    @Test fun kaiWakesUpThenLeaves() {
        var done = 0
        compose.mainClock.autoAdvance = false
        show("splash-start") { SplashScreen(SPRING) { done++ } }
        listOf(550L, 550L, 550L).forEachIndexed { index, time ->
            compose.mainClock.advanceTimeBy(time)
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/splash-${index + 1}.png")
        }
        assertEquals("encore à l'écran", 0, done)
        compose.mainClock.advanceTimeBy(1_500)
        assertEquals(1, done)
    }

    @Test fun kaiFaces() {
        show("splash-faces") { FlowRow { KaiFace.entries.forEach { Kai(it, Modifier.size(128.dp)) } } }
    }

    @Test fun kaiDressesUp() {
        show("kai-holidays") { FlowRow { Holiday.entries.forEach { Kai(it.face, Modifier.size(128.dp), painterResource(it.outfit)) } } }
    }

    @Test @Config(qualifiers = "fr-w1440dp-h1200dp-xhdpi") fun kaiHasACostumePerTheme() {
        show("kai-costumes") { FlowRow { Costume.entries.forEach { DressedKai(it, Modifier.size(68.dp)) } } }
    }

    /** Toucher Kai dit en quoi il est déguisé. */
    @Test fun kaiTellsHisCostume() {
        show("kai-costume-name") { Surface { Column { listOf(Costume.FANTASY, Costume.COOKING, Costume.PIRATES).forEach { NamedKai(it, Modifier.padding(horizontal = 120.dp, vertical = 40.dp).size(56.dp)) } } } }
        compose.onNodeWithText("Costume de Kai : Fantasy").assertDoesNotExist()
        compose.onNodeWithContentDescription("Costume de Kai : Fantasy").performClick()
        compose.onNodeWithText("Costume de Kai : Fantasy").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(4_000)
        compose.onNodeWithText("Costume de Kai : Fantasy").assertDoesNotExist()
        compose.onNodeWithContentDescription("Costume de Kai : Cuisine").assertExists()
        compose.onNodeWithContentDescription("Costume de Kai : Pirates").assertExists()
    }

    /** Kai est au bout de sa ligne : la bulle garde une marge avec le bord. */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun theCostumeStaysOffTheEdge() {
        show("kai-costume-edge") { Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 120.dp), horizontalAlignment = Alignment.End) { NamedKai(Costume.FANTASY, Modifier.size(56.dp)) } }
        compose.onNodeWithContentDescription("Costume de Kai : Fantasy").performClick()
        captureScreenRoboImage("build/outputs/roborazzi/kai-costume-edge-open.png")
        val text = compose.onNodeWithText("Costume de Kai : Fantasy").getUnclippedBoundsInRoot()
        val popup = compose.onNode(isPopup()).getUnclippedBoundsInRoot()
        // 8 dp hors de la bulle, puis ses marges intérieures : 8 de Material et 4 du texte
        assertTrue("${popup.right - text.right}", popup.right - text.right >= 20.dp)
    }

    @Test fun christmasSplash() {
        var done = 0
        compose.mainClock.autoAdvance = false
        show("splash-christmas-start") { SplashScreen(LocalDate.of(2026, 12, 25)) { done++ } }
        compose.mainClock.advanceTimeBy(1_400)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/splash-christmas.png")
        assertEquals("encore à l'écran", 0, done)
        compose.mainClock.advanceTimeBy(1_500)
        assertEquals(1, done)
    }

    /** La tenue choisie arrive avec les réglages, un instant après l'ouverture, même un jour de fête. */
    @Test fun kaiWearsTheChosenOutfitAtStartUp() {
        var done = 0
        var outfit by mutableStateOf<Int?>(null)
        compose.mainClock.autoAdvance = false
        show("splash-outfit-start") { SplashScreen(LocalDate.of(2026, 12, 24), outfit) { done++ } }
        compose.runOnIdle { outfit = outfitNamed("PIRATES") }
        // Image par image : sans recomposition entre deux, la tenue arriverait trop tard
        repeat(100) { compose.waitForIdle(); compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/splash-outfit.png")
        assertEquals("encore à l'écran", 0, done)
        compose.mainClock.advanceTimeBy(1_500)
        assertEquals(1, done)
    }

    @Test fun aTapSkipsTheSplash() {
        var done = 0
        compose.mainClock.autoAdvance = false
        show("splash-tap") { SplashScreen(SPRING) { done++ } }
        compose.onRoot().performTouchInput { click() }
        compose.mainClock.advanceTimeBy(500)
        assertTrue(done > 0)
    }

    @Test fun syncAndDisplaySettings() {
        var settings by mutableStateOf(Settings())
        val match = EntryAnswer(Platform.DISNEY, "Tokyo Revengers", 2, 14, EntryChoice(142853, "Tokyo Revengers: Seiya Kessen-hen", "TV", 13, 2023, 1), emptyList(), byUser = true)
        var forgotten: EntryAnswer? = null
        show("settings-more") { SettingsScreen(settings, granted, emptyList(), emptyList(), SettingsActions(onChange = { settings = it(settings) }, onForget = { forgotten = it }), matches = listOf(match)) }
        compose.onNodeWithText("Affichage", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-display.png")
        compose.onNodeWithText("En cours").assertIsSelected()
        compose.onNodeWithText("Agenda").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Sombre").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Clair").performClick().assertIsSelected()
        assertEquals(ThemeChoice.LIGHT, settings.theme)
        compose.onNodeWithText("Bouclier anti-spoiler").performScrollTo().assertIsOn().performClick()
        assertFalse(settings.spoilerShield)
        compose.onNodeWithText("Jamais").performScrollTo().performClick()
        assertEquals("AGENDA" to 0, settings.opening to settings.dormantDays)
        compose.onNodeWithContentDescription("Retour à Réglages").performScrollTo().performClick()
        compose.onNodeWithText("Synchronisation", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Synchro automatique").assertIsOn().performClick()
        assertEquals(false to Long.MAX_VALUE, settings.autoSync to settings.askBefore)
        compose.onNodeWithText("En pause : tes épisodes attendent ton accord dans Activité", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Synchro automatique").performClick()
        assertTrue("les épisodes de la pause restent à confirmer", settings.autoSync && settings.askBefore > 0)
        compose.onNodeWithText("Correspondances mémorisées", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-matches.png")
        compose.onNodeWithText("Tokyo Revengers · S2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Oublier Tokyo Revengers").performClick()
        assertEquals(match, forgotten)
    }

    @Test fun hiddenMembersComeBack() {
        var settings by mutableStateOf(Settings(hidden = mapOf(5 to "Membre 2")))
        show("settings-hidden") { SettingsScreen(settings, granted, emptyList(), emptyList(), SettingsActions(onChange = { settings = it(settings) })) }
        compose.onNodeWithText("Affichage", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Membres masqués", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithContentDescription("Réafficher Membre 2").performClick()
        assertEquals(emptyMap<Int, String>(), settings.hidden)
        compose.onNodeWithText("Aucun membre masqué.").assertIsDisplayed()
    }

    @Test fun privacyPageOpens() {
        val opened = mutableListOf<String>()
        show("settings-help") { SettingsScreen(Settings(), granted, emptyList(), emptyList(), SettingsActions(onOpen = opened::add)) }
        compose.onNodeWithText("Aide & à propos", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Confidentialité").performScrollTo().performClick()
        compose.onNodeWithText("synckai.app").performScrollTo().performClick()
        assertEquals(listOf("https://github.com/Sync-Kai/synckai-android/blob/HEAD/PRIVACY.md", "https://synckai.app"), opened)
    }

    /** Le point disparaît une fois la page ouverte. */
    @Test @Config(qualifiers = "fr-w411dp-h1600dp-xhdpi") fun whatsNew() {
        var settings by mutableStateOf(Settings())
        show("news-row") { CompositionLocalProvider(LocalOpenSettings provides {}, LocalFreshNews provides (settings.seenNews < NEWS.first().version)) {
            SettingsScreen(settings, granted, emptyList(), emptyList(), SettingsActions(onChange = { settings = it(settings) }))
        } }
        compose.onNodeWithContentDescription("Réglages, Nouveautés").assertExists()
        compose.onNodeWithText("Nouveautés", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Version 0.${NEWS.first().version}").assertIsDisplayed()
        compose.onNodeWithText("Installée").assertIsDisplayed()
        compose.onNodeWithText("La garde-robe de Kai, dans le profil : 260 costumes à gagner en terminant des animes").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/news.png")
        assertEquals(NEWS.first().version, settings.seenNews)
        compose.onNodeWithContentDescription("Retour à Réglages").performClick()
        compose.onNodeWithContentDescription("Réglages").assertExists()
    }

    @Test fun clearingTheHistoryAsksFirst() {
        var cleared = 0
        show("settings-clear") { SettingsScreen(Settings(), granted, emptyList(), emptyList(), SettingsActions(onClearHistory = { cleared++ })) }
        compose.onNodeWithText("Mes données", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Effacer les épisodes terminés").performClick()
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
        val question = EntryAnswer(Platform.CRUNCHYROLL, "Frieren", null, 5, null, listOf(catalog, catalog2))
        val playing = NowPlaying(Platform.CRUNCHYROLL, Verdict.Sure("Frieren", Episode(null, 5, "Fantômes"), Reason.PLAYER_SCREEN), true, 409_000, 1_426_000)
        var chosen: EntryChoice? = null
        show("playing-entry") { NowPlayingCard(playing, emptyMap(), emptyMap<String, EntryAnswer>().with(question), NowPlayingActions(onChoose = { _, choice -> chosen = choice })) }
        compose.onNodeWithText("Choisir").performClick()
        compose.onNodeWithText("Sousou no Frieren 2nd Season").performClick()
        assertEquals(catalog2, chosen)
        compose.onNodeWithText("Sousou no Frieren").assertDoesNotExist()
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

    @Test fun activitySignedOut() {
        var opened = 0
        show("activity-signed-out") { ActivityScreen(Activity(waiting = listOf(seen("Frieren", 5))), emptyMap(), AnnouncedState(), { false }, Account(), ActivityActions(onSignIn = { opened++ })) }
        compose.onNodeWithText("Frieren · E5").assertDoesNotExist()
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

    @Test fun lightTheme() {
        var page by mutableIntStateOf(0)
        show("light-series", light = true) {
            when (page) {
                0 -> SeriesScreen(SeriesState(listOf(frieren, frieren.copy(id = 2, title = "Haikyuu!!", progress = 28))), connected, SeriesSort.TITLE, now, SeriesActions())
                1 -> SettingsScreen(Settings(), granted, emptyList(), listOf(profileOf(connected)), SettingsActions())
                2 -> ForYouScreen(RecoState(loading = false, current = suggestion, genres = listOf("Action", "Drama")), ForYouActions())
                3 -> Column { KaiFace.entries.chunked(4).forEach { row -> Row { row.forEach { Kai(it, Modifier.size(88.dp)) } } } }
                5 -> AnimeScreen(AnimePageState(1, frierenPage.copy(color = "#d6bb1a")), null, false, null, now, "En cours", EntryLinks(), AnimeActions())
                else -> Column { (listOf(Costume.ANGELS, Costume.GEKIGA, Costume.GHOST, Costume.COOKING) + Costume.entries.take(20)).chunked(4).forEach { row -> Row { row.forEach { DressedKai(it, Modifier.size(88.dp)) } } } }
            }
        }
        listOf("settings", "for-you", "kai", "costumes", "yellow-page").forEachIndexed { index, name ->
            page = index + 1
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/light-$name.png")
        }
    }

    @Test fun swipingASeries() {
        val done = mutableListOf<String>()
        var state by mutableStateOf(SeriesState(listOf(frieren, frieren.copy(id = 2, title = "Haikyuu!!", progress = 28))))
        show("series-undo") {
            Box {
                SeriesScreen(state, connected, SeriesSort.TITLE, now, SeriesActions(
                    onEdit = { series, edit -> done += "${series.title} $edit" },
                    onDetails = { done += "fiche" },
                    onAddOne = { done += it.title; state = state.copy(undo = SeriesUndo(it, it.progress + 1)) },
                ))
                state.undo?.let { UndoBar(it, { done += "annulé"; state = state.copy(undo = null) }, Modifier.align(Alignment.BottomCenter)) }
            }
        }
        val slide = { title: String, dp: Int -> compose.onNodeWithText(title).performTouchInput { swipe(center, center.copy(x = center.x + dp.dp.toPx())) } }
        slide("Frieren", 40)
        assertEquals("un petit geste ne change rien", emptyList<String>(), done)
        slide("Haikyuu!!", 160)
        assertEquals("déjà au dernier épisode", emptyList<String>(), done)
        slide("Frieren", 160)
        compose.onNodeWithText("Épisode 6 de Frieren ajouté").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/series-undo.png")
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText("Épisode 6 de Frieren ajouté").assertDoesNotExist()
        assertEquals(listOf("Frieren", "annulé"), done)
        // Vers la gauche : confirmé d'abord, comme dans le menu
        slide("Frieren", -160)
        assertEquals(2, done.size)
        compose.onNodeWithText("Confirmer").performClick()
        assertEquals("Frieren ${ListEdit.Status(ListStatus.PAUSED)}", done.last())
    }

    @Test fun swipeInProgress() {
        show("series-swipe") { SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.TITLE, now, SeriesActions()) }
        for ((name, dp) in listOf("right" to 90, "left" to -90)) {
            compose.onNodeWithText("Frieren").performTouchInput {
                down(center)
                repeat(10) { moveBy(Offset(dp.dp.toPx() / 9, 0f)) }
            }
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/series-swipe-$name.png")
            compose.onNodeWithText("Frieren").performTouchInput { cancel() }
        }
    }

    @Test fun seriesPreview() {
        val done = mutableListOf<String>()
        val actions = SeriesActions(onOpen = done::add, onAddOne = { done += "épisode" }, onNotes = { done += "commentaire" })
        show("series-preview") { Box(Modifier.background(MaterialTheme.colorScheme.surface)) { SeriesPreview(frieren, now, false, actions, { done += "note" }, { done += "pause" }) { done += "fermé" } } }
        compose.onNodeWithText("Frieren").assertIsDisplayed()
        listOf("Ouvrir sur Crunchyroll", "Un épisode de plus", "Noter…", "Commentaire…", "Mettre en pause").forEach { compose.onNodeWithText(it).performScrollTo().performClick() }
        assertEquals(listOf(frieren.links.first().url, "épisode", "note", "commentaire", "pause").flatMap { listOf("fermé", it) }, done)
    }

    @Test fun holdingASeriesOpensItsPreview() {
        var opened = 0
        var previewed by mutableStateOf<Int?>(null)
        show("series-held") { SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.TITLE, now, SeriesActions(onDetails = { opened++ }, onPreview = { previewed = it }), previewed = previewed) }
        compose.onNodeWithText("Frieren", useUnmergedTree = true).performTouchInput { longClick() }
        compose.onNodeWithText("Un épisode de plus").assertExists()
        assertEquals("la fiche ne s'ouvre pas", 0, opened)
        // Un geste referme la feuille
        compose.onNodeWithText("Un épisode de plus").performSemanticsAction(SemanticsActions.OnClick)
        assertNull(previewed)
        compose.onNodeWithText("Un épisode de plus").assertDoesNotExist()
    }

    @Test fun ratingASeries() {
        show("series-rated") { SeriesScreen(SeriesState(listOf(frieren), ScoreFormat.POINT_100), connected, SeriesSort.TITLE, now, SeriesActions()) }
        compose.onNodeWithContentDescription("Actions : Frieren").performClick()
        compose.onNodeWithText("Noter…").performClick()
        compose.onNodeWithText("8,5 / 10").assertIsDisplayed()
        compose.onNodeWithText("Enregistrer la note").assertIsNotEnabled()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test fun theSeriesMenu() {
        val done = mutableListOf<String>()
        show("series-menu") {
            SeriesScreen(SeriesState(listOf(frieren.copy(malId = 52991))), connected, SeriesSort.TITLE, now, SeriesActions(onOpen = done::add, onNotes = { done += "commentaire" }, onRemove = { done += "retirée" }), links = EntryLinks(mal = true, malFirst = true))
        }
        val menu = { compose.onNodeWithContentDescription("Actions : Frieren").performClick() }
        menu()
        val height = { compose.onNode(isPopup()).fetchSemanticsNode().size.height }
        val before = height()
        compose.onNodeWithText("Ouvrir la fiche").performScrollTo().performClick()
        assertEquals("un menu agrandi serait replacé, et « Retirer » arriverait sous le doigt", before, height())
        captureScreenRoboImage("build/outputs/roborazzi/series-menu-open.png")
        compose.onNodeWithText("MyAnimeList").performScrollTo().performClick()
        menu()
        compose.onNodeWithText("Chercher sur…").performScrollTo().performClick()
        compose.onNodeWithText("ADN").performScrollTo().performClick()
        assertEquals(listOf("https://myanimelist.net/anime/52991", "https://animationdigitalnetwork.com/video?search=Frieren"), done)
        menu()
        compose.onNodeWithText("Retirer de la liste").performScrollTo().performClick()
        assertEquals("confirmé d'abord", 2, done.size)
        compose.onNodeWithText("Retirer").performClick()
        assertEquals("retirée", done.last())
        menu()
        compose.onNodeWithText("Commentaire…").performScrollTo().performClick()
        // La fenêtre du commentaire se vérifie sur un appareil : un champ de texte dans une fenêtre n'est jamais au repos sous Robolectric
        assertEquals("commentaire", done.last())
    }

    private fun unfold(title: String) = compose.onNode(hasText(title) and hasClickAction()).performScrollTo().performClick()

    @Test fun statsOfTheChosenAccount() {
        val aniList = profileOf(connected, ProfileState(Profile("Exemple", null, "https://anilist.co/user/Exemple", ProfileStats(animes = 284, episodes = 6641, days = 114.0))))
        val mal = profileOf(connected, ProfileState(Profile("Exemple", null, "https://myanimelist.net/profile/Exemple", ProfileStats(animes = 285, mean = 76.0, rewatched = 14))), service = Tracker.MAL)
        show("profile-mal") { ProfileScreen(listOf(aniList, mal), emptyList(), listOf(600), LocalDate.of(2026, 12, 27), ZoneId.of("Europe/Paris"), default = Tracker.MAL) }
        compose.onNodeWithText("285", useUnmergedTree = true).assertIsDisplayed()
        unfold("Notes")
        compose.onNodeWithText("14 revisionnages").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Goûts").assertDoesNotExist() // une rubrique vide n'est pas affichée
        compose.onNodeWithText("MyAnimeList", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Voir mon profil").assertExists() // un seul bandeau
        compose.onNode(hasText("AniList") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("284", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("14 revisionnages").assertDoesNotExist()
        compose.onNodeWithText("MyAnimeList", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun myAnimeListAlone() {
        show("series-mal") { SeriesScreen(SeriesState(listOf(frieren.copy(id = -52991, malId = 52991)), ScoreFormat.POINT_10), connected, SeriesSort.TITLE, now, SeriesActions(), links = EntryLinks(mal = true, aniList = false)) }
        compose.onNodeWithText("Pour toi").assertDoesNotExist()
        compose.onNodeWithContentDescription("Actions : Frieren").performClick()
        listOf("Ordre de visionnage", "Dans le même esprit").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithText("Ouvrir la fiche").performScrollTo().performClick()
        compose.onNodeWithText("AniList").assertDoesNotExist()
        compose.onNodeWithText("MyAnimeList").assertExists()
    }

    @Test fun mySeriesSignedOut() {
        show("series-signed-out") { SeriesScreen(SeriesState(listOf(frieren)), Account(), SeriesSort.TITLE, now, SeriesActions()) }
        compose.onNodeWithText("Connecter AniList").assertIsDisplayed()
        compose.onNodeWithText("Frieren").assertDoesNotExist()
    }

    private val zone = ZoneId.of("Europe/Paris")
    private val week = weekOf(LocalDate.of(2026, 12, 27), DayOfWeek.MONDAY)
    private val sunday = week.last()
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Composable
    private fun Agenda(days: List<ScheduleDay>?, week: List<LocalDate> = this.week, failed: Boolean = false, announced: AnnouncedState = AnnouncedState(), account: Account = connected, actions: ScheduleActions = ScheduleActions(), manga: Boolean = false) = Column {
        Box(Modifier.weight(1f)) { ScheduleScreen(week, days, sunday, failed, announced, Platform.entries.toSet(), account, actions, manga = manga) }
        SectionBar(Section.AGENDA) {}
    }

    /** Cinq cases, le reste de la semaine dessous, et retour à la liste. */
    @Test @Config(qualifiers = "fr-w411dp-h1400dp-xhdpi") fun scheduleAsAMangaPage() {
        val opened = mutableListOf<String>()
        val series = List(7) { Series(it + 1, listOf("Frieren", "Dungeon Meshi", "Tensei Shitara Slime Datta Ken 4th Season", "Isekai Nonbiri Nouka", "Dandadan", "Déjà vue", "Oshi no Ko")[it], progress = if (it == 5) 9 else 1, links = frieren.links) }
        var count by mutableStateOf(7)
        var manga by mutableStateOf(false)
        show("schedule-manga") { Agenda(series.take(count).mapIndexed { index, it -> Release(it.id, it.id, 5, at(21 + index, 9)) }.byDay(week, series, Delays(), zone), actions = ScheduleActions(onOpen = opened::add, onManga = { manga = it }), manga = manga) }
        compose.onNodeWithContentDescription("Afficher en planche de manga").performClick()
        compose.onNodeWithText("Lundi 21").assertDoesNotExist()
        listOf("Lun. 10:00 · Ép. 5", "Ven. 10:00 · Ép. 5").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        // La vue et la septième sont sous la planche, à leur jour
        listOf("Samedi 26", "Dimanche 27", "Déjà vue", "Oshi no Ko").forEach { compose.onNodeWithText(it, useUnmergedTree = true).performScrollTo().assertIsDisplayed() }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/schedule-manga-page.png")
        compose.onNodeWithText("Dungeon Meshi", useUnmergedTree = true).performScrollTo().performClick()
        assertEquals(listOf(aniListPage(2)), opened)
        for (episodes in 1..4) {
            count = episodes
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/schedule-manga-$episodes.png")
        }
        compose.onNodeWithContentDescription("Afficher en liste").performClick()
        compose.onNodeWithText("Lundi 21").assertIsDisplayed()
    }

    /** L'écran de l'extension, montré par le propriétaire : tous les jours, « Aucun épisode » sur la ligne d'un jour vide. */
    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun scheduleOfTheWeek() {
        val slime = Series(2, "Tensei Shitara Slime Datta Ken 4th Season", progress = 8, links = frieren.links.drop(1))
        val bare = Series(3, "Isekai Nonbiri Nouka", progress = 3)
        val releases = listOf(Release(1, 1, 5, at(21, 9)), Release(2, 1, 6, at(21, 9)), Release(3, 2, 9, at(26, 23, 30)), Release(4, 3, 4, at(27, 17)))
        val opened = mutableListOf<String>()
        val delays = mutableListOf<Pair<Int, Int?>>()
        show("schedule") { Agenda(releases.byDay(week, listOf(frieren, slime, bare), Delays(mapOf(2 to 75)), zone), actions = ScheduleActions(onOpen = opened::add, onDelay = { id, delay -> delays += id to delay })) }
        listOf("Lundi 21", "Mardi 22", "Samedi 26", "Dimanche 27", "Aujourd'hui").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        compose.onAllNodesWithText("Aucun épisode", useUnmergedTree = true).assertCountEquals(4)
        compose.onNodeWithText("Vu · 10:00 Crunchyroll ·\u00a0Japon\u00a009:00").assertIsDisplayed()
        compose.onNodeWithText("10:00 Crunchyroll ·\u00a0Japon\u00a009:00").assertIsDisplayed()
        compose.onNodeWithText("dim. 00:45 Netflix ·\u00a0Japon\u00a023:30").assertIsDisplayed()
        // Aucune plateforme connue : l'heure japonaise seule
        compose.onNodeWithText("Japon\u00a017:00").assertIsDisplayed()
        assertFalse("le numéro est coupé", isCut(" · Ép. 9"))
        compose.onNodeWithContentDescription("Ouvrir Tensei Shitara Slime Datta Ken 4th Season sur Netflix").performClick()
        compose.onNodeWithContentDescription("Actions : Tensei Shitara Slime Datta Ken 4th Season").performClick()
        compose.onNodeWithText("dim. 00:45 Netflix · réglé pour cette série", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Chercher sur Crunchyroll").performClick()
        assertEquals(listOf(slime.links.single().url, "https://www.crunchyroll.com/search?q=Tensei%20Shitara%20Slime%20Datta%20Ken"), opened)
        // « Ajuster l'heure »
        compose.onNodeWithContentDescription("Actions : Tensei Shitara Slime Datta Ken 4th Season").performClick()
        compose.onNodeWithText("Ajuster l'heure", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Délai pour Tensei Shitara Slime Datta Ken 4th Season").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/schedule-delay.png")
        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement("99999")
        compose.onNodeWithText("Enregistrer").assertIsNotEnabled()
        field.performTextReplacement("90")
        compose.onNodeWithText("Enregistrer").performClick()
        assertEquals(listOf<Pair<Int, Int?>>(2 to 90), delays)
    }

    @Test fun choosingAWeek() {
        val chosen = mutableListOf<LocalDate>()
        val next = weekOf(LocalDate.of(2026, 12, 30), DayOfWeek.MONDAY)
        show("schedule-other-week") { Agenda(next.map { ScheduleDay(it, emptyList()) }, next, actions = ScheduleActions(onWeek = chosen::add)) }
        compose.onNodeWithText("Aucun épisode cette semaine pour tes séries en cours.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Semaine précédente").performClick()
        compose.onNodeWithContentDescription("Semaine suivante").performClick()
        compose.onNodeWithText("Aujourd'hui").performClick()
        compose.onNodeWithText("28 déc. – 3 janv.").performClick()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/outputs/roborazzi/schedule-calendar.png")
        compose.onNodeWithText("décembre 2026").assertIsDisplayed()
        compose.onNodeWithText("Cette semaine").performClick()
        assertEquals(listOf(LocalDate.of(2026, 12, 21), LocalDate.of(2027, 1, 4), sunday, sunday), chosen)
    }

    /** Texte du téléphone au plus grand : rien n'est coupé, et la ligne garde sa hauteur avec la taille ordinaire. */
    @Test fun smallButtonsGrowWithTheText() {
        val next = weekOf(LocalDate.of(2026, 12, 30), DayOfWeek.MONDAY)
        var scale by mutableFloatStateOf(1f)
        show("week-large-text") { Column {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                WeekPicker(next, sunday) {}
                AddButton(Announced(Upcoming(2, "Frieren 3", format = "TV")), AnnouncedState()) {}
            }
        } }
        fun heights(text: String): Pair<Dp, Dp> {
            fun height(whole: Boolean) = compose.onNodeWithText(text, useUnmergedTree = !whole).getUnclippedBoundsInRoot().let { it.bottom - it.top }
            return height(whole = true) to height(whole = false)
        }
        listOf("Aujourd'hui", "+ À regarder").forEach { assertEquals(it, 32f, heights(it).first.value, 0.5f) }
        scale = 2f
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/week-large-text.png")
        listOf("Aujourd'hui", "+ À regarder").forEach {
            val (button, text) = heights(it)
            assertTrue("$it : $text dans $button", button > 32.dp && text <= button)
        }
        // Les jours du calendrier tiennent sur une ligne, dans une ligne qui grandit
        compose.onNodeWithText("28 déc. – 3 janv.").performClick()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage("build/outputs/roborazzi/calendar-large-text.png")
    }

    @Test fun namesOfTheTags() {
        val tags = listOf("Time Loop", "Primarily Adult Cast", "Coming of Age", "Drugs", "Vampire", "Time Skip")
        var shown = emptyList<String>()
        compose.setContent { shown = tags.map { tagText(it) } }
        compose.runOnIdle { assertEquals(listOf("Boucle temporelle", "Personnages surtout adultes", "Passage à l'âge adulte", "Drogues", "Vampire", "Time Skip"), shown) }
    }

    @Test fun announcedSeries() {
        val items = listOf(
            Announced(Upcoming(1, "Re:Zero 4", format = "TV", season = AnimeSeason.WINTER, seasonYear = 2027), ListStatus.PLANNING),
            Announced(Upcoming(2, "Sousou no Frieren 3rd Season", format = "TV", year = 2027)),
            Announced(Upcoming(3, "Film sans date", format = "MOVIE")),
        )
        val asked = mutableListOf<String>()
        show("schedule-week-loading") { Agenda(null, announced = AnnouncedState(items), actions = ScheduleActions(onAdd = { asked += "ajouter ${it.anime.id}" }, onHide = { asked += "masquer ${it.anime.id}" })) }
        compose.onNodeWithText("Chargement de la semaine…").assertIsDisplayed()
        compose.onNodeWithText("Annoncées").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/schedule-announced.png")
        listOf("Hiver 2027", "2027", "Date à venir", "Hiver 2027 · TV", "Date à venir · Film", "Dans ta liste · À regarder").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("Ajouter Sousou no Frieren 3rd Season à À regarder").performClick()
        compose.onNodeWithContentDescription("Masquer Film sans date").performClick()
        assertEquals(listOf("ajouter 2", "masquer 3"), asked)
    }

    @Test fun scheduleWithoutAnAnswer() {
        var retried = 0
        show("schedule-failed") { Agenda(null, failed = true, actions = ScheduleActions(onRetry = { retried++ })) }
        compose.onNodeWithText("Chargement de la semaine…").assertDoesNotExist()
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, retried)
    }

    @Test fun scheduleSignedOut() {
        show("schedule-signed-out") { Agenda(emptyList(), account = Account()) }
        compose.onNodeWithText("Connecter AniList").assertIsDisplayed()
        compose.onNodeWithText("Annoncées").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "fr-w411dp-h2800dp-xhdpi") fun profileWithAllOfAniList() {
        val voice = PersonLink(PersonKind.STAFF, 5, "Atsumi Tanezaki")
        val stats = ProfileStats(
            258, 940, 54.0, ScoreFormat.POINT_10, 76.2, deviation = 12.4,
            tags = listOf(Tally("Magic", 60, 78.0)), countries = listOf(Tally("JP", 250), Tally("CN", 8)), lengths = listOf(Tally("2-6", 12), Tally("101+", 4)),
            started = mapOf(2024 to 40, 2025 to 0, 2026 to 12), voices = listOf(Tally(voice.name, 14, link = voice)), staff = listOf(Tally("Sans fiche", 3)),
        )
        val favourites = Person(PersonKind.MEMBER, 9, "Exemple", "https://anilist.co/user/Exemple", works = listOf(PersonRole(154587, "Sousou no Frieren", null, 2023)), people = listOf(PersonLink(PersonKind.STAFF, 8, "Keiichirou Saitou")), studios = listOf(PersonLink(PersonKind.STUDIO, 11, "MADHOUSE")))
        val opened = mutableListOf<Any>()
        show("profile-anilist") {
            ProfileScreen(listOf(ServiceProfile(Tracker.ANILIST, connected, ProfileState(Profile("Exemple", null, "https://anilist.co/user/Exemple", stats, favourites)), ProfileActions())), emptyList(), emptyList(), sunday, zone, onAnime = opened::add, onPerson = { kind, id -> opened += kind to id })
        }
        fun reads(vararg texts: String) = texts.forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        fun opens(text: String) = compose.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
        unfold("Notes")
        reads("Note moyenne · Écart type : 1,2")
        unfold("Goûts")
        compose.onNodeWithText("Note moyenne · Écart type : 1,2").assertDoesNotExist() // une rubrique à la fois
        reads("Magie")
        unfold("Pays")
        reads("Japon", "Chine")
        unfold("Épisodes")
        reads("Par nombre d'épisodes", "2–6", "101+")
        unfold("Studios, voix, équipe")
        opens("Atsumi Tanezaki")
        unfold("Équipe")
        reads("Sans fiche")
        unfold("Favoris")
        opens("Sousou no Frieren")
        unfold("Équipe")
        opens("Keiichirou Saitou")
        unfold("Studios")
        opens("MADHOUSE")
        assertEquals(listOf<Any>(PersonKind.STAFF to 5, 154587, PersonKind.STAFF to 8, PersonKind.STUDIO to 11), opened)
    }

    /** Écran plus haut que le téléphone : l'image montre tous les blocs. */
    @Test @Config(qualifiers = "fr-w411dp-h1900dp-xhdpi") fun profile() {
        val stats = ProfileStats(
            258, 940, 54.0, ScoreFormat.POINT_10, 76.2,
            statuses = mapOf(ListStatus.CURRENT to 12, ListStatus.COMPLETED to 215, ListStatus.PAUSED to 23, ListStatus.DROPPED to 8, ListStatus.PLANNING to 67),
            scores = (1..10).associateWith { if (it < 5) 0 else it * 3 },
            genres = listOf(Tally("Fantasy", 120, 77.0), Tally("Slice of Life", 64, 81.2), Tally("Drama", 40)),
            formats = listOf(Tally("TV", 190), Tally("MOVIE", 30)),
            decades = mapOf(1990 to 1, 2010 to 90, 2020 to 167),
        )
        val history = listOf(24, 24, 20, 3).map { day -> seen("Frieren", day, sync = ListSync(1, SyncResult.SAVED)).copy(at = at(day, 20), minutes = 24.0) }
        val opened = mutableListOf<String>()
        val actions = ProfileActions(onOpen = opened::add)
        show("profile") {
            Column {
                Box(Modifier.weight(1f)) { ProfileScreen(listOf(ServiceProfile(Tracker.ANILIST, connected, ProfileState(Profile("Exemple", null, "https://anilist.co/user/Exemple", stats)), actions)), history, listOf(600, 180), sunday, zone) }
                SectionBar(Section.PROFILE) {}
            }
        }
        listOf("AniList", "Exemple", "258", "4 épisodes · 30 j", "Terminé 215", "7,6 / 10", "Fantasy").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        compose.onNodeWithText("Studios, voix, équipe").assertDoesNotExist()
        unfold("Notes")
        compose.onNodeWithContentDescription("8, 24 animes").assertIsDisplayed()
        unfold("Goûts")
        listOf("Tranche de vie", "8,1").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        unfold("Formats")
        compose.onNodeWithText("Film", useUnmergedTree = true).assertIsDisplayed()
        unfold("Décennies")
        compose.onNodeWithContentDescription("1990, 1 anime").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/profile-tastes.png")
        unfold("Activité de SyncKai")
        listOf("4 épisodes", "depuis le 3 déc.", "≈ 13 h à rattraper · 2 séries").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("24 décembre, 2 épisodes").assertIsDisplayed()
        compose.onNodeWithText("7 j").performClick()
        compose.onNodeWithText("2 épisodes").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/profile-activity.png")
        compose.onNodeWithContentDescription("Voir mon profil").performClick()
        assertEquals(listOf("https://anilist.co/user/Exemple"), opened)
        compose.onNodeWithText("Déconnecter").assertDoesNotExist()
    }

    private fun crowd(total: Int, faces: Int) = Crowd(total, List(faces) { PersonLink(PersonKind.MEMBER, it, "Membre $it") })

    @Test fun theFacesOpenTheirList() {
        val opened = mutableListOf<Members>()
        show("profile-circle") { FullProfile(Circle(crowd(6200, 3), crowd(0, 0)), opened) }
        compose.onNodeWithText(numberText(5000) + "+", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("te suivent").performClick()
        compose.onNodeWithText("que tu suis").performClick()
        assertEquals(listOf(Members.FOLLOWERS, Members.FOLLOWED), opened)
        // MyAnimeList ne donne pas les abonnés
        compose.onNodeWithText("MAL").performClick()
        compose.onNodeWithText("te suivent").assertDoesNotExist()
    }

    @Test fun theFacesNotReadYet() {
        val opened = mutableListOf<Members>()
        show("profile-circle-unread") { FullProfile(null, opened) }
        compose.onNodeWithText("Abonnés").performClick()
        assertEquals(listOf(Members.FOLLOWERS), opened)
    }

    /** Le profil entier, avec ce qu'AniList donne : `account` change d'un essai à l'autre. */
    @Composable
    private fun FullProfile(circle: Circle? = Circle(crowd(24, 3), crowd(31, 5)), opened: MutableList<Members> = mutableListOf()) {
        fun face(id: Int, name: String) = PersonLink(PersonKind.CHARACTER, id, name)
        val stats = ProfileStats(
            258, 13940, 154.0, ScoreFormat.POINT_10, 76.2, deviation = 12.4,
            statuses = mapOf(ListStatus.CURRENT to 12, ListStatus.COMPLETED to 215, ListStatus.PAUSED to 23, ListStatus.DROPPED to 8, ListStatus.PLANNING to 67),
            scores = (1..10).associateWith { if (it < 5) 0 else it * 3 }, rewatched = 14,
            genres = listOf(Tally("Fantasy", 120, 77.0), Tally("Slice of Life", 64, 81.2), Tally("Drama", 40)), tags = listOf(Tally("Magic", 60, 78.0)), formats = listOf(Tally("TV", 190), Tally("MOVIE", 30)),
            studios = listOf(Tally("MADHOUSE", 21), Tally("Kyoto Animation", 14)), voices = listOf(Tally("Atsumi Tanezaki", 14)),
        )
        val favourites = Person(
            PersonKind.MEMBER, 9, "Exemple", "https://anilist.co/user/Exemple",
            works = List(10) { PersonRole(it + 1, if (it == 0) "Sousou no Frieren" else "Anime $it, un titre bien plus long que son image", null, 2023) },
            characters = listOf(face(1, "Frieren"), face(2, "Fern")),
        )
        val profile = Profile("Exemple", null, "https://anilist.co/user/Exemple", stats, favourites)
        ProfileScreen(
            listOf(profileOf(connected, ProfileState(profile)), profileOf(connected, ProfileState(profile), service = Tracker.MAL)), emptyList(), listOf(600, 180), sunday, zone,
            year = YearActions({ null }) {}, wardrobe = WardrobeActions({ dressing }, "PIRATES", null, {}, {}), guess = GuessActions({ emptyList() }, GuessGame(), {}, {}), circle = CircleActions(circle) { opened += it },
        )
    }

    /** Tout tient sur un écran : la dernière entrée est visible sans défiler, même en 891 dp de haut. */
    @Test fun theWholeProfileOnOneScreen() {
        show("profile-full") { Column { Box(Modifier.weight(1f)) { FullProfile() }; SectionBar(Section.PROFILE) {} } }
        listOf("Favoris", "te suivent", "que tu suis", "Ton ciel", "Ton année en animes").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("Ta garde-robe").assertIsDisplayed()
        unfold("Favoris")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/profile-full-favourites.png")
        compose.onNodeWithText("Voir tout").performScrollTo().performClick()
        compose.onNodeWithText("Anime 9, un titre bien plus long que son image", useUnmergedTree = true).assertExists()
        unfold("Listes")
        compose.onNodeWithText("Voir tout").assertDoesNotExist()
        compose.onNodeWithText("En pause", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test fun theWholeProfileInTheLightTheme() {
        show("profile-full-light", light = true) { Column { Box(Modifier.weight(1f)) { FullProfile() }; SectionBar(Section.PROFILE) {} } }
        unfold("Goûts")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/profile-full-light-tastes.png")
    }

    @Test @Config(qualifiers = "de-w360dp-h800dp-xhdpi") fun theWholeProfileInLargeText() {
        show("profile-full-large") {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) { FullProfile() }
        }
        compose.onNodeWithContentDescription("Deine Garderobe").assertIsDisplayed()
    }

    /** Sur une tablette, tout est ouvert : trois colonnes couchée, deux debout. */
    @Test @Config(qualifiers = "fr-w1200dp-h800dp-land-xhdpi") fun theWholeProfileOnATablet() {
        show("profile-full-tablet") { FullProfile() }
        listOf("Tranche de vie", "En pause", "Sousou no Frieren", "MADHOUSE").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("Goûts").assertHasNoClickAction()
    }

    @Test @Config(qualifiers = "fr-w800dp-h1200dp-port-xhdpi") fun theWholeProfileOnAStandingTablet() = show("profile-full-tablet-standing") { FullProfile() }

    private fun finished(id: Int, title: String, score: Double, episodes: Int, vararg genres: String) =
        YearEntry(id, title, null, ListStatus.COMPLETED, score, episodes, 24, genres.toList(), PartialDate(2026, 5, 2))

    @Test fun yearInAnime() {
        val animes = listOf(finished(1, "Sousou no Frieren", 9.5, 140, "Adventure", "Drama", "Fantasy"), finished(2, "KILL BLUE", 7.0, 12, "Action", "Comedy"), finished(3, "Dungeon Meshi", 8.0, 24, "Adventure", "Comedy", "Fantasy"))
        val history = List(5) { seen("Frieren", it + 1, sync = ListSync(1, SyncResult.SAVED)).copy(at = at(24, 20)) }
        var closed = 0
        show("year-1") { YearPages(2026, animes.review(2026, history, zone), false, {}, {}) { closed++ } }
        listOf("3", "séries terminées", "Ça fait 176 épisodes, soit 2 j 22 h devant un anime.").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        compose.onNodeWithText("Ta plus grosse journée avec SyncKai : 5 épisodes, le jeudi 24 décembre.").assertIsDisplayed()
        compose.onNodeWithText("Précédent").assertDoesNotExist()
        listOf("Ton genre de l'année : Aventure.", "Ta note : 9,5 sur 10", "Mon année en animes").forEachIndexed { index, text ->
            compose.onNodeWithText("Suivant").performClick()
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/year-${index + 2}.png")
            compose.onNodeWithText(text).assertIsDisplayed()
        }
        listOf("Partager l'image", "8,2", "devant un anime").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        compose.onNodeWithText("Précédent").performClick()
        compose.onNodeWithText("Sousou no Frieren").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fermer").performClick()
        assertEquals(1, closed)
    }

    /** Tourner l'écran relit la liste, mais garde la page. */
    @Test fun yearKeepsItsPage() {
        val review = listOf(finished(1, "Sousou no Frieren", 9.5, 140, "Adventure")).review(2026, emptyList(), zone)
        val tester = StateRestorationTester(compose)
        tester.setContent {
            var read by remember { mutableStateOf<YearReview?>(null) }
            LaunchedEffect(Unit) { delay(300); read = review }
            SyncKaiTheme { YearPages(2026, read, false, {}, {}) {} }
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Suivant").performClick()
        compose.onNodeWithText("Ton genre de l'année : Aventure.").assertIsDisplayed()
        tester.emulateSavedInstanceStateRestore()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Ton genre de l'année : Aventure.").assertIsDisplayed()
    }

    @Test fun theVoiceAndTheStudioOfTheYear() {
        val animes = listOf(finished(1, "Sousou no Frieren", 9.5, 140, "Adventure"), finished(2, "KILL BLUE", 7.0, 12, "Action"), finished(3, "Dungeon Meshi", 8.0, 24, "Comedy"), finished(4, "Orbite", 9.0, 12))
        fun role(voice: Int, name: String, character: String) = VoicedRole(voice, name, null, character, null)
        val casts = listOf(
            AnimeCast(1, listOf(role(1, "Sorane Kitamori", "Yori"), role(2, "Ren Okabashira", "Teo"), role(3, "Mio Asahina", "A")), "Hirondelle"), AnimeCast(2, listOf(role(1, "Sorane Kitamori", "DJ Nana"), role(3, "Mio Asahina", "A")), "Autre"),
            AnimeCast(3, listOf(role(1, "Sorane Kitamori", "Une princesse au nom vraiment long"), role(2, "Ren Okabashira", "Max"), role(3, "Mio Asahina", "A")), "Hirondelle"), AnimeCast(4, listOf(role(1, "Sorane Kitamori", "Oumi"), role(3, "Mio Asahina", "A")), null),
        )
        show("year-voice") { YearPages(2026, animes.review(2026, emptyList(), zone), false, {}, {}, casts) {} }
        repeat(2) { compose.onNodeWithText("Suivant").performClick(); compose.waitForIdle() }
        listOf("Ta voix de l'année : Sorane Kitamori." to "voice-1", "Tous ces personnages, une seule voix." to "voice-2", "Ton studio de l'année : Hirondelle." to "voice-3", "Mon année en animes" to "voice-4").forEach { (text, image) ->
            compose.onNodeWithText("Suivant").performClick()
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/year-$image.png")
            compose.onNodeWithText(text).assertIsDisplayed()
            if (image == "voice-1") listOf("4 / 4", "À égalité avec : Mio Asahina", "Juste derrière : Ren Okabashira, 2 séries").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
            if (image == "voice-3") listOf("2 / 4", "8,8", "8").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        }
        listOf("Sorane Kitamori", "Hirondelle").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
    }

    @Test fun yearWithoutSeries() {
        show("year-empty") { YearPages(2026, emptyList<YearEntry>().review(2026, emptyList(), zone), false, {}, {}) {} }
        compose.onNodeWithText("Aucune série terminée en 2026, d'après ta liste AniList.").assertIsDisplayed()
        compose.onNodeWithText("Suivant").assertDoesNotExist()
    }

    @Test fun yearNotRead() {
        var failed by mutableStateOf(false)
        var retried = 0
        show("year-loading") { YearPages(2026, null, failed, { retried++ }, {}) {} }
        compose.onNodeWithContentDescription("Chargement", substring = true).assertExists()
        failed = true
        compose.onNodeWithText("Réessayer").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/year-failed.png")
        assertEquals(1, retried)
    }

    private val dressing = listOf(
        finished(1, "Haikyuu!!", 9.0, 25, "Comedy", "Sports").copy(tags = listOf(AnimeTag("Volleyball", 95), AnimeTag("School", 90))),
        finished(2, "ONE PIECE FILM: RED", 2.0, 1, "Action", "Adventure", "Fantasy").copy(finished = PartialDate(2025, 10, 12), tags = listOf(AnimeTag("Pirates", 98))),
        finished(3, "Kimetsu no Yaiba", 8.0, 120, "Horror").copy(finished = PartialDate(2024)),
    )

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun guessTheAnime() {
        val finished = listOf("Haikyuu!!", "ONE PIECE FILM: RED", "Kimetsu no Yaiba", "Sousou no Frieren, un titre bien trop long").mapIndexed { index, title -> finished(index + 1, title, 8.5, 12, "Comedy") }
        var game by mutableStateOf(GuessGame())
        val opened = mutableListOf<Int>()
        val today = LocalDate.of(2026, 12, 30)
        show("guess-card") { Box(Modifier.padding(16.dp)) { GuessCard(today, GuessActions({ finished.map { it.copy(cover = "https://x/${it.id}.jpg") } }, game, { game = it(game) }, opened::add)) } }
        compose.onNodeWithText("Jouer").performClick()
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/guess.png")
        val guess = game.guess!!
        compose.onNodeWithText("Tu l'as terminé. Lequel est-ce ?").assertExists()
        compose.onNodeWithText(guess.choices.first { it.id != guess.anime }.title).performScrollTo().performClick()
        compose.onNodeWithText("Pas celui-là.", substring = true).assertExists()
        repeat(2) { compose.onNodeWithText("Moins de flou").performScrollTo().performClick() }
        compose.onNodeWithText("Plus d'indice").assertIsNotEnabled()
        compose.onNodeWithText(guess.choices.first { it.id == guess.anime }.title).performScrollTo().performClick()
        compose.onNodeWithText("Bien vu ! Tu lui avais mis 8,5 sur 10.").assertExists()
        compose.onNode(isDialog()).captureRoboImage("build/outputs/roborazzi/guess-won.png")
        compose.onNodeWithText("Ouvrir la fiche").performScrollTo().performClick()
        assertEquals(listOf(guess.anime), opened)
        compose.onNodeWithText("Trouvé ! Un autre demain").assertIsDisplayed()
        compose.onNodeWithText("Revoir").assertIsDisplayed()
    }

    /** Relevé sur l'appareil : 1,8 pour 1 en thème clair pour les réponses désactivées. */
    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun theOtherAnswersStayReadable() {
        val titles = listOf("Haikyuu!!", "ONE PIECE FILM: RED", "Kimetsu no Yaiba", "Sousou no Frieren")
        val won = Guess(1, 1, titles.mapIndexed { index, title -> GuessChoice(index + 1, title) }, tried = setOf(2, 1))
        var light by mutableStateOf(true)
        show("guess-won-light", light = true) { SyncKaiTheme(light) { GuessPage(won, finished(1, titles[0], 8.5, 12, "Sports"), 1, {}, {}, {}) {} } }
        fun readable(ground: Color) = titles.forEach { title ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(title, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val contrast = ColorUtils.calculateContrast(layouts.single().layoutInput.style.color.compositeOver(ground).toArgb(), ground.toArgb())
            assertTrue("$title : $contrast", contrast >= 4.5)
        }
        readable(dayColors.background)
        light = false
        compose.waitForIdle()
        readable(colors.background)
    }

    @Test @Config(qualifiers = "fr-w411dp-h900dp-xhdpi") fun yourSky() {
        val genres = listOf("Comedy", "Action", "Drama", "Fantasy", "Slice of Life", "Romance")
        val list = (1..48).map { finished(it, "Anime $it", 3.0 + it % 8, 12, genres[it % 6]) }
        val opened = mutableListOf<Int>()
        var shared = 0
        var sky by mutableStateOf(list.sky())
        show("sky") { SkyPage(sky, { shared++ }, opened::add) {} }
        compose.onNodeWithText("Tranche de vie").assertExists()
        compose.onNodeWithContentDescription("Anime 7").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/sky.png")
        compose.onNodeWithText("Anime 7").performClick()
        assertEquals(listOf(7), opened)
        sky = emptyList()
        compose.onNodeWithText("Ton ciel s'allumera", substring = true).assertIsDisplayed()
        assertEquals(0, shared)
    }

    @Test fun wardrobe() {
        val worn = mutableListOf<String?>()
        show("wardrobe") { Wardrobe(dressing, false, "PIRATES", setOf("SPORTS", "COMEDY", "PIRATES", "HORROR"), {}, { worn += it }) {} }
        compose.onNodeWithText("9 sur 260").assertIsDisplayed()
        compose.onNodeWithContentDescription("Volley-ball").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Nouveau")).performClick()
        compose.onNodeWithText("Nouveau · Gagné le 2 mai 2026", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("En terminant Haikyuu!!", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Porter au démarrage").performClick()
        compose.onNodeWithContentDescription("Pirates").performClick()
        compose.onNodeWithText("Gagné le 12 oct. 2025", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Ne plus le porter").performClick()
        assertEquals(listOf("VOLLEYBALL", null), worn)
        // Une date sans jour n'est pas complétée
        compose.onNodeWithContentDescription("Horreur").performClick()
        compose.onNodeWithText("Gagné", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Musique").performClick()
        compose.onNodeWithText("À trouver", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Porter au démarrage").assertIsNotEnabled()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/wardrobe-locked.png")
    }

    @Test fun achievements() {
        show("wardrobe-first") { Wardrobe(dressing, false, null, null, {}, {}) {} }
        // Première visite : rien n'est marqué nouveau
        compose.onNodeWithContentDescription("Volley-ball").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Gagné le 2 mai 2026"))
        compose.onNodeWithText("Succès").performClick()
        compose.onNodeWithText("4 sur 12").assertIsDisplayed()
        compose.onNodeWithContentDescription("Encore un petit dernier").performClick()
        compose.onNodeWithText("3 sur 10", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("10 animes terminés", useUnmergedTree = true).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/achievements.png")
    }

    @Test @Config(qualifiers = "fr-w891dp-h411dp-xhdpi") fun wardrobeInLandscape() {
        show("wardrobe-landscape") { Wardrobe(dressing, false, null, null, {}, {}) {} }
        compose.onNodeWithText("Porter au démarrage").performScrollTo().assertIsDisplayed()
    }

    /** L'onglet Profil : Kai, avec la tenue choisie, à la petite taille du menu. */
    @Test fun kaiIsTheProfileIcon() {
        show("menu-outfits") {
            Column {
                listOf(null, "PIRATES", "ACROBATICS", "HIKIKOMORI", "SERIES_1").forEachIndexed { index, name ->
                    CompositionLocalProvider(LocalOutfit provides outfitNamed(name)) { SectionBar(if (index % 2 == 0) Section.PROFILE else Section.AGENDA) {} }
                }
            }
        }
        compose.onAllNodesWithText("Profil").assertCountEquals(5)
    }

    @Test fun wardrobeWhileReading() {
        var failed by mutableStateOf(false)
        var retried = 0
        show("wardrobe-loading") { Wardrobe(null, failed, null, null, { retried++ }, {}) {} }
        compose.onNodeWithText("Lecture de ta liste…").assertIsDisplayed()
        failed = true
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, retried)
    }

    /** L'écran qui tourne ne fait pas oublier ce qui vient d'être gagné. */
    @Test fun newOutfitsStayMarkedWhenTheScreenTurns() {
        val tester = StateRestorationTester(compose)
        var seen by mutableStateOf<Set<String>?>(setOf("PIRATES"))
        tester.setContent { SyncKaiTheme { Box(Modifier.size(84.dp)) { WardrobeKai(WardrobeActions({ dressing }, null, seen, {}, { seen = it })) } } }
        compose.onNodeWithContentDescription("Ta garde-robe").performClick()
        fun assertNew() = compose.onNodeWithContentDescription("Volley-ball").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Nouveau"))
        assertNew()
        tester.emulateSavedInstanceStateRestore()
        assertNew()
    }

    @Test fun wardrobeCard() {
        var read = 0
        val seen = mutableListOf<Set<String>>()
        show("wardrobe-card") { Box(Modifier.padding(16.dp).size(84.dp)) { WardrobeKai(WardrobeActions({ read++; dressing }, "PIRATES", null, {}, { seen += it })) } }
        assertEquals("rien n'est lu avant l'ouverture", 0, read)
        compose.onNodeWithContentDescription("Ta garde-robe").performClick()
        compose.waitForIdle()
        assertEquals(1, read)
        assertEquals(9 + 4, seen.single().size)
    }

    @Test fun yearCard() {
        var read = 0
        show("year-card") { Box(Modifier.padding(16.dp)) { YearCard(LocalDate.of(2026, 12, 30), emptyList(), zone, YearActions({ read++; null }) {}) } }
        assertEquals("la liste n'est lue qu'à l'ouverture", 0, read)
        compose.onNodeWithText("Ce que tu as terminé en 2026").assertIsDisplayed()
    }

    @Test fun profileNotReadYet() {
        var state by mutableStateOf(ProfileState(loading = true))
        var account by mutableStateOf(connected)
        var retried = 0
        show("profile-loading") { ProfileScreen(listOf(ServiceProfile(Tracker.ANILIST, account, state, ProfileActions(onRetry = { retried++ }))), emptyList(), emptyList(), sunday, zone) }
        compose.onNodeWithText("Chargement de ton profil…").assertIsDisplayed()
        unfold("Activité de SyncKai")
        compose.onNodeWithText("Aucun épisode synchronisé sur cette période").assertIsDisplayed()
        state = ProfileState(failed = true)
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, retried)
        account = Account(since = 1)
        compose.onNodeWithContentDescription("Connecter AniList").assertIsDisplayed()
        compose.onNodeWithText("Réessayer").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "en-w411dp-h891dp-xhdpi") fun nowPlayingInEnglish() {
        val playing = NowPlaying(Platform.PRIME, Verdict.Sure("KILL BLUE", Episode(1, 1, "Let's Go to School"), Reason.PLAYER_SCREEN), true, 136_000, 1_500_000)
        show("playing-english") { NowPlayingCard(playing, emptyMap(), emptyMap(), NowPlayingActions()) }
        compose.onNodeWithText("NOW PLAYING").assertIsDisplayed()
        compose.onNodeWithText("Season 1, episode 1 · “Let's Go to School”").assertIsDisplayed()
    }

    /** « Bande-annonce | Zootopie 2 » : ouvrir la page de la série n'y changerait rien. */
    @Test fun noAdviceForATrailer() {
        fun unknown(durationMs: Long) = NowPlaying(Platform.DISNEY, Verdict.Unknown(null, Reason.NO_SERIES), true, 10_000, durationMs)
        show("playing-trailer") {
            Column { listOf(95_000L, 1_426_000L).forEach { NowPlayingCard(unknown(it), emptyMap(), emptyMap(), NowPlayingActions()) } }
        }
        compose.onAllNodesWithText("Lance l'épisode depuis la page de la série pour que SyncKai la reconnaisse.").assertCountEquals(1)
    }

    /** Un film n'a pas de numéro, et son titre n'est pas répété. */
    @Test fun nowPlayingAFilm() {
        val reze = "CHAINSAW MAN – LE FILM : L'ARC DE REZE"
        val playing = NowPlaying(Platform.CRUNCHYROLL, Verdict.Sure(reze, Episode(null, 1, reze, film = true), Reason.PLAYER_SCREEN), true, 409_000, 5_940_000)
        show("playing-film") { NowPlayingCard(playing, emptyMap(), emptyMap(), NowPlayingActions()) }
        compose.onNodeWithText(reze).assertIsDisplayed()
        compose.onNodeWithText("Film").assertIsDisplayed()
    }

    /** « À noter » : rien ne part avant « Enregistrer la note ». */
    @Test fun ratingAFinishedSeries() {
        val finished = ToRate(3588, "Soul Eater")
        val rated = mutableListOf<Double>()
        var ignored = 0
        val state = SeriesState(toRate = listOf(finished), canRate = true)
        show("activity-rate") {
            Column {
                Box(Modifier.weight(1f)) { ActivityScreen(Activity(), emptyMap(), AnnouncedState(), { false }, connected, ActivityActions(onRate = { _, score -> rated += score }, onIgnoreRating = { ignored++ }), state) }
                SectionBar(Section.ACTIVITY, toCheck = 1) {}
            }
        }
        compose.onNodeWithText("À NOTER · 1").assertIsDisplayed()
        compose.onNodeWithText("Enregistrer la note").assertIsNotEnabled()
        val stars = compose.onNodeWithContentDescription("Noter Soul Eater")
        stars.performTouchInput { click(Offset(width * 0.83f, centerY)) }
        compose.onNodeWithText("8,5 / 10").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/activity-rate-chosen.png")
        compose.onNodeWithText("Une bonne pioche !").assertIsDisplayed()
        assertEquals(emptyList<Double>(), rated)
        compose.onNodeWithText("Enregistrer la note").performClick()
        assertEquals(listOf(8.5), rated)
        compose.onNodeWithText("Ignorer").performClick()
        assertEquals(1, ignored)
    }

    @Test fun excludingFromMySeries() {
        val asked = mutableListOf<Boolean>()
        var excluded by mutableStateOf(emptySet<Int>())
        show("series-to-exclude") { SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.TITLE, now, SeriesActions(onExclude = { series, on -> asked += on; excluded = if (on) setOf(series.id) else emptySet() }), excluded) }
        compose.onNodeWithContentDescription("Actions : Frieren").performClick()
        compose.onNodeWithText("Ne plus synchroniser").performScrollTo().performClick()
        compose.onNodeWithText("Exclue").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/series-excluded.png")
        compose.onNodeWithContentDescription("Actions : Frieren").performClick()
        compose.onNodeWithText("Réactiver la synchro").performScrollTo().performClick()
        assertEquals(listOf(true, false), asked)
    }

    @Test fun reactivatingASeriesExcludedFromMySeries() {
        var reactivated = 0
        show("settings-home") { SettingsScreen(Settings(excluded = mapOf(3588 to "Soul Eater")), granted, emptyList(), listOf(profileOf(connected), profileOf(Account(), service = Tracker.MAL)), SettingsActions(onReactivate = { reactivated = it })) }
        compose.onNodeWithText("Synchronisation", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Séries exclues", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-excluded-entry.png")
        compose.onNodeWithContentDescription("Réactiver Soul Eater").performClick()
        assertEquals(3588, reactivated)
    }

    private val suggestion = RecoItem(
        RecoCard(
            101280, "Tensei Shitara Slime Datta Ken", "TV", 2018, 24, 81, listOf("Action", "Adventure", "Comedy", "Fantasy"), listOf("Isekai", "Demons"), color = "#50a1e4",
            links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/series/x"), PlatformLink(Platform.NETFLIX, "https://www.netflix.com/title/1")),
        ),
        100.0,
        RecoReason("Sousou no Frieren", 9.5, listOf("Adventure", "Fantasy", "Demons")),
    )

    @Test fun forYou() {
        var state by mutableStateOf(RecoState(loading = false, current = suggestion, genres = listOf("Action", "Fantasy", "Slice of Life"), previous = listOf(suggestion.copy(card = suggestion.card.copy(id = 2, title = "Dungeon Meshi")))))
        val done = mutableListOf<String>()
        show("for-you") {
            ForYouScreen(state, ForYouActions({ done += "back" }, { state = state.copy(filter = it) }, { done += "another" }, { done += "add" }, { done += "dismiss" }, { done += "undo" }, { done += "restore" }, { done += "retry" }, { done += it }))
        }
        listOf("Parce que tu as noté Sousou no Frieren ★ 9,5/10", "Démons", "★ 8,1 / 10", "Où regarder").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Tranche de vie").performClick()
        compose.onNodeWithText("Films").performClick()
        assertEquals(RecoFilter("Slice of Life", RecoFormat.MOVIES), state.filter)
        compose.onNodeWithText("+ À regarder").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Tirer une autre suggestion").performClick()
        compose.onNodeWithText("Pas intéressé").performScrollTo().performClick()
        compose.onNodeWithText("Dungeon Meshi").performScrollTo().performClick()
        assertEquals(listOf("add", "another", "dismiss", "https://anilist.co/anime/2"), done)
        // Toute la carte ouvre la fiche : ici, sur « Démons » dans la raison
        done.clear()
        compose.onNodeWithText("Démons").performScrollTo().performClick()
        assertEquals(1, done.count { it.startsWith("https://anilist.co/anime/") })
        state = state.copy(added = ListStatus.PLANNING)
        compose.onNodeWithText("Dans ta liste · À regarder").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pas intéressé").assertDoesNotExist()
        state = state.copy(added = null, dismissed = true)
        compose.onNodeWithText("Annuler").performScrollTo().performClick()
        assertEquals("undo", done.last())
    }

    private val person = Person(
        PersonKind.CHARACTER, 7, "Frieren", "https://anilist.co/character/7", "フリーレン", listOf("Frieren the Slayer"), null, 23_116, false, Birthday(2, 29), "1000+",
        about = "An elven mage of the party of heroes.",
        roles = List(10) { PersonRole(it + 1, "Sousou no Frieren, partie ${it + 1}", null, 2023, main = it == 0, link = PersonLink(PersonKind.STAFF, 3, "Atsumi Tanezaki")) },
    )

    @Test @Config(qualifiers = "fr-w411dp-h1600dp-xhdpi") fun characterPage() {
        val opened = mutableListOf<Any>()
        show("person-character") { PersonScreen(PersonState("character/7", person), PersonKind.CHARACTER, "Sousou no Frieren", PersonActions(onAnime = opened::add, onPerson = { kind, id -> opened += kind to id })) }
        listOf("フリーレン", "29 février", "1000+", "2023 · Principal", "À propos").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("Sousou no Frieren, partie 9").assertDoesNotExist()
        compose.onNodeWithText("Voir tout").performClick()
        compose.onNodeWithText("Sousou no Frieren, partie 9").performScrollTo().performClick()
        compose.onAllNodesWithText("Atsumi Tanezaki")[0].performScrollTo().performClick()
        assertEquals(listOf<Any>(9, PersonKind.STAFF to 3), opened)
    }

    @Test @Config(qualifiers = "fr-w411dp-h1600dp-xhdpi") fun knownVoice() {
        val opened = mutableListOf<Any>()
        fun heard(anime: Int, title: String, character: String, status: ListStatus, progress: Int) = HeardRole(PersonRole(anime, title, link = PersonLink(PersonKind.CHARACTER, 20 + anime, character)), status, progress)
        val voice = Voice(PersonLink(PersonKind.STAFF, 3, "Atsumi Tanezaki"), listOf(
            heard(1, "SPY×FAMILY", "Anya Forger", ListStatus.COMPLETED, 25), heard(2, "Dungeon Meshi", "Une fée", ListStatus.CURRENT, 5),
            heard(3, "Dandadan", "Momo", ListStatus.PAUSED, 1), heard(4, "Yofukashi no Uta", "Akira", ListStatus.COMPLETED, 13),
        ))
        var kind by mutableStateOf(PersonKind.CHARACTER)
        show("person-voice") { PersonScreen(PersonState("p/$kind", person.copy(kind = kind), voice = voice), kind, null, PersonActions(onPerson = { k, id -> opened += k to id })) }
        listOf("Tu connais cette voix !", "Entendue dans 4 de tes séries.", "Dans tes séries, c'est aussi la voix de", "SPY×FAMILY · Terminé", "Dungeon Meshi · En cours · E5").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("Akira", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Anya Forger").performClick()
        assertEquals(listOf<Any>(PersonKind.CHARACTER to 21), opened)
        kind = PersonKind.STAFF
        compose.onNodeWithText("Dans tes séries, c'est la voix de").assertExists()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1600dp-xhdpi") fun staffAndStudioPages() {
        val works = listOf(PersonRole(1, "Sousou no Frieren", null, 2023, job = "Director, Key Animation (eps 1, 3), Title Logo Design, Eyecatch"))
        val staff = Person(PersonKind.STAFF, 3, "Keiichirou Saitou", "https://anilist.co/staff/3", birthday = Birthday(3, 5, 1993), jobs = listOf("Director"), roles = listOf(PersonRole(1, "Bocchi", null, 2022, main = false, link = PersonLink(PersonKind.CHARACTER, 9, "Kita"))), works = works)
        var shown by mutableStateOf(staff)
        show("person-staff") { PersonScreen(PersonState("p/${shown.id}", shown), shown.kind, null, PersonActions()) }
        listOf("Voix de", "A travaillé sur", "2023 · Réalisation, Animation clé (eps 1, 3), Logo du titre, Eyecatch", "5 mars 1993").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        shown = Person(PersonKind.STUDIO, 11, "MADHOUSE", "https://anilist.co/studio/11", favourites = 5, works = works)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/person-studio.png")
        compose.onNodeWithText("MADHOUSE").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-w411dp-h2200dp-xhdpi") fun memberPage() {
        val done = mutableListOf<String>()
        var hidden by mutableStateOf(false)
        val member = Person(PersonKind.MEMBER, 5, "Membre", "https://anilist.co/user/Membre", works = listOf(PersonRole(1, "Sousou no Frieren", null, 2023)), characters = listOf(PersonLink(PersonKind.CHARACTER, 7, "Frieren")), stats = ProfileStats(animes = 258, episodes = 3120, days = 54.0))
        show("person-member") { PersonScreen(PersonState("user/5", member), PersonKind.MEMBER, null, PersonActions(onOpen = { done += it }, onHide = {
            done += "$it"
            hidden = it
        }), hidden = hidden) }
        compose.onNodeWithContentDescription("Ouvrir Membre sur AniList").assertIsDisplayed()
        unfold("Favoris")
        compose.onNodeWithText("Sousou no Frieren", useUnmergedTree = true).assertExists()
        unfold("Personnages")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/person-member-open.png")
        compose.onNodeWithText("Signaler ou masquer").performScrollTo().performClick()
        compose.onNodeWithText("Signaler Membre").assertIsDisplayed()
        compose.onNodeWithText("Ouvrir sur AniList").performClick()
        compose.onNodeWithText("Signaler ou masquer").performClick()
        compose.onNodeWithText("Masquer").performClick()
        compose.onNodeWithText("Réafficher").performClick()
        assertEquals(listOf("https://anilist.co/user/Membre", "true", "false"), done)
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun followAMember() {
        val done = mutableListOf<String>()
        var bond by mutableStateOf(MemberState(5))
        val member = Person(PersonKind.MEMBER, 5, "Membre", "https://anilist.co/user/Membre", stats = ProfileStats(animes = 258, episodes = 3120, days = 54.0))
        val actions = PersonActions(bond = BondActions({ done += "$it" }, { done += "relu" }) { done += "message" }, onHide = {})
        show("member-follow") { PersonScreen(PersonState("user/5", member), PersonKind.MEMBER, null, actions, bond = bond) }
        compose.onNodeWithText("Suivre").assertIsNotEnabled()
        bond = MemberState(5, failed = true)
        compose.onNodeWithText("Suivre").performClick()
        bond = MemberState(5, Bond(following = false, follower = true))
        compose.onNodeWithText("Te suit").assertIsDisplayed()
        compose.onNodeWithText("Suivre").performClick()
        bond = MemberState(5, Bond(following = true))
        compose.onNodeWithText("Suivi").performClick()
        compose.onNodeWithText("Ne plus suivre Membre ?").assertIsDisplayed()
        compose.onNodeWithText("Annuler").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/member-followed.png")
        compose.onNodeWithText("Suivi").performClick()
        compose.onNodeWithText("Ne plus suivre").performClick()
        bond = MemberState(5, Bond(following = false, requested = true))
        compose.onNodeWithText("Demande envoyée").assertIsNotEnabled()
        compose.onNodeWithText("Message").performClick()
        assertEquals(listOf("relu", "true", "false", "message"), done)
        bond = MemberState(5, Bond(following = false), unsent = true)
        compose.onNodeWithText("Ton texte est gardé", substring = true).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/member-unsent.png")
    }

    @Test fun messagesWithAMember() {
        val done = mutableListOf<String>()
        val member = PersonLink(PersonKind.MEMBER, 5, "Membre")
        fun message(id: Int, minutes: Long, text: String, mine: Boolean, private: Boolean = true, replies: Int = 0) = FeedItem(id, now - minutes * 60_000, member, FeedAction.STATUS, null, 0, "", null, mine, text = text, private = private, replies = replies)
        var chat by mutableStateOf(Chat(listOf(message(2, 5, "Tu as vu le dernier épisode ?", true), message(1, 3000, "Salut !", false, private = false, replies = 2)), draft = "Coucou"))
        show("member-chat") { ChatScreen("Membre", "https://anilist.co/user/Membre", chat, now, ChatActions(onPrivate = { chat = chat.copy(private = it) }, onSend = { done += "envoi" }, onTalk = { done += "message ${it.id}" })) }
        compose.onNodeWithText("Vous deux seulement pouvez le lire sur AniList.").assertIsDisplayed()
        compose.onNodeWithText("Envoyer").performClick()
        compose.onNodeWithText("Salut !").performClick()
        compose.onNodeWithText("Message privé").performClick()
        compose.onNodeWithText("Tout le monde peut le lire sur son profil AniList.").assertIsDisplayed()
        chat = chat.copy(notSent = true)
        compose.onNodeWithText("AniList n'a pas confirmé.", substring = true).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/member-chat-not-sent.png")
        assertEquals(listOf("envoi", "message 1"), done)
    }

    @Test fun followedAndFollowers() {
        val done = mutableListOf<String>()
        var state by mutableStateOf(MembersState(items = List(4) { PersonLink(PersonKind.MEMBER, it, "Membre $it") }, next = 2))
        show("members") { MembersScreen(state, MembersActions(onKind = { state = MembersState(it, items = emptyList()) }, onType = { state = state.copy(text = it) }, onMore = { done += "suite" }) { done += it.name }) }
        compose.onNodeWithText("Membre 2").performClick()
        compose.onNodeWithText("Voir plus").performClick()
        compose.onNodeWithText("Abonnés").performClick()
        compose.onNodeWithText("Personne ne te suit encore.").assertIsDisplayed()
        state = MembersState(text = "zzz", items = emptyList())
        compose.onNodeWithText("Aucun membre ne porte ce nom.").assertIsDisplayed()
        compose.onNodeWithText("Abonnés").assertDoesNotExist()
        assertEquals(listOf("Membre 2", "suite"), done)
    }

    @Test fun activityFeed() {
        val opened = mutableListOf<Int>()
        fun item(id: Int, minutes: Long, action: FeedAction, episodes: String? = null, mine: Boolean = false) =
            FeedItem(id, now - minutes * 60_000, PersonLink(PersonKind.MEMBER, 100 + id, "Membre $id"), action, episodes, id, "Anime $id", null, mine)
        val items = listOf(item(1, 0, FeedAction.WATCHED, "5"), item(2, 5, FeedAction.WATCHED, "5 - 7", mine = true), item(3, 180, FeedAction.PLANNED), item(4, 3000, FeedAction.COMPLETED))
        var tab by mutableStateOf(ActivityTab.FOLLOWING)
        show("activity-feed") { FeedScreen(FeedState(items = items, before = 1), now, FeedActions(onMore = { opened += -1 }, onAnime = opened::add, onMember = opened::add)) { ActivityTabs(tab) { tab = it } } }
        listOf("A regardé l'épisode 5", "A regardé les épisodes 5–7", "Toi", "Veut regarder", "maintenant").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("Anime 1", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Membre 1", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Global").performClick()
        assertEquals(listOf(1, 101) to ActivityTab.GLOBAL, opened to tab)
    }

    /** Rangé par anime : replié au départ, une seule carte ouverte, et l'ordre d'avant à un appui. */
    @Test @Config(qualifiers = "fr-w411dp-h1600dp-xhdpi") fun feedByAnime() {
        val opened = mutableListOf<String>()
        fun item(id: Int, member: String, action: FeedAction, episodes: String?, anime: Int, seen: Int?, mine: Boolean = false) =
            FeedItem(id, now - id * 60_000L, PersonLink(PersonKind.MEMBER, 100 + member.length, member), action, episodes, anime, "Anime $anime", null, mine, total = 12, seen = seen)
        val items = listOf(item(1, "Léa", FeedAction.WATCHED, "10", 1, 8), item(2, "Nora", FeedAction.WATCHED, "10", 1, 8), item(3, "Sacha", FeedAction.WATCHED, "9", 1, 8), item(4, "Moi-même", FeedAction.WATCHED, "8", 1, 8, mine = true), item(5, "Sacha", FeedAction.COMPLETED, null, 2, null), item(6, "Léa", FeedAction.WATCHED, "3", 3, 3), item(7, "Nora", FeedAction.PLANNED, null, 4, null), item(8, "Sacha", FeedAction.WATCHED, "7", 1, 8))
        var byAnime by mutableStateOf(true)
        val actions = FeedActions(onAnime = { opened += "anime $it" }, onMember = { opened += "membre $it" }, onTalk = { opened += "commentaires ${it.id}" })
        show("activity-by-anime") { FeedScreen(FeedState(items = items), now, actions, byAnime = byAnime, onByAnime = { byAnime = it }) { ActivityTabs(ActivityTab.FOLLOWING) {} } }
        listOf("Devant toi : Léa, Nora +1", "Pas dans ta liste", "Au même épisode que toi : Léa", "Nora · Veut regarder").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("Ouvrir la fiche").assertDoesNotExist()
        compose.onNodeWithText("Anime 1", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Toi", useUnmergedTree = true).assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/activity-by-anime-open.png")
        compose.onNodeWithText("1 activité précédente", useUnmergedTree = true).performClick()
        compose.onNodeWithText("A regardé l'épisode 7", substring = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Nora", useUnmergedTree = true).performClick()
        compose.onAllNodesWithContentDescription("Commentaires", useUnmergedTree = true)[0].performClick()
        compose.onNodeWithText("Ouvrir la fiche").performScrollTo().performClick()
        // Une seule à la fois
        compose.onNodeWithText("Anime 3", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Toi", useUnmergedTree = true).assertDoesNotExist()
        compose.onAllNodesWithText("Ouvrir la fiche").assertCountEquals(1)
        compose.onNodeWithText("Dans l'ordre").performScrollTo().performClick()
        compose.onNodeWithText("Ouvrir la fiche").assertDoesNotExist()
        assertEquals(listOf("membre 104", "commentaires 1", "anime 1"), opened)
        assertEquals(false, byAnime)
    }

    /** MyAnimeList seul : ses propres changements, à son nom, sans « J'aime » ni commentaires. */
    @Test fun malFeed() {
        val opened = mutableListOf<Int>()
        fun item(id: Int, action: FeedAction, episodes: String?, title: String = "Anime $id") = FeedItem(id, now - id * 3_600_000L, null, action, episodes, -id, title, null, mine = true)
        var tab by mutableStateOf(ActivityTab.GLOBAL)
        show("mal-feed") { FeedScreen(FeedState(items = listOf(item(1, FeedAction.WATCHED, "5"), item(2, FeedAction.COMPLETED, "12", "Ansatsu Kizoku ga Tensei suru to Isekai Kizoku ni naru, un titre bien trop long pour une ligne"), item(3, FeedAction.REWATCHED_EPISODE, "1 - 5"))), now, FeedActions(onAnime = opened::add), stringResource(R.string.feed_mal_hint)) { ActivityTabs(tab, mal = true) { tab = it } } }
        listOf("Le dernier changement de chaque série de ta liste MyAnimeList.", "A regardé l'épisode 5", "A revu les épisodes 1–5", "A terminé", "MyAnimeList").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onAllNodesWithText("Toi", useUnmergedTree = true).assertCountEquals(3)
        listOf("Abonnements", "Global").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertDoesNotExist() }
        compose.onAllNodesWithContentDescription("J'aime", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Anime 1", useUnmergedTree = true).performClick()
        compose.onNodeWithText("SyncKai").performClick()
        assertEquals(listOf(-1) to ActivityTab.SYNCKAI, opened to tab)
    }

    /** Un appui long montre qui aime sans rien aimer ; sans « J'aime », il ne fait rien. */
    @Test fun likers() {
        val done = mutableListOf<String>()
        fun item(id: Int, like: Like) = FeedItem(id, now, PersonLink(PersonKind.MEMBER, 100 + id, "Membre $id"), FeedAction.WATCHED, "5", id, "Anime $id", null, like = like)
        val people = (1..3).map { PersonLink(PersonKind.MEMBER, it, "Personne $it") }
        show("feed-likers") {
            Column {
                val actions = FeedActions(onLike = { done += "aimer ${it.id}" }, onLikers = { done += "voir ${it.id}" })
                FeedRow(item(1, Like(3)), now, actions)
                FeedRow(item(2, Like()), now, actions)
                LikersList(Likers(1, Likeable.ACTIVITY, 3, people), { done += "membre $it" }) {}
            }
        }
        val hearts = compose.onAllNodesWithContentDescription("J'aime")
        hearts[0].assertIsOff().performTouchInput { longClick() }
        hearts[1].performTouchInput { longClick() }
        assertEquals("relâcher n'aime pas", listOf("voir 1"), done)
        hearts[1].performClick()
        compose.onNodeWithText("Personne 2").performClick()
        assertEquals(listOf("voir 1", "aimer 2", "membre 2"), done)
    }

    /** Lâché trop tôt, rien n'est relu ; tiré jusqu'au bout, Kai sourit, attend la réponse puis s'en va. */
    @Test fun pullToRefresh() {
        var asked = 0
        var loading by mutableStateOf(false)
        var failed by mutableStateOf(false)
        fun picture(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/refresh-$name.png")
        fun pull(distance: Float, name: String) {
            compose.onRoot().performTouchInput {
                down(center)
                repeat(10) { moveBy(Offset(0f, distance / 10)) }
            }
            compose.mainClock.advanceTimeBy(300)
            picture(name)
            compose.onRoot().performTouchInput { up() }
            compose.mainClock.advanceTimeBy(300)
        }
        show("refresh-none") {
            KaiRefresh(loading, failed, { asked++; loading = true }, LocalTime.NOON, SPRING) { SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.TITLE, now, SeriesActions()) }
        }
        compose.onNodeWithContentDescription("Actualiser").assertDoesNotExist()
        compose.mainClock.autoAdvance = false
        pull(150f, "pulled")
        assertEquals(0, asked)
        compose.mainClock.advanceTimeBy(1_000)
        pull(600f, "reached")
        assertEquals(1, asked)
        compose.onNodeWithContentDescription("Actualiser").assertExists()
        picture("loading")
        loading = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(400)
        picture("done")
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithContentDescription("Actualiser").assertDoesNotExist()
        // Sans tirer : l'action du titre, pour un lecteur d'écran
        val title = compose.onNodeWithText("En cours").fetchSemanticsNode().config[SemanticsActions.CustomActions].single()
        assertEquals("Actualiser", title.label)
        compose.runOnUiThread { title.action() }
        compose.mainClock.advanceTimeBy(300)
        assertEquals(2, asked)
        failed = true
        loading = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(400)
        picture("failed")
    }

    /** Après minuit, Kai dort et le dit. */
    @Test fun pullToRefreshLate() {
        show("refresh-late-none") { KaiRefresh(false, false, {}, LocalTime.of(0, 47), SPRING) { SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.TITLE, now, SeriesActions()) } }
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 60f)) }
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Il est 00:47. J'actualise sans bruit.").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/refresh-late.png")
    }

    /** Kai attend, et un lecteur d'écran n'entend qu'une chose : le texte, en cours. */
    private fun assertWaiting(text: String) { compose.onNodeWithText(text).assertIsDisplayed().assert(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)) }

    @Test fun waitingForTheSearch() {
        show("search-loading") { SearchScreen(SearchState("hotaru", searching = true), 2026, SearchActions()) }
        assertWaiting("Recherche…")
    }

    @Test fun waitingInAPanel() {
        var step by mutableStateOf(TranslationStep.DOWNLOADING)
        show("panel-downloading") { Synopsis(R.string.page_synopsis, "The adventure is over.", SynopsisTranslation("anime/1", "fr", step), { _, _ -> }) {} }
        assertWaiting("Téléchargement de la langue…")
        step = TranslationStep.TRANSLATING
        assertWaiting("Traduction en cours…")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/panel-translating.png")
    }

    /** Tirer la page pendant le premier chargement : le Kai du milieu laisse la place à celui qui descend. */
    @Test fun pullDuringTheFirstLoad() {
        show("series-loading") { KaiRefresh(true, false, {}, LocalTime.NOON, SPRING) { SeriesScreen(SeriesState(loading = true), connected, SeriesSort.TITLE, now, SeriesActions()) } }
        assertWaiting("Chargement de tes séries…")
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 60f)) }
        }
        compose.mainClock.advanceTimeBy(500)
        assertWaiting("Chargement de tes séries…")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/series-loading-pulled.png")
    }

    @Test fun iHaveTime() {
        val rail = Series(1, "Railgun", progress = 7, episodes = 12, minutes = 24, airing = AiringStatus.FINISHED, updatedAt = 9, links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/railgun")))
        val short = Series(2, "Studio Minuit", progress = 4, episodes = 24, minutes = 12, airing = AiringStatus.FINISHED, updatedAt = 5)
        val opened = mutableListOf<String>()
        show("evening") { Surface { EveningPlan(listOf(short, rail), now, { opened += it.title }, { opened += it }) } }
        compose.onNodeWithText("35 min de visionnage").assertIsDisplayed()
        compose.onNodeWithText("il reste 10 min").assertIsDisplayed()
        compose.onNodeWithText("Épisode 8").assertIsDisplayed()
        compose.onNodeWithText("Commencer").performClick()
        compose.onNodeWithText("Autre idée").performClick()
        compose.onNodeWithText("Épisodes 5 à 7").assertIsDisplayed()
        // Sans plateforme connue, la fiche
        compose.onNodeWithText("Commencer").performClick()
        compose.onNodeWithText("1,5 h").performClick()
        compose.onNodeWithText("1 h 25 min de visionnage").assertIsDisplayed()
        compose.onNodeWithText("2 h").performClick()
        compose.onNodeWithText("Épisodes 8 à 12").assertIsDisplayed()
        compose.onNodeWithText("pile à temps").assertIsDisplayed()
        compose.onNodeWithText("Railgun").performClick()
        assertEquals(listOf("https://www.crunchyroll.com/railgun", "Studio Minuit", "Railgun"), opened)
    }

    @Test fun iHaveTimeFromMySeries() {
        val rail = Series(1, "Railgun", progress = 7, episodes = 12, minutes = 24, airing = AiringStatus.FINISHED, updatedAt = now)
        show("series-time") { SeriesScreen(SeriesState(listOf(rail)), connected, SeriesSort.TITLE, now, SeriesActions()) }
        compose.onNodeWithText("J'ai du temps").performClick()
        compose.onNodeWithText("Tu as combien de temps ?").assertExists()
    }

    /** De 1 à 10, six humeurs. */
    @Test fun kaiFollowsTheScore() {
        assertEquals(null, scoreMood(0.0))
        assertEquals(listOf("SAD", "SAD", "GRUMPY", "MEH", "CONTENT", "CONTENT", "PARTY", "PARTY", "LOVE"), listOf(0.5, 2.5, 3.0, 6.5, 7.0, 8.5, 9.0, 9.5, 10.0).map { scoreMood(it)?.name })
        show("kai-scores") { FlowRow { ScoreMood.entries.forEach { mood -> Column(Modifier.width(180.dp)) { ScoreKai(mood, 96.dp); Text(scorePhrase(mood, R.string.rate_question)) } } } }
    }

    @Test fun kaiCountsTheEpisodes() {
        val entry = EntryAnswer(Platform.CRUNCHYROLL, "Railgun", null, 10, EntryChoice(3, "Railgun", "TV", 12, 2009, 10), emptyList())
        val playing = NowPlaying(Platform.CRUNCHYROLL, Verdict.Sure("Railgun", Episode(null, 10, null), Reason.PLAYER_SCREEN), true, 660_000, 1_426_000)
        show("playing-in-a-row") { Column { listOf(3, 2).forEach { NowPlayingCard(playing, emptyMap(), emptyMap<String, EntryAnswer>().with(entry), NowPlayingActions(), it) } } }
        compose.onNodeWithText("3 épisodes d'affilée").assertIsDisplayed()
        compose.onNodeWithText("Plus que 2 avant la fin.").assertIsDisplayed()
        compose.onNodeWithText("2 épisodes d'affilée").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1400dp-xhdpi") fun activityComments() {
        val done = mutableListOf<String>()
        val item = FeedItem(1, now - 60_000, PersonLink(PersonKind.MEMBER, 4, "Membre 1"), FeedAction.WATCHED, "5", 1, "Sousou no Frieren", null, like = Like(3, true), replies = 2)
        val replies = listOf(
            Reply(1, now - 50_000, PersonLink(PersonKind.MEMBER, 5, "Membre 2"), "Superbe épisode, ~!elle pleure!~ à la fin.", Like(1)),
            Reply(2, now - 40_000, PersonLink(PersonKind.MEMBER, 6, "Moi"), "D'accord !", mine = true),
        )
        var talk by mutableStateOf(Talk(item, replies, next = 2))
        show("activity-talk") {
            TalkScreen(talk, now, "Activité", FeedActions(onLike = { done += "aimer" }), TalkActions(onBack = { done += "retour" }, onDraft = { talk = talk.copy(draft = it) }, onSend = { done += "publier" }, onLike = { done += "aimer ${it.id}" }, onDelete = { done += "supprimer ${it.id}" }, onHide = { done += "masquer ${it.id}" }))
        }
        compose.onNodeWithText("Publier").assertIsNotEnabled()
        compose.onNodeWithText("Écrire un commentaire").performTextInput("Bravo")
        compose.onNodeWithText("Publier").performClick()
        compose.onNodeWithText("Superbe épisode, █████ à la fin.").assertExists()
        compose.onNodeWithText("Montrer le spoiler").performClick()
        compose.onNodeWithText("Superbe épisode, elle pleure à la fin.").assertExists()
        compose.onAllNodesWithContentDescription("J'aime")[0].assertIsOn().performClick()
        compose.onAllNodesWithContentDescription("J'aime")[1].assertIsOff().performClick()
        compose.onNodeWithContentDescription("Supprimer").performClick()
        compose.onNodeWithText("Supprimer ce commentaire ?").assertIsDisplayed()
        compose.onNodeWithText("Supprimer").performClick()
        compose.onNodeWithContentDescription("Signaler Moi").assertDoesNotExist()
        compose.onNodeWithContentDescription("Signaler Membre 2").performClick()
        compose.onNodeWithText("Masquer").performClick()
        assertEquals(listOf("publier", "aimer", "aimer 1", "supprimer 2", "masquer 5"), done)
        talk = Talk(item.copy(locked = true), emptyList())
        compose.onNodeWithText("Les commentaires sont fermés.").assertIsDisplayed()
        compose.onNodeWithText("Publier").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1400dp-xhdpi") fun commentsAboutALaterEpisode() {
        val item = FeedItem(1, now - 60_000, PersonLink(PersonKind.MEMBER, 4, "Membre 1"), FeedAction.WATCHED, "9", 1, "Sousou no Frieren", null, replies = 3, ahead = true)
        val replies = listOf(
            Reply(1, now - 50_000, PersonLink(PersonKind.MEMBER, 5, "Membre 2"), "Quelle fin, ~!elle pleure!~ !"),
            Reply(2, now - 45_000, PersonLink(PersonKind.MEMBER, 7, "Membre 3"), "Je ne m'y attendais pas."),
            Reply(3, now - 40_000, PersonLink(PersonKind.MEMBER, 6, "Moi"), "D'accord !", mine = true),
        )
        var shield by mutableStateOf(true)
        show("activity-shield") { TalkScreen(Talk(item, replies), now, "Activité", FeedActions(), TalkActions(), shield) }
        compose.onNodeWithText("Tu n'en es pas encore là : ces commentaires sont cachés. Touche-en un pour le lire.").assertIsDisplayed()
        compose.onNodeWithText("Je ne m'y attendais pas.").assertDoesNotExist()
        compose.onNodeWithText("Montrer le spoiler").assertDoesNotExist()
        compose.onNodeWithText("D'accord !").assertExists()
        compose.onAllNodesWithText("Commentaire caché : toucher pour lire")[1].performClick()
        compose.onNodeWithText("Je ne m'y attendais pas.").assertExists()
        compose.onNodeWithText("Quelle fin, █████ !").assertDoesNotExist()
        shield = false
        compose.onNodeWithText("Quelle fin, █████ !").assertExists()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun aTopicAboutALaterEpisode() {
        val nilo = PersonLink(PersonKind.MEMBER, 4, "Nilo")
        val item = FeedItem(8, now - 90_000, nilo, FeedAction.STATUS, null, 0, "", null, text = "[Spoilers] Rail 9 - Episode 9 Discussion\nThe captain leaves.", forum = true, ahead = true)
        show("forum-topic-shield") { TalkScreen(Talk(item, emptyList()), now, "Rail 9", FeedActions(), TalkActions()) }
        compose.onNodeWithText("The captain leaves.", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Commentaire caché : toucher pour lire").performClick()
        compose.onNodeWithText("The captain leaves.", substring = true).assertExists()
    }

    @Test fun aStatusAndAMessage() {
        val milo = PersonLink(PersonKind.MEMBER, 4, "Milo")
        val status = FeedItem(1, now - 60_000, milo.copy(name = "Moi"), FeedAction.STATUS, null, 0, "", null, mine = true, like = Like(3), replies = 1, text = "Fini Frieren, ~!elle pleure!~ quelle série !")
        var item by mutableStateOf(status)
        val done = mutableListOf<String>()
        show("activity-status") { TalkScreen(Talk(item, listOf(Reply(1, now - 50_000, milo, "Oui !"))), now, "Activité", FeedActions(), TalkActions(onOpen = { done += it }, onHide = { done += it.name })) }
        compose.onNodeWithText("Signaler Milo").assertDoesNotExist()
        compose.onNodeWithText("Montrer le spoiler").performClick()
        compose.onNodeWithText("Fini Frieren, elle pleure quelle série !").assertIsDisplayed()
        compose.onNodeWithText("Publié sous ton nom sur AniList, visible par tous.").assertIsDisplayed()
        item = status.copy(id = 2, member = milo, mine = false, text = "Salut !", private = true)
        compose.onNodeWithText("Salut !").assertIsDisplayed()
        compose.onNodeWithText("Publié sous ton nom sur AniList, visible par tous.").assertDoesNotExist()
        compose.onNodeWithText("Signaler Milo").assertIsDisplayed()
        item = FeedItem(3, now, milo, FeedAction.READ, "12", 0, "Un manga", null)
        compose.onNodeWithText("A lu le chapitre 12").assertIsDisplayed()
        item = FeedItem(4, 0, null, FeedAction.STATUS, null, 0, "", null, forum = true, comment = 8)
        compose.onNodeWithText("Publié sous ton nom sur AniList, visible par tous.").assertDoesNotExist()
        compose.onNodeWithText("Ouvrir sur AniList", substring = true).performClick()
        assertEquals("https://anilist.co/forum/thread/4/comment/8", done.last())
    }

    @Test @Config(qualifiers = "fr-w411dp-h1400dp-xhdpi") fun notifications() {
        val done = mutableListOf<String>()
        val someone = PersonLink(PersonKind.MEMBER, 4, "Milo")
        val activity = FeedItem(70, now, null, FeedAction.WATCHED, "5", 1, "Sousou no Frieren", null)
        fun item(id: Int, kind: BellKind, member: PersonLink? = null, title: String? = null, anime: Int? = null, page: String? = null, talk: FeedItem? = null) =
            BellItem(id, kind, now - id * 3_600_000L, member, anime, title, null, 9, page, talk)
        val people = listOf(BellKind.MESSAGE, BellKind.MENTION, BellKind.REPLY_TOO, BellKind.LIKE, BellKind.REPLY_LIKE, BellKind.FORUM_REPLY, BellKind.FORUM_LIKE, BellKind.FOLLOW_REQUEST, BellKind.FOLLOW_ACCEPTED)
        val items = listOf(
            item(1, BellKind.EPISODE, title = "Dungeon Meshi", anime = 2),
            item(2, BellKind.REPLY, someone, talk = activity, page = "https://anilist.co/activity/70"),
            item(3, BellKind.FOLLOW, someone),
            item(4, BellKind.OTHER, page = "https://anilist.co/notifications"),
            item(5, BellKind.REMOVED, title = "Fiche en double"),
        ) + people.mapIndexed { index, kind -> item(10 + index, kind, someone, page = "https://anilist.co/$kind") }
        var state by mutableStateOf(BellState(open = true, fresh = 2, items = items, next = 2))
        var own by mutableStateOf(false)
        val actions = BellActions(onMore = { done += "suite" }, onAnime = { done += "fiche $it" }, onMember = { done += "membre $it" }, onTalk = { done += "activité ${it.id}" }, onPage = { done += it })
        show("bell") { Column { ScreenTitle("Activité"); BellList(state, now, own, actions) } }
        listOf("Ép. 9 de Dungeon Meshi est sorti", "Milo a répondu à ton activité", "Milo te suit", "Du nouveau à lire sur AniList").forEach { compose.onNodeWithText(it).performClick() }
        compose.onNodeWithText("Voir plus").performScrollTo().performClick()
        assertEquals(listOf("fiche 2", "activité 70", "membre 4", "https://anilist.co/notifications", "suite"), done)
        own = true
        state = BellState(open = true, items = emptyList())
        compose.onNodeWithText("Aucune notification pour l'instant.").assertIsDisplayed()
        compose.onNodeWithText("MyAnimeList ne partage pas", substring = true).assertIsDisplayed()
        state = BellState(open = true, failed = true)
        compose.onNodeWithText("Réessayer").assertIsDisplayed()
    }

    /** Le nom le plus long, avec le choix du service, la cloche et les réglages. */
    @Test @Config(qualifiers = "ja-w360dp-h640dp-xhdpi") fun bellInTheTitle() {
        var opened = 0
        show("bell-title") {
            CompositionLocalProvider(LocalOpenSettings provides {}, LocalBell provides BellButton(12) { opened++ }) {
                ScreenTitle("プロフィール") { Box(Modifier.width(160.dp)) { Segmented(listOf("AniList", "MAL"), 0) {} } }
            }
        }
        compose.onNodeWithText("プロフィール").assertIsDisplayed()
        compose.onNodeWithContentDescription("お知らせ、未読：12").performClick()
        assertEquals(1, opened)
    }

    @Test fun searchAnime() {
        val opened = mutableListOf<String>()
        val typed = mutableListOf<String>()
        val found = listOf(
            FoundAnime(1, "Hotaru no Yomeiri", "Firefly Wedding", null, "TV", 2026, 12, 78, ListStatus.CURRENT),
            FoundAnime(2, "Ansatsu Kizoku ga Tensei suru to Isekai Kizoku ni naru, un titre bien trop long pour une ligne", null, null, "MOVIE", 2021, 1, null, null),
        )
        var state by mutableStateOf(SearchState("hotaru", results = found))
        show("search") { SearchScreen(state, 2026, SearchActions(onType = typed::add, onFilter = { state = state.copy(filters = it) }, onOpen = opened::add)) }
        listOf("Firefly Wedding", "TV · 2026 · 12 épisodes · ★ 7,8", "Film · 2021").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed() }
        val field = compose.onNodeWithContentDescription("Chercher un anime")
        field.performClick().assertIsFocused()
        compose.onNodeWithText("Hotaru no Yomeiri", useUnmergedTree = true).performClick()
        field.assertIsNotFocused()
        assertEquals(listOf("https://anilist.co/anime/1"), opened)
        compose.onNodeWithContentDescription("Chercher un anime").performTextReplacement("frieren")
        assertEquals(listOf("frieren"), typed)
        compose.onNodeWithText("Genres").performClick()
        compose.onNodeWithText("Aventure").performClick()
        compose.onNodeWithText("Comédie").performClick()
        assertEquals("le menu reste ouvert", setOf("Adventure", "Comedy"), state.filters.genres)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/search-filters.png")
    }

    @Test fun animesOfATag() {
        var state by mutableStateOf(SearchState(filters = SearchFilters(tags = setOf("Tag 1")), results = emptyList(), offered = listOf("Tag 1", "Tag 2")))
        var back = 0
        show("search-tag") { SearchScreen(state, 2026, SearchActions(onFilter = { state = state.copy(filters = it) }, onBack = { back++ }), "Sousou no Frieren") }
        compose.onNodeWithText("Ajouter un tag").performClick()
        compose.onNodeWithText("Tag 2").performClick()
        assertEquals(setOf("Tag 1", "Tag 2"), state.filters.tags)
        compose.onNodeWithContentDescription("Retour à Sousou no Frieren").performClick()
        assertEquals(1, back)
    }

    @Test @Config(qualifiers = "fr-w411dp-h2400dp-xhdpi") fun heartOriginAndTags() {
        val done = mutableListOf<Any>()
        val origin = Origin(9, "Frieren, le manga", null, "MANGA", AiringStatus.FINISHED, 147, 15, 2020, 2025, null)
        val page = frierenPage.copy(details = frierenDetails.copy(favourites = 1200, origin = origin))
        var heart by mutableStateOf<Heart?>(null)
        var origins by mutableStateOf(emptyMap<Int, OriginState>())
        show("anime-heart") {
            AnimeScreen(
                AnimePageState(1, page), null, false, null, now, "En cours", EntryLinks(),
                AnimeActions(onTag = { done += it }, onLove = { done += it }, onPlanOrigin = { done += it }, onDropOrigin = { done += -it }, onOpen = { done += it }), heart = heart, origins = origins,
            )
        }
        compose.onNodeWithText("Favoris").performClick()
        assertEquals(listOf<Any>(Like(1200, false)), done)
        heart = Heart(Like(1201, true))
        compose.onNodeWithText("Favoris").assertIsOn()
        compose.onNodeWithText("Frieren, le manga", useUnmergedTree = true).performScrollTo().performClick()
        listOf("Manga · terminé", "147 chapitres · 15 tomes · 2020 – 2025").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("+ À lire").performScrollTo().performClick()
        origins = mapOf(9 to OriginState(ListStatus.PLANNING, 70))
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-heart-origin.png")
        compose.onNodeWithText("Retirer").performClick()
        compose.onNodeWithText("Tag 0", substring = true).performScrollTo().performClick()
        assertEquals(listOf<Any>(9, -9), done.drop(1).take(2))
        assertEquals(frierenDetails.tags.first().name, done.last())
    }

    @Test @Config(qualifiers = "fr-w411dp-h2400dp-xhdpi") fun friendsAndTalks() {
        val done = mutableListOf<Any>()
        fun friend(id: Int, name: String, status: ListStatus, progress: Int, score: Double? = null) = Friend(PersonLink(PersonKind.MEMBER, id, name), status, progress, score)
        val friends = listOf(
            friend(1, "Inès", ListStatus.COMPLETED, 12, 9.0), friend(2, "Malo", ListStatus.COMPLETED, 12, 8.0), friend(3, "Lou", ListStatus.CURRENT, 9, 10.0), friend(4, "Théa", ListStatus.CURRENT, 7),
            friend(5, "Yuna", ListStatus.CURRENT, 3, 6.5), friend(6, "Basile", ListStatus.PAUSED, 2), friend(7, "Nino", ListStatus.PLANNING, 0),
        )
        val topics = (1..9).map { Topic(it, "[Spoilers] Rail 9 - Episode $it Discussion", 50 + it, now - it * 7_200_000L) } + Topic(20, "Favorite character so far?", 46, now) + List(15) { Topic(30 + it, "Sujet $it", 1, now - 200_000_000L - it) }
        val entry = Series(1, "Sousou no Frieren", progress = 7)
        var shield by mutableStateOf(true)
        show("anime-around") {
            AnimeScreen(
                AnimePageState(1, frierenPage), entry, false, null, now, "En cours", EntryLinks(),
                AnimeActions(onPerson = { _, id -> done += id }, onTalk = { topic, ahead -> done += topic.id to ahead }, onOpen = { done += it }), around = Around(friends, topics, next = 2), shield = shield,
            )
        }
        compose.onNodeWithText("Épisode 7 · 57 réponses").performScrollTo().performClick()
        compose.onNodeWithText("Tes amis").performScrollTo().performClick()
        compose.onNodeWithText("Tes amis, 3 notes").assertExists()
        compose.onNodeWithText("★ 7,8").assertExists()
        listOf("Devant toi", "Au même épisode que toi", "Épisode 3").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("★ 10").assertDoesNotExist()
        compose.onNodeWithText("Voir les 2 autres").performScrollTo().performClick()
        compose.onNodeWithText("Basile").performClick()
        compose.onNodeWithText("Discussions").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-around-open.png")
        compose.onNodeWithContentDescription("Épisode 9, pas vu").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Épisode 6, 56 réponses").performClick()
        compose.onNodeWithText("Favorite character so far?").assertDoesNotExist()
        compose.onNodeWithText("Autres sujets · 16+").performScrollTo().performClick()
        compose.onNodeWithText("Sujet 14").assertDoesNotExist()
        compose.onNodeWithText("Voir plus").performScrollTo().performClick()
        compose.onNodeWithText("Sujet 14").assertExists()
        compose.onNodeWithText("Favorite character so far?").performScrollTo().performClick()
        assertEquals(listOf<Any>(7 to false, 6, 9 to true, 6 to false, 20 to false), done)
        shield = false
        compose.onNodeWithContentDescription("Épisode 9, 59 réponses").assertExists()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1400dp-xhdpi") fun aForumTopic() {
        val nilo = PersonLink(PersonKind.MEMBER, 4, "Nilo")
        val replies = listOf(Reply(1, now - 50_000, nilo, "Best episode so far."), Reply(2, now - 40_000, nilo, "He ~!wrote the letters!~."))
        var talk by mutableStateOf(Talk(FeedItem(8, now - 90_000, nilo, FeedAction.STATUS, null, 0, "", null, replies = 2, text = "[Spoilers] Rail 9 - Episode 7 Discussion", forum = true, followed = false), replies))
        var translation by mutableStateOf<SynopsisTranslation?>(null)
        val done = mutableListOf<String>()
        show("forum-topic") {
            TalkScreen(talk, now, "Rail 9", FeedActions(), TalkActions(onFollow = { done += "suivre" }, onTranslate = { page, text, accepted ->
                done += "$text/$accepted"
                translation = SynopsisTranslation(page, "fr", TranslationStep.DONE, "Le meilleur épisode.\nIl █████.\nIl a écrit les lettres.")
            }), translation = translation)
        }
        compose.onNodeWithText("Épisode 7").assertIsDisplayed()
        compose.onNodeWithText("Suivre la discussion").performClick()
        talk = talk.copy(item = talk.item.copy(followed = true))
        compose.onNodeWithText("Discussion suivie : ses nouvelles réponses vont dans ta cloche").assertIsDisplayed()
        compose.onNodeWithText("Traduire avec Google").performClick()
        compose.onNodeWithText("Le meilleur épisode.").assertExists()
        compose.onNodeWithText("Montrer le spoiler").performClick()
        compose.onNodeWithText("Il a écrit les lettres.").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/forum-topic-translated.png")
        compose.onNodeWithText("Voir l'original").performClick()
        compose.onNodeWithText("Best episode so far.").assertExists()
        assertEquals(listOf("suivre", "Best episode so far.\nHe █████.\nHe wrote the letters./false"), done)
    }

    @Test fun heartOfACharacter() {
        val done = mutableListOf<Like>()
        show("person-heart") { PersonScreen(PersonState("character/7", person), PersonKind.CHARACTER, null, PersonActions(onLove = done::add), heart = Heart(Like(23_117, true), failed = true)) }
        compose.onNodeWithText("favoris").assertIsOn().performClick()
        compose.onNodeWithText("AniList ne répond pas. Réessaie dans un instant.").assertExists()
        assertEquals(listOf(Like(23_117, true)), done)
    }

    @Test fun similarSeries() {
        val cards = listOf(suggestion.card, suggestion.card.copy(id = 2, title = "Dungeon Meshi"))
        var state by mutableStateOf(SimilarState(1, "Sousou no Frieren", cards))
        val done = mutableListOf<String>()
        show("similar") { Similar(state, SimilarActions({ done += "retry" }, { done += it }) { done += "add ${it.id}" }) }
        compose.onNodeWithContentDescription("Ajouter Dungeon Meshi à À regarder").performClick()
        compose.onNodeWithText("Dungeon Meshi").performClick()
        state = state.copy(added = mapOf(2 to ListStatus.PLANNING))
        compose.onNodeWithText("Dans ta liste · À regarder").assertIsDisplayed()
        state = SimilarState(1, "Sousou no Frieren", emptyList())
        compose.onNodeWithText("Aucune autre série à te proposer à partir de celle-ci.").assertIsDisplayed()
        state = SimilarState(1, "Sousou no Frieren", failed = true)
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(listOf("add 2", "https://anilist.co/anime/2", "retry"), done)
    }

    @Test fun forYouFromMyList() {
        val listed = suggestion.copy(reason = null, since = LocalDate.of(2026, 4, 12).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        var state by mutableStateOf(RecoState(loading = false, current = suggestion, genres = listOf("Action")))
        val done = mutableListOf<String>()
        show("for-you-my-list") { ForYouScreen(state, ForYouActions(onAnother = { done += "another" }, onOpen = { done += it }, onSource = { state = state.copy(source = it, current = listed) })) }
        compose.onNodeWithText("Ma liste").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/for-you-my-list.png")
        compose.onNodeWithText("Dans ta liste depuis le 12 avr. 2026").assertExists()
        compose.onNodeWithText("+ À regarder").assertDoesNotExist()
        compose.onNodeWithText("Pas intéressé").assertDoesNotExist()
        compose.onNodeWithContentDescription("Tirer un autre anime de ma liste").performScrollTo().performClick()
        compose.onNodeWithText("Ouvrir la fiche").performScrollTo().performClick()
        assertEquals(listOf("another", "https://anilist.co/anime/101280"), done)
        state = RecoState(RecoSource.OWN, loading = false)
        compose.onNodeWithText("Rien à tirer : ta liste « À regarder » n'a aucun anime déjà sorti.").assertIsDisplayed()
        compose.onNodeWithText("Revoir les ignorées").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun forYouFromMyFriends() {
        fun fan(id: Int, name: String, score: Double) = Friend(PersonLink(PersonKind.MEMBER, id, name), ListStatus.COMPLETED, 12, score)
        val fans = listOf(fan(1, "Inès", 9.5), fan(2, "Malo", 9.0), fan(3, "Lou", 8.0))
        var state by mutableStateOf(RecoState(RecoSource.FRIENDS, loading = false, current = suggestion.copy(reason = null), friends = fans))
        val done = mutableListOf<Any>()
        show("for-you-my-friends") { ForYouScreen(state, ForYouActions(onSource = { done += it }, onMember = { done += it })) }
        compose.onNodeWithText("★ 9,5", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Inès").assertDoesNotExist()
        compose.onNodeWithText("Noté 8 ou plus par 3 personnes que tu suis").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/for-you-my-friends-open.png")
        compose.onNodeWithText("Malo").performScrollTo().performClick()
        compose.onNodeWithText("Nouveautés").performScrollTo().performClick()
        assertEquals(listOf<Any>(2, RecoSource.NEW), done)
        state = RecoState(RecoSource.FRIENDS, loading = false)
        compose.onNodeWithText("Aucune personne que tu suis n'a noté 8 ou plus un anime de ta liste « À regarder ».").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun reviewsOnThePage() {
        val opened = mutableListOf<Int>()
        val iris = MediaReview(3, "Iris", "A quiet and moving journey.", 95, 4, 41, 50)
        var harsh by mutableStateOf(listOf(MediaReview(5, "Nilo", "Too slow for me.", 40, 5, 3, 20)))
        show("anime-reviews") { Column(Modifier.padding(16.dp)) { Critiques(listOf(iris), harsh) { opened += it } } }
        compose.onNodeWithText("Iris · utile pour 41 sur 50").performClick()
        compose.onNodeWithText("Les plus sévères").performClick()
        compose.onNodeWithText("Iris", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Too slow for me.").performClick()
        assertEquals(listOf(3, 5), opened)
        harsh = listOf(iris)
        compose.onNodeWithText("Les plus sévères").assertDoesNotExist()
        compose.onNodeWithText("A quiet and moving journey.").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun aWholeReview() {
        val iris = PersonLink(PersonKind.MEMBER, 4, "Iris")
        val critique = Critique(3, iris, "A quiet and moving journey.", "The end is ~!a farewell!~.", 95, 41, 50, now)
        var state by mutableStateOf(CritiqueState(3, critique))
        var translation by mutableStateOf<SynopsisTranslation?>(null)
        var unfinished by mutableStateOf(true)
        val done = mutableListOf<Any>()
        show("review") {
            CritiqueScreen(state, "Rail 9", unfinished, 5, MediaReview(5, "Nilo", "Too slow for me.", 40), CritiqueActions(
                onRetry = { done += "encore" },
                onMember = { done += it },
                onNext = { done += "suite $it" },
                onTranslate = { text, accepted ->
                    done += "$text/$accepted"
                    translation = SynopsisTranslation("review/3/1", "fr", TranslationStep.DONE, "La fin est █████.\nLa fin est un adieu.")
                },
            ), translation)
        }
        compose.onNodeWithText("41 personnes sur 50 la trouvent utile").assertIsDisplayed()
        compose.onNodeWithText("Tu en es à l'épisode 5").assertIsDisplayed()
        compose.onNodeWithText("The end is", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Lire quand même").performClick()
        compose.onNodeWithText("The end is █████.").assertIsDisplayed()
        compose.onNodeWithText("Traduire avec Google").performClick()
        compose.onNodeWithText("Montrer le spoiler").performScrollTo().performClick()
        compose.onNodeWithText("La fin est un adieu.").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/review-read.png")
        compose.onNodeWithText("Critique suivante").performScrollTo().performClick()
        compose.onNodeWithText("Iris").performScrollTo().performClick()
        assertEquals(listOf<Any>("The end is █████.\nThe end is a farewell./false", "suite 5", 4), done)
        // Fini : le texte se lit tout de suite
        unfinished = false
        translation = null
        state = CritiqueState(6, critique.copy(id = 6))
        compose.onNodeWithText("Lire quand même").assertDoesNotExist()
        state = CritiqueState(6, failed = true)
        compose.onNodeWithText("Réessayer").performScrollTo().performClick()
        assertEquals("encore", done.last())
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun watchingTogether() {
        val lena = PersonLink(PersonKind.MEMBER, 5, "Léna", null)
        var state by mutableStateOf(DuoState(listOf(lena, PersonLink(PersonKind.MEMBER, 6, "Milo", null)), next = 2))
        val done = mutableListOf<String>()
        val items = listOf(suggestion.copy(reason = null), RecoItem(RecoCard(2, "Rail 9", "MOVIE", 2024, 1), 1.0))
        show("duo-members") { DuoScreen(state, DuoActions({ done += "back" }, { done += it.name }, { done += "more" }, { done += "pick" }, { done += it })) }
        compose.onNodeWithText("Léna").performClick()
        compose.onNodeWithText("Voir plus").performClick()
        state = state.copy(member = lena, duo = Duo(items, Closeness(72, 31)), pick = items[1])
        compose.onNodeWithText("2 animes en commun").assertExists()
        compose.onNodeWithText("Vos notes se ressemblent à 72 %").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/duo.png")
        compose.onNodeWithText("Un autre").performClick()
        compose.onAllNodesWithText("Rail 9")[0].performClick()
        assertEquals(listOf("Léna", "more", "pick", "https://anilist.co/anime/2"), done)
        state = state.copy(duo = null, failed = true)
        compose.onNodeWithText("Impossible de lire la liste de Léna. Vérifie ta connexion ; elle est peut-être aussi privée.").assertIsDisplayed()
        state = state.copy(duo = Duo(emptyList(), null), failed = false, pick = null)
        compose.onNodeWithText("Rien en commun pour l'instant").assertIsDisplayed()
        state = DuoState(emptyList())
        compose.onNodeWithText("Tu ne suis encore personne sur AniList.").assertIsDisplayed()
    }

    @Test fun forYouWithoutScores() {
        var state by mutableStateOf(RecoState(loading = false, cold = true, current = suggestion.copy(reason = null)))
        val done = mutableListOf<String>()
        show("for-you-cold") { ForYouScreen(state, ForYouActions(onFilter = { done += "filter" }, onRestore = { done += "restore" }, onRetry = { done += "retry" })) }
        compose.onNodeWithText("Note d'abord quelques séries").assertIsDisplayed()
        state = RecoState(loading = false, filter = RecoFilter("Drama"), more = true)
        compose.onNodeWithText("Retirer le filtre").performClick()
        state = RecoState(loading = false)
        compose.onNodeWithText("Revoir les ignorées").performClick()
        state = RecoState(loading = false, failed = true)
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(listOf("filter", "restore", "retry"), done)
    }

    @Test fun showingSkippedSuggestionsAgain() {
        var restored = 0
        show("settings-reco") { SettingsScreen(Settings(), granted, emptyList(), listOf(profileOf(connected), profileOf(Account(), service = Tracker.MAL)), SettingsActions(onRestoreReco = { restored++ }), dismissed = 3) }
        compose.onNodeWithText("Mes données", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-data.png")
        compose.onNodeWithText("Réafficher 3 suggestions ignorées").performClick()
        assertEquals(1, restored)
    }

    /** Fenêtre d'une tablette couchée, puis debout : le contenu reste lisible, au centre de ce que laisse le menu. */
    private fun onTablet(name: String, width: Int) {
        val profiles = listOf(profileOf(connected), profileOf(Account(), service = Tracker.MAL))
        var section by mutableStateOf(Section.WATCHING)
        show(name) {
            CompositionLocalProvider(LocalOpenSettings provides { section = Section.SETTINGS }) { Row {
                SectionRail(section, 2) { section = it }
                Box(Modifier.weight(1f)) {
                    when (section) {
                        Section.WATCHING -> SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.NEXT_EPISODE, now, SeriesActions())
                        Section.AGENDA -> ScheduleScreen(week, listOf(Release(1, 1, 5, at(21, 9))).byDay(week, listOf(frieren), Delays(), zone), sunday, false, AnnouncedState(), Platform.entries.toSet(), connected, ScheduleActions())
                        else -> SettingsScreen(Settings(), granted, emptyList(), profiles, SettingsActions())
                    }
                }
            } }
        }
        val left = MENU_WIDTH + (width.dp - MENU_WIDTH - 720.dp) / 2
        compose.onNodeWithText("Mes séries").assertLeftPositionInRootIsEqualTo(left)
        compose.onNodeWithText("Agenda").performClick()
        compose.onNodeWithText("Semaine").assertLeftPositionInRootIsEqualTo(left + 2.dp)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name-agenda.png")
        compose.onNodeWithContentDescription("Réglages").performClick()
        compose.onNodeWithText("Synchronisation", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name-settings.png")
    }

    @Test @Config(qualifiers = "fr-w1493dp-h934dp-land-xhdpi") fun tabletLandscape() = onTablet("tablet-landscape", 1493)

    @Test @Config(qualifiers = "fr-w934dp-h1493dp-port-xhdpi") fun tabletPortrait() = onTablet("tablet-portrait", 934)

    /** La fiche à droite de la liste ; une fenêtre plus étroite ne montre que la fiche. */
    private fun listAndPage(name: String, beside: Boolean) {
        var opened by mutableStateOf<Int?>(null)
        show(name) {
            Row {
                SectionRail(Section.WATCHING) {}
                ListAndPage(
                    opened != null,
                    opened,
                    list = { SeriesScreen(SeriesState(listOf(frieren, frieren.copy(id = 2, title = "Dungeon Meshi"))), connected, SeriesSort.NEXT_EPISODE, now, SeriesActions(onDetails = { opened = it.id })) },
                ) { AnimeScreen(AnimePageState(1, frierenPage), frieren, false, null, now, if (it) null else "En cours", EntryLinks(), AnimeActions(onBack = { opened = null })) }
            }
        }
        compose.onNodeWithText("Frieren").performClick()
        compose.onNodeWithText("Synopsis").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name-opened.png")
        compose.onNodeWithText("Dungeon Meshi").run { if (beside) assertIsDisplayed() else assertDoesNotExist() }
        compose.onNodeWithContentDescription(if (beside) "Fermer" else "Retour à En cours").performScrollTo().performClick()
        compose.onNodeWithText("Synopsis").assertDoesNotExist()
        compose.onNodeWithText("Dungeon Meshi").assertIsDisplayed()
    }

    /** Sur une tablette, l'appui long montre l'aperçu à droite : la liste reste lisible, et la fiche ouverte retrouve sa place ensuite. */
    @Test @Config(qualifiers = "fr-w1280dp-h600dp-land-xhdpi") fun previewBesideTheList() {
        var opened by mutableStateOf<Int?>(null)
        var previewed by mutableStateOf<Int?>(null)
        val done = mutableListOf<String>()
        val series = listOf(frieren, frieren.copy(id = 2, title = "Dungeon Meshi"))
        val state = SeriesState(series, ScoreFormat.POINT_100)
        val actions = SeriesActions(
            onEdit = { it, edit -> done += "${it.title} $edit" },
            onAddOne = { done += "${it.title} +1" },
            onDetails = {
                previewed = null
                opened = it.id
            },
            onPreview = { previewed = it },
        )
        lateinit var back: OnBackPressedDispatcher
        show("tablet-preview-none") {
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            val pages = rememberSaveableStateHolder()
            val peeked = series.find { it.id == previewed }
            Row {
                SectionRail(Section.WATCHING) {}
                ListAndPage(peeked != null || opened != null, peeked?.id ?: opened, list = { SeriesScreen(state, connected, SeriesSort.NEXT_EPISODE, now, actions, previewed = previewed) }) {
                    if (peeked != null) SeriesPreviewPane(peeked, state, now, actions) { previewed = null }
                    else pages.SaveableStateProvider("page-$opened") { AnimeScreen(AnimePageState(1, frierenPage.copy(details = frierenDetails)), null, false, null, now, null, EntryLinks(), AnimeActions()) }
                }
            }
        }
        // Sur l'affiche : au centre d'une rangée étroite, il y a les boutons − et +
        fun row(title: String) = compose.onNode(hasText(title) and hasClickAction())
        fun hold(title: String) = row(title).performTouchInput { longClick(Offset(8f, centerY)) }
        fun touch(title: String) = row(title).performTouchInput { click(Offset(8f, centerY)) }
        val synopsis = { compose.onNodeWithText("Synopsis").getUnclippedBoundsInRoot().top }
        touch("Frieren")
        val before = synopsis()
        compose.onNodeWithText("葬送のフリーレン").performScrollTo()
        val place = synopsis()
        assertTrue("la fiche a défilé", place < before)

        hold("Dungeon Meshi")
        compose.onNodeWithText("Aperçu").assertIsDisplayed()
        compose.onNodeWithText("Synopsis").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/tablet-preview.png")
        val list = MENU_WIDTH + (1280.dp - MENU_WIDTH) * 0.42f
        assertTrue("à droite de la liste", compose.onNodeWithText("Un épisode de plus").getUnclippedBoundsInRoot().left >= list)
        // Un autre appui long le remplace
        hold("Frieren")
        compose.onAllNodesWithText("Frieren").assertCountEquals(2)
        compose.onAllNodesWithText("Dungeon Meshi").assertCountEquals(1)
        // Un geste ne le ferme pas : il ne cache rien
        compose.onNodeWithText("Un épisode de plus").performClick()
        compose.onNodeWithText("Mettre en pause").performClick()
        compose.onNodeWithText("Confirmer").performClick()
        assertEquals(listOf("Frieren +1", "Frieren ${ListEdit.Status(ListStatus.PAUSED)}"), done)
        compose.onNodeWithText("Aperçu").assertIsDisplayed()

        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.onNodeWithText("Aperçu").assertDoesNotExist()
        assertEquals("la fiche là où on l'a laissée", place, synopsis())
        hold("Dungeon Meshi")
        compose.runOnUiThread { back.onBackPressed() }
        compose.onNodeWithText("Aperçu").assertDoesNotExist()
        assertEquals("retour ne ferme que l'aperçu", 1, opened)
        hold("Dungeon Meshi")
        touch("Dungeon Meshi")
        compose.onNodeWithText("Aperçu").assertDoesNotExist()
        assertEquals(2, opened)
    }

    /** Trop étroit pour deux volets : la feuille du bas, comme sur un téléphone. */
    @Test @Config(qualifiers = "fr-w934dp-h1493dp-port-xhdpi") fun previewInASheet() {
        var previewed by mutableStateOf<Int?>(null)
        show("tablet-sheet-none") {
            ListAndPage(false, null, list = { SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.NEXT_EPISODE, now, SeriesActions(onPreview = { previewed = it }), previewed = previewed) }) {}
        }
        compose.onNodeWithText("Frieren", useUnmergedTree = true).performTouchInput { longClick() }
        assertEquals(1, previewed)
        compose.onNodeWithText("Un épisode de plus").assertExists()
        compose.onNodeWithText("Aperçu").assertDoesNotExist()
    }

    /** La liste et la fiche attendent ensemble : Kai n'est que dans la fiche, puis revient dans la liste. */
    @Test @Config(qualifiers = "fr-w1280dp-h600dp-land-xhdpi") fun onlyOneKaiWaits() {
        var open by mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        show("tablet-waiting-none") { ListAndPage(open, 1, list = { KaiRefresh(true, false, {}, LocalTime.NOON, SPRING) { KaiLoading("Liste") } }) { KaiLoading("Fiche") } }
        // Au-dessus du texte : la place de Kai
        fun kai(text: String) = compose.onNodeWithText(text).captureToImage().toPixelMap().let { map -> (0 until map.width step 7).flatMap { x -> (96 until 280 step 7).map { y -> map[x, y] } }.toSet().size > 1 }
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/tablet-waiting.png")
        assertTrue(kai("Fiche"))
        assertFalse(kai("Liste"))
        open = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        assertTrue(kai("Liste"))
    }

    /** La rangée entière ouvre la fiche, mais pas un bouton grisé ni l'espace entre − et +. */
    @Test @Config(qualifiers = "fr-w411dp-h891dp-xhdpi") fun touchingARowAnywhereOpensThePage() {
        var opened = 0
        show("rows") { SeriesScreen(SeriesState(listOf(frieren.copy(progress = 0))), connected, SeriesSort.TITLE, now, SeriesActions(onDetails = { opened++ })) }
        val minus = compose.onNodeWithContentDescription("Retirer le dernier épisode vu : Frieren")
        minus.performTouchInput { click(center) }
        minus.performTouchInput { click(Offset(width * 1.3f, centerY)) }
        assertEquals(0, opened)
        val row = compose.onNodeWithText("Frieren")
        row.performTouchInput { click(Offset(8f, centerY)) }
        row.performTouchInput { click(Offset(centerX, 4f)) }
        assertEquals(2, opened)
    }

    /** L'affiche rejoint sa place dans la fiche, puis revient dans la liste. */
    @Test @Config(qualifiers = "fr-w411dp-h891dp-xhdpi") fun theCoverFliesToThePageAndBack() {
        val flight = CoverFlight()
        var opened by mutableStateOf<Int?>(null)
        var page by mutableStateOf<AnimePage?>(null)
        val cover = "https://example.test/cover.jpg"
        val listed = frieren.copy(cover = cover, color = "#5078e4")
        var list by mutableStateOf(listOf(listed, frieren.copy(id = 2, title = "Dungeon Meshi", cover = cover)))
        show("cover-flight") {
            ListAndPage(opened != null, opened, flight, list = { SeriesScreen(SeriesState(list), connected, SeriesSort.NEXT_EPISODE, now, SeriesActions()) }) {
                AnimeScreen(AnimePageState(1, page), null, false, null, now, "En cours", EntryLinks(), AnimeActions())
            }
        }
        compose.mainClock.autoAdvance = false
        // Image par image : l'horloge des tests ne mesure rien entre deux
        fun wait(time: Int) = repeat(time / 16) {
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
        }
        fun fly(fromPage: Boolean) {
            compose.runOnIdle {
                flight.depart(1, fromPage)
                opened = if (fromPage) null else 1
            }
            wait(200)
            assertEquals(!fromPage, flight.flying?.toPage)
            assertTrue("${flight.progress}", flight.progress > 0f && flight.progress < 1f)
        }
        fly(fromPage = false)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/cover-flight-midway.png")
        // Lue avant l'atterrissage : elle l'attend
        page = frierenPage
        wait(32)
        compose.onNodeWithText("Synopsis").assertDoesNotExist()
        page = null
        wait(500)
        assertNull(flight.flying)
        // Fiche encore en route : l'affiche de la liste est déjà à sa place
        compose.onNodeWithText("Chargement", substring = true).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/cover-flight-loading.png")
        page = frierenPage.copy(cover = "https://example.test/large.jpg")
        wait(100)
        // En fondu, par-dessus la fiche en attente
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/cover-flight-fade.png")
        wait(300)
        compose.onNodeWithText("Chargement", substring = true).assertDoesNotExist()
        fly(fromPage = true)
        wait(500)
        assertNull(flight.flying)
        // Deux affiches de la même série : on ne sait pas laquelle a été touchée
        list = listOf(listed, listed.copy(id = 1, title = "Frieren bis"))
        wait(100)
        compose.runOnIdle { flight.depart(1, fromPage = false) }
        assertNull(flight.flying)
    }

    @Test @Config(qualifiers = "fr-w1493dp-h934dp-land-xhdpi") fun pageBesideTheList() = listAndPage("tablet-panes", beside = true)

    @Test @Config(qualifiers = "fr-w934dp-h1493dp-port-xhdpi") fun pageInsteadOfTheList() = listAndPage("tablet-page", beside = false)

    @Test @Config(qualifiers = "fr-w1493dp-h934dp-land-xhdpi") fun connectOnATablet() {
        show("tablet-connect") { ConnectScreen {} }
        compose.onNodeWithText("Connecter AniList").assertWidthIsEqualTo(480.dp)
    }

    /** Les mots des autres langues sont plus longs : seuls les titres d'animes ont le droit d'être coupés. */
    @Test @Config(qualifiers = "en-w411dp-h1100dp-xhdpi") fun everyLanguageFits() {
        val title = "Tensei Shitara Slime Datta Ken 4th Season"
        val series = SeriesState(
            listOf(frieren, frieren.copy(id = 2, title = title, progress = 1180, episodes = null, next = NextEpisode(1181, now + 98 * 86_400_000L), airing = AiringStatus.RELEASING, links = frieren.links.take(1))),
            ScoreFormat.POINT_10,
        )
        val activity = Activity(
            listOf(seen("Kill Blue", 2)),
            listOf(Review(seen("Frieren", 5), Doubt.ENTRY, EntryAnswer(Platform.CRUNCHYROLL, "Frieren", null, 5, null, listOf(catalog)))),
            listOf(seen("Ranma", 3, sync = ListSync(2, SyncResult.SAVED, 3, "Ranma 1/2")).copy(mal = ListSync(2, SyncResult.NOT_LISTED, 3))),
        )
        val stats = ProfileStats(258, 940, 54.0, ScoreFormat.POINT_10, 76.2, statuses = ListStatus.entries.associateWith { 12 }, formats = listOf(Tally("TV_SHORT", 190), Tally("MOVIE", 30)), genres = listOf(Tally("Sci-Fi", 120), Tally("Psychological", 9)))
        val accounts = listOf(profileOf(connected, ProfileState(Profile("Exemple", null, "https://anilist.co/user/Exemple", stats))), profileOf(connected, service = Tracker.MAL))
        val releases = listOf(Release(1, 1, 5, at(21, 9)), Release(3, 2, 9, at(26, 23, 30)))
        @Composable fun Screen(section: Section) = when (section) {
            Section.WATCHING -> SeriesScreen(series, connected, SeriesSort.NEXT_EPISODE, now, SeriesActions(), links = EntryLinks(mal = true))
            Section.ACTIVITY -> ActivityScreen(activity, emptyMap(), AnnouncedState(), { false }, connected, ActivityActions(), SeriesState(toRate = listOf(ToRate(3588, "Soul Eater")), canRate = true))
            Section.SEARCH -> SearchScreen(SearchState(filters = SearchFilters(setOf("Drama"), 2023, AnimeSeason.FALL, "TV", AiringStatus.NOT_YET_RELEASED, SearchSort.SCORE)), 2026, SearchActions())
            Section.AGENDA -> ScheduleScreen(week, releases.byDay(week, series.series.orEmpty(), Delays(), zone), sunday, false, AnnouncedState(), Platform.entries.toSet(), connected, ScheduleActions())
            Section.PROFILE -> ProfileScreen(accounts, emptyList(), listOf(600), sunday, zone)
            Section.SETTINGS -> SettingsScreen(Settings(), granted, emptyList(), accounts, SettingsActions(), from = "SyncKai")
        }
        var language by mutableStateOf("en")
        var shown by mutableStateOf(Section.WATCHING)
        val base = ApplicationProvider.getApplicationContext<android.content.Context>()
        compose.setContent {
            val configuration = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
            CompositionLocalProvider(LocalConfiguration provides configuration, LocalContext provides base.createConfigurationContext(configuration)) {
                SyncKaiTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        CompositionLocalProvider(LocalOpenSettings provides {}) { key(language, shown) { Column { Box(Modifier.weight(1f)) { Screen(shown) }; SectionBar(shown) {} } } }
                    }
                }
            }
        }
        val cut = mutableListOf<String>()
        for (tag in listOf("en", "fr", "de", "es", "es-419", "it", "pt-BR", "ja", "pl")) for (screen in Section.entries) {
            language = tag
            shown = screen
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/language-$tag-${screen.name.lowercase()}.png")
            for (node in compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()) {
                val layout = mutableListOf<TextLayoutResult>().also { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.singleOrNull() ?: continue
                if (title !in layout.layoutInput.text.text && (0 until layout.lineCount).any(layout::isLineEllipsized)) cut += "$tag $screen : ${layout.layoutInput.text}"
            }
        }
        assertEquals("textes coupés", "", cut.joinToString("\n"))
    }

    /** MyAnimeList seul : la fiche dit où en est sa liste, ou propose l'ajout, sauf si elle n'a pas pu être lue. */
    @Test fun animeWithMalAlone() {
        val listed = frierenPage.copy(listed = ListEntry(ListStatus.COMPLETED, 28, 0, 8.0), myScore = 8.0)
        var page by mutableStateOf(listed)
        var added = 0
        show("anime-mal") { AnimeScreen(AnimePageState(1, page), null, false, null, now, "Activité", EntryLinks(mal = true, aniList = false), AnimeActions(onAdd = { added++ })) }
        compose.onNodeWithText("Ta liste").assertExists()
        compose.onNodeWithContentDescription("Ajouter Sousou no Frieren à À regarder").assertDoesNotExist()
        page = frierenPage
        compose.onNodeWithContentDescription("Ajouter Sousou no Frieren à À regarder").performScrollTo().performClick()
        assertEquals(1, added)
        page = frierenPage.copy(canList = false)
        compose.onNodeWithContentDescription("Ajouter Sousou no Frieren à À regarder").assertDoesNotExist()
    }

    private val frierenPage = AnimePage(
        1, "Sousou no Frieren", "Frieren: Beyond Journey's End", color = "#5078e4", format = "TV", season = AnimeSeason.FALL, year = 2023, episodes = 28, minutes = 24, score = 91, studio = "MADHOUSE",
        genres = listOf("Adventure", "Drama", "Fantasy"), synopsis = "The adventure is over but life goes on for an elf mage just beginning to learn what living is all about. ".repeat(5), airing = AiringStatus.FINISHED,
        links = frieren.links, malId = 52991,
    )
    private val frierenDetails = AnimeDetails(
        native = "葬送のフリーレン", otherTitles = listOf("Frieren at the Funeral"), source = "MANGA", start = PartialDate(2023, 9, 29), end = PartialDate(2024, 3, 22), popularity = 412_345, favourites = 48_210,
        rankings = listOf(Ranking(1, false), Ranking(2, true, AnimeSeason.FALL, 2023)), tags = List(12) { AnimeTag("Tag $it", 96 - it) },
        characters = listOf(AnimeCharacter("Frieren", null, true, "Atsumi Tanezaki"), AnimeCharacter("Himmel", null, false, "Nobuhiko Okamoto"), AnimeCharacter("Fern", null, true, null), AnimeCharacter("Stark", null, true, null), AnimeCharacter("Eisen", null, false, null)),
        staff = listOf(StaffMember("Keiichirou Saitou", "Director"), StaffMember("Kanehito Yamada", "Original Creator (manga)")), scores = (1..10).associateWith { it * it * 100 },
        trailer = "https://www.youtube.com/watch?v=x", related = listOf(RelatedAnime(182255, "Sousou no Frieren 2nd Season", null, Relation.SEQUEL)),
        mean = 89, statuses = mapOf(ListStatus.CURRENT to 41_200, ListStatus.COMPLETED to 310_000, ListStatus.PLANNING to 61_000), reviews = listOf(MediaReview(3, "Membre 4", "A quiet and moving journey.", 95)), producers = listOf(PersonLink(PersonKind.STUDIO, 17, "Aniplex")),
    )

    @Test @Config(qualifiers = "fr-w411dp-h1600dp-xhdpi") fun animePageOfALongRun() {
        val staff = List(6) { StaffMember("Accessoiriste $it", "Prop Design") } + StaffMember("Kounosuke Uda", "Director (eps 1-278)")
        val page = frierenPage.copy(airing = AiringStatus.RELEASING, details = AnimeDetails(start = PartialDate(1999, 10, 20), staff = staff))
        show("anime-long-run") { AnimeScreen(AnimePageState(1, page), null, false, null, now, "Hotaru no Yomeiri 2nd Season", EntryLinks(), AnimeActions()) }
        listOf("Depuis le 20 oct. 1999", "Réalisation (eps 1-278)", "Accessoiriste 3").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("Accessoiriste 5", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Voir tout").performScrollTo().performClick()
        compose.onNodeWithText("Accessoiriste 5", useUnmergedTree = true).assertExists()
    }

    @Test @Config(qualifiers = "fr-w411dp-h2600dp-xhdpi") fun denseAnimePage() {
        val opened = mutableListOf<Any>()
        show("anime-dense") { AnimeScreen(AnimePageState(1, frierenPage.copy(details = frierenDetails)), null, false, null, now, "Agenda", EntryLinks(), AnimeActions(onOpen = opened::add, onAnime = opened::add)) }
        listOf("29 sept. 2023 – 22 mars 2024", "Dans les listes", "Œuvre d'origine : manga", "N° 1 des mieux notés · de tous les temps", "N° 2 des plus populaires · Automne 2023", "Voix : Atsumi Tanezaki", "Réalisation", "Auteur (manga)", "葬送のフリーレン", "Moyenne brute", "A quiet and moving journey.", "Aniplex").forEach { compose.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        compose.onNodeWithText("Tag 11", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Voir tout").performScrollTo().performClick()
        compose.onNodeWithText("Tag 11", substring = true).assertExists()
        compose.onNodeWithText("Sousou no Frieren 2nd Season").performScrollTo().performClick()
        compose.onNodeWithText("Bande-annonce").performScrollTo().performClick()
        assertEquals(listOf<Any>(182255, "https://www.youtube.com/watch?v=x"), opened)
    }

    /** Longue fiche d'une série en cours : toutes les parties y sont. */
    private val longPage = frierenPage.copy(
        listed = ListEntry(ListStatus.CURRENT, 5),
        details = frierenDetails.copy(
            characters = List(8) { AnimeCharacter("Personne $it", null, it < 2, null) },
            related = List(5) { RelatedAnime(10 + it, "Suite $it", null, Relation.SEQUEL) },
        ),
    )
    private val foldedTitle = hasText("Sousou no Frieren") and hasClickAction()
    private val barTop = 60.dp

    /** L'en-tête passé, le titre reste en haut et ouvre le sommaire. Les boutons de la liste passent en bas, jamais en double à l'écran. */
    @Test @Config(qualifiers = "fr-w411dp-h700dp-xhdpi") fun theHeadingFolds() {
        val done = mutableListOf<Any>()
        var series by mutableStateOf(frieren)
        lateinit var back: OnBackPressedDispatcher
        show("anime-unfolded") {
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            AnimeScreen(AnimePageState(1, longPage), series, false, null, now, "En cours", EntryLinks(), AnimeActions(onBack = { done += "retour" }, onOpen = done::add, onEdit = { _, edit -> done += edit }))
        }
        val plus = "Marquer l'épisode suivant comme vu : Frieren"
        val watch = "Regarder l'ép. 6 · Crunchyroll"
        compose.onNode(foldedTitle).assertDoesNotExist()
        compose.onAllNodesWithContentDescription(plus).assertCountEquals(1)
        compose.onNodeWithText("Équipe").performScrollTo()
        compose.onNode(foldedTitle).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-folded.png")
        compose.onNodeWithText("5 / 28").assertIsDisplayed()
        compose.onNodeWithContentDescription(watch).performClick()
        compose.onAllNodesWithContentDescription(plus).onLast().performClick()
        assertEquals(listOf<Any>("https://www.crunchyroll.com/series/x", ListEdit.Step(1)), done)

        fun cell(name: String) = compose.onNode(hasText(name) and isSelectable())
        val names = listOf("Ta liste", "Où regarder", "Synopsis", "Tags", "Personnages", "Animes liés", "Équipe", "Notes", "Critiques", "Informations")
        compose.onNode(foldedTitle).performClick()
        names.forEach { cell(it).assertIsDisplayed() }
        compose.onAllNodes(isSelectable()).assertCountEquals(names.size)
        // Ni le sommaire ni la fiche ne défilent de côté
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)).assertCountEquals(0)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-contents.png")
        cell("Personnages").performClick()
        compose.onAllNodes(isSelectable()).assertCountEquals(0)
        compose.onNode(foldedTitle).assert(hasText("Personnages"))
        val top = compose.onNode(hasText("Personnages") and !hasClickAction()).getUnclippedBoundsInRoot().top
        assertTrue("juste sous la barre : $top", top >= barTop && top < barTop + 48.dp)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-characters.png")

        // Une des dernières parties : nommée, même si elle ne remonte pas jusqu'à la barre
        compose.onNode(foldedTitle).performClick()
        cell("Personnages").assertIsSelected()
        cell("Critiques").performClick()
        compose.onNode(foldedTitle).assert(hasText("Critiques"))

        // Retour, ou un appui à côté, ne ferme que le sommaire
        compose.onNode(foldedTitle).performClick()
        compose.runOnIdle { back.onBackPressed() }
        compose.onAllNodes(isSelectable()).assertCountEquals(0)
        compose.onNode(foldedTitle).performClick()
        compose.onNodeWithContentDescription("Fermer le sommaire").performTouchInput { click(Offset(centerX, height - 8f)) }
        compose.onAllNodes(isSelectable()).assertCountEquals(0)
        assertEquals(2, done.size)
        compose.onAllNodesWithContentDescription("Retour à En cours").onLast().performClick()
        assertEquals("retour", done.last())

        // Dernier épisode vu : ni « + », ni épisode à regarder
        series = frieren.copy(progress = 28)
        compose.onNodeWithText("28 / 28").assertIsDisplayed()
        compose.onAllNodesWithContentDescription(plus).onLast().assertIsNotEnabled()
        compose.onNodeWithText("Regarder l'ép.", substring = true).assertDoesNotExist()

        // Remontée : la page reprend ses boutons
        compose.onNodeWithText("MADHOUSE").performScrollTo()
        compose.onNode(foldedTitle).assertDoesNotExist()
        compose.onAllNodesWithContentDescription(plus).assertCountEquals(1)
    }

    /** Pas dans la liste : l'ajout suit au pouce, une fois celui de la page passé. */
    @Test @Config(qualifiers = "fr-w411dp-h700dp-xhdpi") fun addingFromTheThumbBar() {
        var added = 0
        show("anime-unfolded-add") { AnimeScreen(AnimePageState(1, longPage.copy(listed = null)), null, false, null, now, null, EntryLinks(), AnimeActions(onAdd = { added++ })) }
        val add = "Ajouter Sousou no Frieren à À regarder"
        compose.onAllNodesWithContentDescription(add).assertCountEquals(1)
        compose.onNodeWithText("Équipe").performScrollTo()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-folded-add.png")
        compose.onAllNodesWithContentDescription(add).assertCountEquals(2)
        compose.onAllNodesWithContentDescription(add).onLast().performClick()
        assertEquals(1, added)
        // À côté de la liste, la barre ferme la fiche
        compose.onAllNodesWithContentDescription("Fermer").assertCountEquals(2)
        compose.onAllNodesWithContentDescription("Fermer").onLast().assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-w411dp-h700dp-xhdpi") fun theFoldedPageSurvivesARotation() {
        val tester = StateRestorationTester(compose)
        tester.setContent { SyncKaiTheme { AnimeScreen(AnimePageState(1, longPage), frieren, false, null, now, "En cours", EntryLinks(), AnimeActions()) } }
        compose.onNodeWithText("Équipe").performScrollTo()
        fun place() = compose.onNodeWithText("Synopsis").getUnclippedBoundsInRoot().top
        val before = place()
        compose.onNode(foldedTitle).performClick()
        tester.emulateSavedInstanceStateRestore()
        compose.onNode(hasText("Personnages") and isSelectable()).assertIsDisplayed()
        compose.onNodeWithContentDescription("Fermer le sommaire").performTouchInput { click(Offset(centerX, height - 8f)) }
        assertEquals(before, place())
        compose.onNodeWithText("5 / 28").assertIsDisplayed()
    }

    /** Six personnages sur trois colonnes, puis tous ; plus de colonnes quand la place le permet. */
    @Test @Config(qualifiers = "fr-w411dp-h3200dp-xhdpi") fun charactersInAGrid() {
        show("anime-grid") { AnimeScreen(AnimePageState(1, longPage), frieren, false, null, now, "En cours", EntryLinks(), AnimeActions()) }
        fun top(number: Int) = compose.onNodeWithText("Personne $number", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertEquals(top(0).value, top(2).value, 1f)
        assertTrue(top(3) > top(2) + 1.dp)
        compose.onNodeWithText("Personne 6", useUnmergedTree = true).assertDoesNotExist()
        // Celui des tags d'abord. Cinq animes liés tiennent sans bouton
        compose.onAllNodesWithText("Voir tout").assertCountEquals(2)
        compose.onAllNodesWithText("Voir tout").onLast().performClick()
        compose.onNodeWithText("Personne 7", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Suite 4").assertExists()
    }

    @Test @Config(qualifiers = "fr-w934dp-h3200dp-port-xhdpi") fun moreColumnsOnATablet() {
        show("tablet-anime-grid") { AnimeScreen(AnimePageState(1, longPage), frieren, false, null, now, "En cours", EntryLinks(), AnimeActions()) }
        fun top(number: Int) = compose.onNodeWithText("Personne $number", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertEquals(top(0).value, top(4).value, 1f)
        compose.onNodeWithText("Personne 7", useUnmergedTree = true).assertIsDisplayed()
    }

    /** Ce que la liste sait déjà s'affiche sans attendre, et reste là si la lecture échoue. */
    @Test @Config(qualifiers = "fr-w411dp-h891dp-xhdpi") fun thePageOpensWithWhatTheListKnows() {
        var state by mutableStateOf(AnimePageState(1))
        show("anime-instant") { AnimeScreen(state, frieren.copy(title = "Sousou no Frieren", progress = 7, episodes = 28, score = 80.0), false, null, now, "En cours", EntryLinks(), AnimeActions(), format = ScoreFormat.POINT_100) }
        fun top() = compose.onNodeWithText("Sousou no Frieren").getUnclippedBoundsInRoot().top
        listOf("Sousou no Frieren", "En cours · Ép. 7 / 28", "Ta note · 8 / 10", "Chargement de la fiche…").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        val before = top()
        state = AnimePageState(1, failed = true)
        listOf("Sousou no Frieren", "Réessayer").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Chargement de la fiche…").assertDoesNotExist()
        state = AnimePageState(1, frierenPage)
        compose.onNodeWithText("Synopsis").assertExists()
        assertEquals("le titre ne bouge pas", before, top())
    }

    /** Traduire ne déplace pas la suite de la fiche ; lire le profil ne fait pas descendre ce qui suit la carte. */
    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun waitingMovesNothing() {
        var step by mutableStateOf<TranslationStep?>(null)
        var profile by mutableStateOf(ProfileState(loading = true))
        show("waiting-in-place") {
            Column {
                Synopsis(R.string.page_synopsis, "The adventure is over.", step?.let { SynopsisTranslation("anime/1", "fr", it) }, { _, _ -> }) {}
                AccountCard(ServiceProfile(Tracker.ANILIST, connected, profile, ProfileActions()), signOut = false)
                Text("La suite")
            }
        }
        fun top(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top
        val source = top("Source : AniList, en anglais")
        val rest = top("La suite")
        listOf(TranslationStep.DOWNLOADING, TranslationStep.TRANSLATING).forEach {
            step = it
            compose.waitForIdle()
            assertEquals("$it", source, top("Source : AniList, en anglais"))
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/waiting-in-place-translating.png")
        profile = ProfileState(Profile("Exemple", null, "https://anilist.co/user/Exemple", ProfileStats()))
        compose.waitForIdle()
        assertEquals("le profil", rest, top("La suite"))
    }

    /** Une réponse rapide n'a pas le temps de montrer Kai. */
    @Test fun kaiWaitsBeforeShowingUp() {
        compose.mainClock.autoAdvance = false
        show("kai-late-none") { KaiLoading("Chargement") }
        fun colours(): Int = compose.onRoot().captureToImage().toPixelMap().let { map -> (0 until map.width step 7).flatMap { x -> (0 until map.height step 7).map { y -> map[x, y] } }.toSet().size }
        compose.mainClock.advanceTimeBy(150)
        assertEquals("rien à 0,15 s", 1, colours())
        compose.mainClock.advanceTimeBy(350)
        assertTrue("Kai à 0,5 s", colours() > 1)
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun translatingTheSynopsis() {
        var translation by mutableStateOf<SynopsisTranslation?>(null)
        val asked = mutableListOf<Boolean>()
        fun at(step: TranslationStep, text: String? = null) { translation = SynopsisTranslation("anime/1", "fr", step, text) }
        val actions = AnimeActions(onTranslate = { _, accepted -> asked += accepted }, onKeepOriginal = { translation = null })
        show("anime-to-translate") { AnimeScreen(AnimePageState(1, frierenPage), null, false, null, now, "Agenda", EntryLinks(), actions, translation) }
        compose.onNodeWithText("Traduire avec Google").performScrollTo().performClick()
        at(TranslationStep.ASKING)
        compose.onNodeWithText("Annuler").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-translate-ask.png")
        compose.onNodeWithText("Télécharger et traduire").performClick()
        compose.onNodeWithText("Annuler").performScrollTo().performClick()
        compose.onNodeWithText("Traduire avec Google").assertExists()
        at(TranslationStep.FAILED)
        compose.onNodeWithText("Réessayer").performScrollTo().performClick()
        assertEquals(listOf(false, true, false), asked)
        at(TranslationStep.DONE, "L'aventure est terminée, mais la vie continue.")
        compose.onNodeWithText("L'aventure est terminée, mais la vie continue.").assertExists()
        compose.onNodeWithText("Lire la suite").assertDoesNotExist()
        compose.onNodeWithText("Source : AniList · Traduit par Google Traduction").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-translated.png")
        compose.onNodeWithText("Voir l'original").performScrollTo().performClick()
        compose.onNodeWithText("Source : AniList, en anglais").assertExists()
        compose.onNodeWithText("Voir la traduction").assertExists()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun openingThePictures() {
        var page by mutableStateOf(frierenPage)
        show("anime-pictures") { AnimeScreen(AnimePageState(1, page), null, false, null, now, "Agenda", EntryLinks(), AnimeActions()) }
        compose.onNodeWithContentDescription("Voir la bannière : Sousou no Frieren").assertDoesNotExist()
        page = frierenPage.copy(cover = "https://example.test/cover.jpg", banner = "https://example.test/banner.jpg")
        listOf("Voir l'image : Sousou no Frieren", "Voir la bannière : Sousou no Frieren").forEach {
            compose.onNodeWithContentDescription(it).performClick()
            compose.onNode(isDialog()).assertIsDisplayed()
            compose.onNodeWithContentDescription("Fermer").performClick()
            compose.onNode(isDialog()).assertDoesNotExist()
        }
        // L'affiche dépasse sur la bannière : son haut ouvre l'affiche, et un appui la referme
        compose.onNodeWithContentDescription("Voir l'image : Sousou no Frieren").performTouchInput { click(Offset(centerX, 4f)) }
        compose.onNodeWithContentDescription("Sousou no Frieren").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun animePage() {
        var state by mutableStateOf(AnimePageState(1))
        var series by mutableStateOf<Series?>(null)
        val done = mutableListOf<String>()
        val actions = AnimeActions(
            onBack = { done += "retour" }, onRetry = { done += "relire" }, onAdd = { done += "ajouter" }, onEdit = { _, edit -> done += "$edit" },
            onOrder = { done += "ordre" }, onSimilar = { done += "esprit" }, onOpen = done::add, onComment = { done += "commenter ${it.id}" }, onEditEntry = { done += "modifier ${it.id}" },
        )
        show("anime-loading") { AnimeScreen(state, series, false, null, now, "Agenda", EntryLinks(mal = true, malFirst = true), actions) }
        compose.onNodeWithText("Chargement de la fiche…").assertIsDisplayed()
        state = AnimePageState(1, failed = true)
        compose.onNodeWithText("Réessayer").performClick()
        state = AnimePageState(1, frierenPage)
        listOf("Sousou no Frieren", "Frieren: Beyond Journey's End", "Automne 2023", "MADHOUSE", "Aventure").forEach { compose.onNodeWithText(it, substring = true).assertIsDisplayed() }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-page.png")
        compose.onNodeWithContentDescription("Ajouter Sousou no Frieren à À regarder").performClick()
        compose.onNodeWithText("Lire la suite").performScrollTo().performClick()
        compose.onNodeWithText("Réduire").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Crunchyroll").performScrollTo().performClick()
        compose.onNodeWithText("Ordre de visionnage").performScrollTo().performClick()
        compose.onNodeWithText("Dans le même esprit").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Ouvrir Sousou no Frieren sur MyAnimeList").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Retour à Agenda").performScrollTo().performClick()
        assertEquals(listOf("relire", "ajouter", "https://www.crunchyroll.com/series/x", "ordre", "esprit", "https://myanimelist.net/anime/52991", "retour"), done)
        // Terminée : la liste le dit, sans rien proposer
        state = AnimePageState(1, frierenPage.copy(listed = ListEntry(ListStatus.COMPLETED, 28)))
        compose.onNodeWithText("Ép. 28 / 28").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ajouter Sousou no Frieren à À regarder").assertDoesNotExist()
        compose.onNodeWithText("Ajouter un commentaire").performScrollTo().performClick()
        assertEquals("commenter 1", done.last())
        // En cours : − et + comme dans « Mes séries »
        series = frieren
        state = AnimePageState(1, frierenPage.copy(listed = ListEntry(ListStatus.CURRENT, 5), comment = "Le meilleur départ de l'année."))
        compose.onNodeWithText("Le meilleur départ de l'année.").assertExists()
        compose.onNodeWithText("Modifier le commentaire").assertExists()
        compose.onNodeWithText("Modifier").performClick()
        assertEquals("modifier 1", done.last())
        compose.onNodeWithContentDescription("Marquer l'épisode suivant comme vu : Frieren").performClick()
        assertEquals("${ListEdit.Step(1)}", done.last())
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/anime-page-watching.png")
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun editingTheEntry() {
        val before = OwnEntry(ListStatus.CURRENT, 26, score = 8.5, started = PartialDate(2026, 12, 1))
        var form by mutableStateOf(SeriesForm(frieren, before, 28, onAniList = true, lists = listOf("S Masterpiece (9.5-10)", "A Great (8.5-9)", "Upcoming")))
        var notice by mutableStateOf<SeriesNotice?>(null)
        val done = mutableListOf<String>()
        val actions = EntryFormActions({ form = form.copy(after = it) }, { done += "enregistrer" }, { done += "retirer" }, { done += "fermer" })
        show("entry-form") { Surface { EntryForm(form, notice, LocalDate.of(2026, 12, 27), actions) } }
        compose.onNodeWithText("Enregistrer").assertIsNotEnabled()
        compose.onNodeWithText("8,5 / 10").assertIsDisplayed()
        repeat(2) { compose.onNodeWithContentDescription("Un de plus : Épisodes").performClick() }
        assertEquals("le dernier épisode termine", before.copy(status = ListStatus.COMPLETED, progress = 28), form.after)
        compose.onNodeWithContentDescription("Un de plus : Épisodes").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Épisodes").performTextReplacement("12")
        assertEquals(before.copy(progress = 12), form.after)
        compose.onNodeWithContentDescription("Épisodes").performTextReplacement("99")
        assertEquals("au-delà du dernier", 12, form.after.progress)
        compose.onNodeWithText("Upcoming").performScrollTo().performClick()
        compose.onNodeWithText("A Great (8.5-9)").performClick()
        compose.onNodeWithText("Upcoming").performClick()
        assertEquals(setOf("A Great (8.5-9)"), form.after.lists)
        compose.onNodeWithText("A Great (8.5-9)").performClick()
        compose.onNodeWithText("En pause").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Effacer : Date de début").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Date de fin, Choisir une date").performScrollTo().performClick()
        compose.onNodeWithText("Confirmer").performClick()
        assertEquals(before.copy(status = ListStatus.PAUSED, progress = 12, started = null, finished = PartialDate(2026, 12, 27)), form.after)
        notice = SeriesNotice("Frieren", SeriesNotice.Result.FAILED)
        compose.onNodeWithText("Frieren n'a pas pu être modifiée. Réessaie.").assertExists()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/entry-form-changed.png")
        compose.onNodeWithText("Enregistrer").performScrollTo().performClick()
        compose.onNodeWithText("Annuler").performScrollTo().performClick()
        compose.onNodeWithText("Retirer de la liste").performScrollTo().performClick()
        compose.onNodeWithText("Retirer").performClick()
        assertEquals(listOf("enregistrer", "fermer", "retirer"), done)
    }

    @Test fun theBubbleSlides() {
        var chosen by mutableIntStateOf(0)
        compose.mainClock.autoAdvance = false
        show("bubble-start") { Box(Modifier.padding(16.dp)) { Segmented(listOf("SyncKai", "Abonnements", "Global"), chosen) { chosen = it } } }
        compose.onNodeWithText("Global").performClick()
        compose.mainClock.advanceTimeBy(120)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bubble-moving.png")
        compose.mainClock.advanceTimeBy(600)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bubble-end.png")
        assertEquals(2, chosen)
    }

    @Test fun theTabsStayInPlace() {
        var lists by mutableStateOf(false)
        val tabs = @Composable { WatchingTabs(lists) { lists = it } }
        show("watching-tabs") {
            if (lists) ListsScreen(ListsState(emptyList()), {}) { tabs() } else SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.TITLE, now, SeriesActions(), tabs = tabs)
        }
        val before = compose.onNodeWithText("Mes listes").fetchSemanticsNode().positionInRoot.y
        compose.onNodeWithText("Mes listes").performClick()
        compose.waitForIdle()
        assertEquals(before, compose.onNodeWithText("Mes listes").fetchSemanticsNode().positionInRoot.y, 0f)
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun browsingMyLists() {
        val animes = listOf(ListAnime(1, "Sousou no Frieren", null, 28, 28, 10.0), ListAnime(2, "Dungeon Meshi", null, 5, 24, 9.5))
        val lists = listOf(AnimeList(name = "S Masterpiece (9.5-10)", animes = animes), AnimeList(name = "E Avoid (0-2.5)"), AnimeList(ListStatus.PLANNING, animes = listOf(ListAnime(3, "Fool Night"))))
        var state by mutableStateOf(ListsState(loading = true))
        val opened = mutableListOf<Int>()
        var tab = true
        show("lists-loading") { ListsScreen(state, opened::add) { WatchingTabs(true) { tab = it } } }
        compose.onNodeWithText("Chargement de tes listes…").assertIsDisplayed()
        state = ListsState(lists)
        compose.onNodeWithText("9,5 / 10").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/lists.png")
        compose.onNodeWithContentDescription("Chercher dans cette liste").performTextInput("meshi")
        compose.onNodeWithText("Sousou no Frieren").assertDoesNotExist()
        compose.onNodeWithText("Dungeon Meshi").performClick()
        compose.onNodeWithContentDescription("Chercher dans cette liste").performTextInput(" x")
        compose.onNodeWithText("Aucun titre ne correspond dans cette liste.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Effacer").performClick()
        compose.onNodeWithText("Sousou no Frieren").assertIsDisplayed()
        compose.onNodeWithText("E Avoid (0-2.5) · 0").performClick()
        compose.onNodeWithText("Aucun anime dans cette liste.").assertIsDisplayed()
        compose.onNodeWithText("À regarder · 1").performClick()
        compose.onNodeWithText("Fool Night").performClick()
        assertEquals(listOf(2, 3), opened)
        compose.onNodeWithText("Mes séries").performClick()
        assertEquals(false, tab)
        state = ListsState(lists.take(2) + AnimeList(ListStatus.CURRENT, animes = listOf(ListAnime(4, "One Piece"))))
        compose.onNodeWithText("One Piece").assertIsDisplayed()
        state = ListsState(emptyList())
        compose.onNodeWithText("Tes listes sont encore vides.").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun theAniListAccount() {
        var state by mutableStateOf(ChoicesState(AccountChoices(mapOf(ListStatus.CURRENT to false, ListStatus.PLANNING to true), NoticeGroup.entries.flatMap { it.types }.associateWith { it != "THREAD_LIKE" && it != "ACTIVITY_LIKE" && it != "ACTIVITY_REPLY_LIKE" && it != "THREAD_COMMENT_LIKE" }, false)))
        var opened = 0
        val actions = ChoicesActions({ opened++ }, { change -> state = ChoicesState(change(state.choices!!), undo = state.choices) }) { state = ChoicesState(state.undo) }
        show("account-home") { SettingsScreen(Settings(), granted, emptyList(), listOf(profileOf(connected), profileOf(Account(), service = Tracker.MAL)), SettingsActions(choices = actions), choices = state) }
        compose.onNodeWithText("Comptes").performClick()
        compose.onNodeWithText("Activité, cloche et messages").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/account-choices.png")
        assertEquals(1, opened)
        compose.onNodeWithText("Tes épisodes vus sont publiés, ta liste se met à jour.").assertIsDisplayed()
        compose.onNodeWithText("En cours").performClick()
        compose.onNodeWithText("Tes épisodes vus restent discrets, ta liste se met à jour.").assertIsDisplayed()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText("Annuler").assertDoesNotExist()
        compose.onNodeWithText("J'aime").performClick()
        assertTrue(state.choices!!.rings(NoticeGroup.LIKES))
        compose.onNodeWithText("Mes abonnements").performClick()
        assertTrue(state.choices!!.followedOnly)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/account-saved.png")
        state = ChoicesState(state.choices, refused = true)
        compose.onNodeWithText("AniList n'a pas enregistré ce choix. Réessaie.").assertIsDisplayed()
        state = ChoicesState(failed = true)
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(2, opened)
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun theLanguageOfTitles() {
        var settings by mutableStateOf(Settings())
        show("titles-home") { SettingsScreen(settings, granted, emptyList(), emptyList(), SettingsActions(onChange = { settings = it(settings) })) }
        compose.onNodeWithText("Affichage").performClick()
        compose.onNodeWithText("Anglais").performScrollTo().performClick()
        assertEquals(TitleLanguage.ENGLISH, settings.titles)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/titles.png")
    }

    @Test fun updatingFromTheApp() {
        val pressed = mutableListOf<String>()
        var step by mutableStateOf(UpdateStep.NEW)
        show("update") {
            Column {
                Box(Modifier.weight(1f)) { SettingsScreen(Settings(), granted, emptyList(), emptyList(), SettingsActions(onUpdate = { pressed += step.name }), update = step) }
                UpdateBar(step, { pressed += "bar $step" }) { pressed += "later" }
            }
        }
        compose.onNodeWithText("Mettre à jour").performClick()
        compose.onNodeWithContentDescription("Plus tard").performClick()
        compose.onNodeWithText("Aide & à propos", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Mettre SyncKai à jour").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/update-help.png")
        step = UpdateStep.DOWNLOADING
        // Dans la page et dans le bandeau, sans rien à appuyer
        compose.onAllNodesWithText("La nouvelle version se télécharge…").assertCountEquals(2)
        step = UpdateStep.FAILED
        compose.onAllNodesWithText("Réessayer").assertCountEquals(2)
        step = UpdateStep.READY
        compose.onAllNodesWithText("Installer")[0].performClick()
        compose.onAllNodesWithText("Installer")[1].performClick()
        assertEquals(listOf("bar NEW", "later", "NEW", "READY", "bar READY"), pressed)
    }

    /** Un profil en notes entières, puis en trois visages : ce qui est montré est ce qui s'enregistre. */
    @Test fun scoresInTheFormatOfTheProfile() {
        var format by mutableStateOf(ScoreFormat.POINT_10)
        val rated = mutableListOf<Double>()
        compose.setContent { SyncKaiTheme { Column { RateCard(ToRate(1, "Frieren"), format, true, {}) { rated += it } } } }
        fun rate(halves: Float) {
            compose.onNodeWithContentDescription("Noter Frieren").performSemanticsAction(SemanticsActions.SetProgress) { it(halves) }
            compose.onNodeWithText("Enregistrer la note").performClick()
        }
        rate(17f)
        rate(17f)
        format = ScoreFormat.POINT_3
        rate(12f)
        rate(12f)
        assertEquals("à la note suivante, dans le sens du geste", listOf(9.0, 8.0, 3.5, 6.5), rated)
    }

    @Test fun wholeScoresInTheForm() {
        var form by mutableStateOf(SeriesForm(frieren, OwnEntry(ListStatus.CURRENT, 5, score = 8.0), 28, onAniList = true, format = ScoreFormat.POINT_10))
        compose.setContent { SyncKaiTheme { EntryForm(form, null, LocalDate.of(2026, 12, 27), EntryFormActions({ form = form.copy(after = it) })) } }
        for ((step, score) in listOf(9f to 9.0, 0f to null)) {
            compose.onNodeWithContentDescription("Note").performSemanticsAction(SemanticsActions.SetProgress) { it(step) }
            assertEquals(score, form.after.score)
        }
    }

    @Test @Config(qualifiers = "fr-w411dp-h1400dp-xhdpi") fun fillingOldSeries() {
        var unrated by mutableStateOf(List(6) { ListAnime(it + 1, "Série ${it + 1}") })
        var undated by mutableStateOf(listOf(ListAnime(9, "Orbite", year = 2000, dated = false)))
        var works = false
        var hidden = false
        val done = mutableListOf<Any>()
        val actions = FillActions(
            onRate = { anime, score -> works.also { if (it) { done += anime.id to score; unrated = unrated - anime } } },
            onYear = { anime, year -> done += anime.id to year; undated = undated - anime; true },
            onSkip = { anime, gap -> done += anime.id to gap; unrated = unrated - anime },
            onHide = { hidden = true },
        )
        show("fill-folded") { Column(Modifier.padding(16.dp)) { FillCard(unrated, undated, ScoreFormat.POINT_10_DECIMAL, actions) } }
        compose.onNodeWithText("1 sans date de fin").assertIsDisplayed()
        compose.onNodeWithText("6 séries terminées sans note").performClick()
        compose.onNodeWithText("Enregistrer la note").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Noter Série 1").performSemanticsAction(SemanticsActions.SetProgress) { it(16f) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/fill-score.png")
        compose.onNodeWithText("Enregistrer la note").performClick()
        compose.onNodeWithText("Série 1 n'a pas pu être modifiée", substring = true).assertExists()
        works = true
        compose.onNodeWithText("Enregistrer la note").performClick()
        compose.onNodeWithText("★ 8 / 10").assertExists()
        // La troisième d'abord, puis le reste du petit groupe
        compose.onNodeWithText("Série 3").performClick()
        repeat(4) { compose.onNodeWithText("Je ne sais plus").performClick() }
        assertEquals(listOf<Any>(1 to 8.0, 3 to Gap.SCORE, 2 to Gap.SCORE, 4 to Gap.SCORE, 5 to Gap.SCORE), done)
        compose.onNodeWithText("Et voilà, c'est déjà bien !").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/fill-rest.png")
        compose.onNodeWithText("Encore 1").performClick()
        compose.onNodeWithContentDescription("Noter Série 6").assertIsDisplayed()
        compose.onNodeWithText("1 sans date de fin").performClick()
        compose.onNodeWithText("2005").assertDoesNotExist()
        compose.onNodeWithText("Avant").performClick()
        // Une année choisie ne s'enregistre qu'avec le bouton : un appui à côté se corrige
        compose.onNodeWithText("Enregistrer").assertIsNotEnabled()
        compose.onNodeWithText("2006").performClick()
        compose.onNodeWithText("2005").performClick()
        assertEquals(5, done.size)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/fill-date.png")
        compose.onNodeWithText("Enregistrer").performClick()
        assertEquals(9 to 2005, done.last())
        compose.onNodeWithText("Tout est fait. Bravo !").assertIsDisplayed()
        compose.onNodeWithText("Masquer").performClick()
        assertTrue(hidden)
    }

    @Test @Config(qualifiers = "fr-w411dp-h1100dp-xhdpi") fun sortingAndFilteringMyLists() {
        fun planned(id: Int, title: String, episodes: Int, minutes: Int, genres: List<String>, average: Int) =
            ListAnime(id, title, null, 0, episodes, minutes = minutes, format = if (episodes == 1) "MOVIE" else "TV", genres = genres, average = average, added = now - id * 86_400_000L)
        val animes = listOf(planned(3, "La lanterne bleue", 1, 102, listOf("Fantasy"), 88), planned(2, "Marée haute", 11, 23, listOf("Drama", "Romance"), 84), planned(1, "Rail 9", 12, 24, listOf("Action", "Drama"), 81))
        var view by mutableStateOf(ListView())
        show("lists-sorted") { ListsScreen(ListsState(listOf(AnimeList(ListStatus.PLANNING, animes = animes))), {}, view, { view = it(view) }) { WatchingTabs(true) {} } }
        val order = { animes.map { it.title }.sortedBy { compose.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y } }
        compose.onNodeWithText("3 titres · ≈ 11 h").assertIsDisplayed()
        compose.onNodeWithText("Film · ≈ 1,5 h").assertExists()
        compose.onNodeWithText("Ma note").performClick()
        compose.onNodeWithText("Ajout récent").performClick()
        assertEquals(ListSort.ADDED, view.sort)
        assertEquals(listOf("Rail 9", "Marée haute", "La lanterne bleue"), order())
        compose.onNodeWithContentDescription("Voir La lanterne bleue en premier").performClick()
        compose.onNodeWithText("À voir en premier").assertIsDisplayed()
        assertEquals("épinglé, avant les plus récents", "La lanterne bleue", order().first())
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/lists-pinned.png")
        compose.onNodeWithContentDescription("Filtrer par genre").performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/lists-genres.png")
        compose.onNodeWithText("Drame · 2").performClick()
        compose.onNodeWithText("La lanterne bleue").assertDoesNotExist()
        compose.onNodeWithContentDescription("Filtrer par genre, Drame").assertExists()
        compose.onNodeWithText("Drame · 2").performClick()
        compose.onNodeWithContentDescription("Remettre La lanterne bleue à sa place").performClick()
        assertEquals(emptySet<Int>(), view.pinned)
        compose.onNodeWithText("À voir en premier").assertDoesNotExist()
    }

    @Test fun choosingTheServiceOfMyLists() {
        var service by mutableStateOf(Tracker.ANILIST)
        var both by mutableStateOf(true)
        show("lists-mal") { ListsScreen(ListsState(listOf(AnimeList(ListStatus.CURRENT, animes = listOf(ListAnime(-21, "One Piece", null, 1180, null, 8.0))))), {}) { ListsTabs(service, both, { service = it }) {} } }
        compose.onNodeWithText("MyAnimeList").performClick()
        assertEquals(Tracker.MAL, service)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/lists-mal.png")
        both = false
        compose.onNodeWithText("MyAnimeList").assertDoesNotExist()
        compose.onNodeWithText("Mes listes").assertIsDisplayed()
    }

    /** Chaque service a son propre écran, recréé en changeant : la bulle partagée doit partir de l'ancien. */
    @Test fun theDropSlidesBetweenTheServices() {
        var service by mutableStateOf(Tracker.ANILIST)
        val bubble = Bubble(service.ordinal)
        compose.mainClock.autoAdvance = false
        show("lists-service-drop") { key(service) { ListsTabs(service, true, { service = it }, serviceBubble = bubble) {} } }
        compose.onNodeWithText("MyAnimeList").performClick()
        compose.mainClock.advanceTimeBy(120)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/lists-service-drop-sliding.png")
        assertTrue("en chemin, étirée : ${bubble.span}", bubble.span.start < 1f && bubble.span.endInclusive > bubble.span.start)
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(1f..1f, bubble.span)
    }

    @Test fun listsInThreeFormats() {
        val animes = List(13) { ListAnime(it + 1, "Anime ${it + 1}", if (it == 0) null else "https://exemple/$it.jpg", score = if (it < 4) 9.5 - it else 0.0) }
        var format by mutableStateOf(ListFormat.ROWS)
        val opened = mutableListOf<Int>()
        show("lists-rows") { ListsScreen(ListsState(listOf(AnimeList(ListStatus.CURRENT, animes = animes))), opened::add, ListView(format), { change -> format = change(ListView(format)).format }) {} }
        for (choice in listOf(ListFormat.COVERS to "Affiches", ListFormat.MOSAIC to "Mosaïque")) {
            compose.onNodeWithContentDescription("Format d'affichage").performClick()
            compose.onNodeWithText(choice.second).performClick()
            assertEquals(choice.first, format)
            // Le menu finit de se fermer
            compose.mainClock.advanceTimeBy(1_000)
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/lists-${choice.second.lowercase()}.png")
        }
        compose.onNodeWithContentDescription("Anime 2").performClick()
        assertEquals(listOf(2), opened)
        compose.onNodeWithContentDescription("Format d'affichage").performClick()
        compose.onNodeWithText("Lignes").performClick()
        compose.onNodeWithText("Anime 2").assertIsDisplayed()
    }

    @Test fun playingAboveTheMenu() {
        val playing = NowPlaying(Platform.CRUNCHYROLL, Verdict.Sure("Tensei Shitara Slime Datta Ken", Episode(4, 5, "Fantômes"), Reason.PLAYER_SCREEN), true, 409_000, 1_426_000)
        var opened = 0
        show("playing-bar") {
            Column(verticalArrangement = Arrangement.Bottom) {
                NowPlayingBar(playing) { opened++ }
                NowPlayingBar(NowPlaying(Platform.NETFLIX, Verdict.Unknown(null, Reason.NO_SERIES), false, null, null)) {}
                SectionBar(Section.AGENDA) {}
            }
        }
        compose.onNodeWithText("Tensei Shitara Slime Datta Ken").performClick()
        assertEquals(1, opened)
        compose.onNodeWithText("En pause").assertIsDisplayed()
    }

    @Test fun theTimeShortcutOpensThePlan() {
        var state by mutableStateOf(SeriesState())
        var plan by mutableStateOf(true)
        show("shortcut-time") { SeriesScreen(state, connected, SeriesSort.TITLE, now, SeriesActions(), plan = plan, onPlanned = { plan = false }) }
        assertEquals("attend la liste", true, plan)
        state = SeriesState(listOf(frieren))
        compose.onNodeWithText("Tu as combien de temps ?").assertExists()
        assertEquals(false, plan)
    }

    @Test fun changingListFromTheMiddle() {
        val lists = listOf(AnimeList(name = "Upcoming"), AnimeList(ListStatus.CURRENT, animes = List(60) { ListAnime(it, "Anime $it") }))
        show("lists-long") { ListsScreen(ListsState(lists), {}) {} }
        compose.onNodeWithText("Changer de liste").assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/lists-scrolled.png")
        compose.onNodeWithText("Changer de liste").performClick()
        compose.onNodeWithText("Upcoming · 0").assertIsDisplayed()
    }

    @Test fun offline() {
        show("offline") {
            SeriesScreen(SeriesState(listOf(frieren.copy(progress = 7), frieren.copy(id = 2, title = "Dungeon Meshi")), waiting = mapOf(1 to 2)), connected, SeriesSort.TITLE, now, SeriesActions()) { item { OfflineCard(2) } }
        }
        compose.onNodeWithText("2 épisodes attendent le réseau. Ils partiront dès son retour.").assertIsDisplayed()
        compose.onNodeWithText("en attente du réseau").assertIsDisplayed()
    }

    /** La barre compte, mais un lecteur d'écran n'entend que son arrivée. */
    @Test fun aniListCatchesItsBreath() {
        val left = mutableIntStateOf(40)
        show("breather") { CompositionLocalProvider(LocalBreather provides left) { Box(Modifier.padding(16.dp)) { BreatherBar() } } }
        val spoken = "AniList souffle, encore 40 s"
        compose.onNodeWithContentDescription(spoken).assertIsDisplayed()
        compose.runOnIdle { left.intValue = 12 }
        compose.onNodeWithContentDescription(spoken).assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/breather-12.png")
        compose.runOnIdle { left.intValue = 0 }
        compose.onNodeWithContentDescription(spoken).assertDoesNotExist()
    }

    @Test fun aFailureIsReadAgainOnceAfterTheBreather() {
        val left = mutableIntStateOf(0)
        var state by mutableStateOf(SearchState("frieren", failed = true))
        var asked = 0
        show("breather-search") { CompositionLocalProvider(LocalBreather provides left) { SearchScreen(state, 2026, SearchActions(onSearch = { asked++ })) } }
        compose.runOnIdle { assertEquals("un échec sans pause attend la personne", 0, asked) }
        compose.runOnIdle { left.intValue = 2 }
        compose.runOnIdle { left.intValue = 1 }
        compose.runOnIdle { assertEquals("rien pendant la pause", 0, asked) }
        compose.runOnIdle { left.intValue = 0 }
        compose.runOnIdle { assertEquals(1, asked) }
        // Un écran sans échec n'est pas relu
        compose.runOnIdle { state = SearchState("frieren", results = emptyList()) }
        compose.runOnIdle { left.intValue = 2 }
        compose.runOnIdle { left.intValue = 0 }
        compose.runOnIdle { assertEquals(1, asked) }
    }

    @Test fun whereIWas() {
        val done = mutableListOf<Any>()
        val left = frieren.copy(progress = 7, updatedAt = now - 36 * 86_400_000L)
        val seen = listOf(SeenEpisode(6), SeenEpisode(7, "Comme un conte", left.updatedAt))
        show("where-i-was") {
            AnimeScreen(AnimePageState(1, frierenPage), left, false, null, now, "En cours", EntryLinks(), AnimeActions(onOpen = done::add, onEdit = { _, edit -> done += edit }), resume = Resume(5, seen, 8, Platform.NETFLIX))
        }
        compose.onNodeWithText("Rien vu depuis 5 semaines").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Épisode 7 · Comme un conte").assertIsDisplayed()
        compose.onNodeWithText("ton prochain épisode").performScrollTo().assertIsDisplayed()
        // Netflix, où le dernier épisode a été vu, et non la première plateforme
        compose.onNodeWithText("Reprendre sur Netflix").performScrollTo().performClick()
        compose.onNodeWithText("Abandonner").performScrollTo().performClick()
        assertEquals(listOf<Any>("https://www.netflix.com/title/1"), done)
        compose.onNodeWithText("Confirmer").performClick()
        assertEquals(ListEdit.Status(ListStatus.DROPPED), done.last())
    }

    @Test fun openingAnAnimeFromMySeries() {
        val opened = mutableListOf<Int>()
        show("series-details") { SeriesScreen(SeriesState(listOf(frieren)), connected, SeriesSort.TITLE, now, SeriesActions(onDetails = { opened += it.id })) }
        // Au centre de la rangée, il y a − et +
        compose.onNodeWithText("Frieren").performTouchInput { click(Offset(centerX, 4f)) }
        assertEquals(listOf(1), opened)
    }
}

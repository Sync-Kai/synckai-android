package app.synckai.android.ui

import app.synckai.android.service.UpdateStep
import app.synckai.android.service.ToRate
import app.synckai.android.core.list.Gap
import app.synckai.android.core.list.missing
import app.synckai.android.service.RecoSource
import app.synckai.android.service.CritiqueState
import app.synckai.android.core.list.without
import app.synckai.android.core.list.seenOf
import app.synckai.android.service.Talk
import app.synckai.android.service.FeedReader
import app.synckai.android.service.Around
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.Topic
import app.synckai.android.core.list.Like
import app.synckai.android.core.list.FeedItem
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.isSystemInDarkTheme
import app.synckai.android.data.ThemeChoice
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Alignment
import app.synckai.android.core.profile.GuessGame
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.FileProvider
import android.content.ClipData
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import app.synckai.android.core.tracking.episodeOrNull
import app.synckai.android.core.tracking.inARow
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.ownEntry
import app.synckai.android.service.SeriesForm
import app.synckai.android.core.matching.chosen
import app.synckai.android.core.matching.EntryAnswers
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.synckai.android.AppContainer
import app.synckai.android.container
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.list.byDay
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.remainingMinutes
import app.synckai.android.core.list.weekOf
import app.synckai.android.core.model.Platform
import app.synckai.android.core.list.resume
import app.synckai.android.core.sync.activity
import app.synckai.android.core.sync.lastSent
import app.synckai.android.core.sync.onMal
import app.synckai.android.core.tracking.Pulse
import app.synckai.android.core.tracking.seriesOrNull
import app.synckai.android.core.tracking.unfinished
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AnimeAnswers
import app.synckai.android.data.inLanguage
import app.synckai.android.data.language
import app.synckai.android.data.malPage
import app.synckai.android.data.phoneLanguage
import app.synckai.android.data.Settings as AppSettings
import app.synckai.android.data.verdictOf
import app.synckai.android.R
import app.synckai.android.service.AnimePageState
import app.synckai.android.service.FeedState
import app.synckai.android.service.Permissions
import app.synckai.android.service.PersonState
import app.synckai.android.service.SeriesState
import app.synckai.android.ui.theme.SyncKaiTheme
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.time.ZoneId
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pages d'AniList que SyncKai sait montrer. */
private val ANILIST_PAGE = Regex("""^https://anilist\.co/((?:anime|character|staff|studio|user)/\d+)(?:/|$)""")
private const val MAX_SHARED = 100_000
private const val REFRESH_MS = 5_000L
private const val LIST_BEHIND_MS = 15 * 60_000L

/** Les délais avant une sortie sont écrits à la minute. */
private const val CLOCK_MS = 60_000L

class MainActivity : ComponentActivity() {
    /** Section demandée par une notification, jusqu'à son ouverture. */
    private var requested by mutableStateOf<Section?>(null)

    private var requestedShortcut by mutableStateOf<Shortcut?>(null)

    /** Fiche demandée par le widget, jusqu'à son ouverture. */
    private var requestedAnime by mutableStateOf<Int?>(null)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.inLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Un changement de langue recrée l'activité : les catégories de notifications suivent
        container.nameChannels()
        styleBars(light = false)
        // Une notification ou un retour de connexion mène droit au but
        val direct = intent.hasExtra(SECTION) || intent.hasExtra(ANIME) || intent.hasExtra(SHORTCUT) || intent.data != null
        if (savedInstanceState == null) open(intent)
        val animated = savedInstanceState == null && !direct && hasAnimations()
        // Sans le fondu de sortie d'Android : notre logo est déjà dessiné dessous, à la même place
        if (animated && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) splashScreen.setOnExitAnimationListener { it.remove() }
        setContent {
            val settings = container.settings.collectAsStateWithLifecycle().value
            val theme = settings?.theme ?: ThemeChoice.DARK
            val light = theme == ThemeChoice.LIGHT || (theme == ThemeChoice.PHONE && !isSystemInDarkTheme())
            var starting by rememberSaveable { mutableStateOf(animated) }
            // Le démarrage reste sombre
            // Refait à chaque retour : après une rotation, Android oubliait parfois les icônes foncées
            LifecycleResumeEffect(light, starting) {
                styleBars(light && !starting)
                onPauseOrDispose {}
            }
            SyncKaiTheme(light) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val pausedUntil by container.aniListPause.collectAsStateWithLifecycle()
                    CompositionLocalProvider(LocalBreather provides rememberBreather(pausedUntil)) {
                        AppContent(container, requested, requestedShortcut, requestedAnime) {
                            requested = null
                            requestedShortcut = null
                            requestedAnime = null
                        }
                    }
                    if (starting) SplashScreen(outfit = outfitNamed(settings?.outfit)) { starting = false }
                }
            }
        }
    }

    /** Icônes foncées des barres d'Android sur un fond clair. */
    private fun styleBars(light: Boolean) {
        val clear = Color.Transparent.toArgb()
        val bars = if (light) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
        enableEdgeToEdge(bars, bars)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    private fun open(intent: Intent) {
        requestedShortcut = Shortcut.entries.find { it.name == intent.getStringExtra(SHORTCUT) }
        requested = Section.entries.find { it.name == intent.getStringExtra(SECTION) } ?: requestedShortcut?.section
        requestedAnime = intent.getIntExtra(ANIME, 0).takeIf { it > 0 }
        signInWith(intent)
    }

    private fun signInWith(intent: Intent) {
        val answer = intent.data ?: return
        // Le jeton ne reste pas dans l'activité
        setIntent(Intent(this, MainActivity::class.java))
        val app = applicationContext
        container.scope.launch {
            val service = if (answer.host == "mal") Tracker.MAL else Tracker.ANILIST
            val done = if (service == Tracker.MAL) app.container.malAccount.onRedirect(answer) else app.container.account.onRedirect(answer)
            Toast.makeText(app, app.inLanguage().getString(if (done) R.string.account_connected else R.string.account_failed, service.label), Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        const val SECTION = "section"

        /** Nom d'un `Shortcut`. */
        const val SHORTCUT = "shortcut"

        /** Numéro d'une fiche AniList. */
        const val ANIME = "anime"
    }
}

@Composable
private fun AppContent(container: AppContainer, requested: Section?, shortcut: Shortcut?, requestedAnime: Int?, onOpened: () -> Unit) {
    val context = LocalContext.current
    val host = LocalActivity.current
    val settings = container.settings.collectAsStateWithLifecycle().value ?: return
    val nowPlaying by container.tracking.nowPlaying.collectAsStateWithLifecycle()
    val announced by container.announced.state.collectAsStateWithLifecycle()
    val online by container.network.online.collectAsStateWithLifecycle()
    val finished by container.historyStore.data.collectAsStateWithLifecycle(emptyList())
    val left by container.leftStore.data.collectAsStateWithLifecycle(emptyList())
    val answers by container.anime.answers.collectAsStateWithLifecycle()
    val known by container.animes.collectAsStateWithLifecycle()
    val entries by container.entries.answers.collectAsStateWithLifecycle()
    val account by container.account.account.collectAsStateWithLifecycle()
    val mal by container.malAccount.account.collectAsStateWithLifecycle()
    val malProfile by container.malProfile.state.collectAsStateWithLifecycle()
    val series by container.series.state.collectAsStateWithLifecycle()
    val order by container.franchise.state.collectAsStateWithLifecycle()
    val dismissed by container.reco.dismissed.collectAsStateWithLifecycle(emptySet())
    val similar by container.similar.state.collectAsStateWithLifecycle()
    val reco by container.reco.state.collectAsStateWithLifecycle()
    val profile by container.profile.state.collectAsStateWithLifecycle()

    // Les autorisations se donnent dans les réglages d'Android : relues à chaque retour
    var permissions by remember { mutableStateOf(Permissions.read(context)) }
    LifecycleResumeEffect(Unit) {
        permissions = Permissions.read(context)
        onPauseOrDispose {}
    }

    LifecycleResumeEffect(container) {
        val ticker = container.scope.launch {
            while (true) {
                container.tracking.refresh()
                delay(REFRESH_MS)
            }
        }
        onPauseOrDispose { ticker.cancel() }
    }

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissions = Permissions.read(context)
    }

    val comparison by container.compare.state.collectAsStateWithLifecycle()
    val accountChoices by container.choices.state.collectAsStateWithLifecycle()
    var backup by remember { mutableStateOf(BackupState()) }
    val backupActions = rememberBackup(container) { backup = it }
    val autoCopy by container.autoCopy.state.collectAsStateWithLifecycle()

    // Sans nom, le membre est réaffiché
    val hide: (Int, String?) -> Unit = { id, name -> container.scope.launch { container.settingsStore.updateData { it.copy(hidden = if (name == null) it.hidden - id else it.hidden + (id to name)) } } }
    val signIn = { context.openPage(container.account.signInPage().toString()) }
    val signInMal = { context.openPage(container.malAccount.signInPage().toString()) }
    val connect: (Tracker) -> Unit = { if (it == Tracker.MAL) signInMal() else signIn() }

    if (!settings.welcomed) {
        var moving by rememberSaveable { mutableStateOf(false) }
        val start = {
            if (!permissions.notifications && Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            backup = BackupState()
            container.scope.launch { container.settingsStore.updateData { it.copy(welcomed = true, seenNews = NEWS.first().version) } }
            Unit
        }
        val connected = setOfNotNull(Tracker.ANILIST.takeIf { account?.connected == true }, Tracker.MAL.takeIf { mal?.connected == true })
        if (moving) MovingScreen(backup, backupActions, permissions, connected, connect, { moving = false }, start) else WelcomeScreen(permissions, { moving = true }, start)
        return
    }
    val session = account ?: return
    val malSession = mal ?: return
    // Aucun compte, pas même expiré : rien d'autre à montrer
    if (session.since == 0L && malSession.since == 0L) {
        ConnectScreen({ context.openPage(PRIVACY_PAGE) }, connect)
        return
    }
    // AniList d'abord ; MyAnimeList le remplace quand il est le seul
    val main = if (session.connected || malSession.since == 0L || (session.expired && !malSession.connected)) Tracker.ANILIST else Tracker.MAL
    val mainSession = if (main == Tracker.MAL) malSession else session
    val malFirst = settings.malFirst && malSession.connected
    // Le compte dont « Mes séries » montre la liste
    val listSession = if (malFirst) malSession else mainSession
    // Fiches ouvertes l'une depuis l'autre : « retour » les referme une à une
    var pages by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // La liste et chaque fiche gardent leur place pendant qu'une autre fiche est ouverte
    val screens = rememberSaveableStateHolder()
    val flight = remember { CoverFlight() }
    // Sur une tablette, la liste reste à côté de la fiche : rien ne vole
    val alone = !twoPanes()
    fun open(address: String, before: List<String>) {
        val page = ANILIST_PAGE.find(address)?.groupValues?.get(1)
        if (page == null) context.openPage(address) else {
            container.similar.close()
            container.franchise.close()
            if (page != pages.lastOrNull()) {
                if (alone && before.isEmpty()) flight.depart(page.animeId(), fromPage = false)
                pages = before + page
                screens.removeState(pageKey(pages))
            }
        }
    }
    val back = {
        if (alone && pages.size == 1) flight.depart(pages.single().animeId(), fromPage = true)
        pages = pages.dropLast(1)
    }
    val profiles = listOf(
        ServiceProfile(Tracker.ANILIST, session, profile, ProfileActions(onSignIn = signIn, onSignOut = container.account::signOut, onRetry = container.profile::refresh, onOpen = context::openPage)),
        ServiceProfile(Tracker.MAL, malSession, malProfile, ProfileActions(onSignIn = signInMal, onSignOut = container.malAccount::signOut, onRetry = container.malProfile::refresh, onOpen = context::openPage)),
    )
    val home = Section.entries.find { it.name == settings.opening && it != Section.SETTINGS } ?: Section.WATCHING
    var section by rememberSaveable { mutableStateOf(home) }
    var forYou by rememberSaveable { mutableStateOf(false) }
    var duo by rememberSaveable { mutableStateOf(false) }
    var people by rememberSaveable { mutableStateOf(false) }
    val leavePeople = {
        people = false
        container.members.close()
    }
    var myLists by rememberSaveable { mutableStateOf(false) }
    var plan by rememberSaveable { mutableStateOf(false) }
    var chosenService by rememberSaveable { mutableStateOf<Tracker?>(null) }
    // « Mes listes » s'ouvre sur le compte par défaut, puis garde le service choisi
    val bothConnected = session.connected && malSession.connected
    val listsService = if (bothConnected) chosenService ?: (if (malFirst) Tracker.MAL else Tracker.ANILIST) else main
    val listsReader = if (listsService == Tracker.MAL) container.malLists else container.lists
    // Où ramène le retour des réglages
    var beforeSettings by rememberSaveable { mutableStateOf(home) }
    var tab by rememberSaveable { mutableStateOf(ActivityTab.SYNCKAI) }
    // Série dont l'aperçu est ouvert. Aller ailleurs le ferme
    var previewed by rememberSaveable(section, forYou, myLists, pages) { mutableStateOf<Int?>(null) }
    fun openOver(page: String, before: List<String>) {
        // La même fiche attend peut-être derrière l'aperçu
        previewed = null
        open(page, before)
    }
    val openEntry = { page: String -> openOver(page, pages) }
    // Depuis la liste, restée visible à côté : la fiche ouverte est remplacée
    val openFromList = { page: String -> openOver(page, emptyList()) }
    LaunchedEffect(requested) {
        if (requested != null) {
            forYou = shortcut == Shortcut.DICE
            duo = false
            // Le dé tire dans ce que la personne a déjà choisi de voir
            if (forYou) container.reco.choose(RecoSource.OWN)
            plan = shortcut == Shortcut.TIME
            myLists = false
            tab = ActivityTab.SYNCKAI
            container.feed.closeTalk()
            pages = emptyList()
            section = requested
            onOpened()
        }
    }
    LaunchedEffect(requestedAnime) {
        if (requestedAnime != null) {
            openFromList(aniListPage(requestedAnime))
            onOpened()
        }
    }
    LaunchedEffect(section, session, malSession) {
        if (section == Section.SETTINGS) {
            container.profile.refresh()
            container.malProfile.refresh()
        }
    }
    // Partagées par les écrans de chaque onglet, pour glisser de l'un à l'autre
    val watchingBubble = remember { Bubble(if (myLists) 1 else 0) }
    val serviceBubble = remember { Bubble(listsService.ordinal) }
    val activityBubble = remember { Bubble(tab.ordinal) }
    val leave = { section = if (section == Section.SETTINGS) beforeSettings else home }
    BackHandler(enabled = section != home) { leave() }
    LaunchedEffect(context, session.connected) { publishShortcuts(context, session.connected) }
    val animes = known.orEmpty()
    val playing = nowPlaying?.takeUnless { animes.verdictOf(it.platform, it.verdict.seriesOrNull()) == AnimeVerdict.NOT_ANIME }
    val found = entries.orEmpty()
    fun verdict(watched: Watched) = animes.verdictOf(watched.platform, watched.series)
    val activity = remember(finished, animes, found, session, malSession, settings.askBefore) { finished.activity(found, session.openSince, System.currentTimeMillis(), malSession.openSince, settings.askBefore, ::verdict) }

    val wide = isWide()
    val toCheck = if (mainSession.connected) activity.reviews.size + series.toRate.size else 0
    // Un numéro par onglet : changé, l'onglet repart de zéro (position, semaine, texte cherché, blocs ouverts), et les autres gardent leur place
    var visits by rememberSaveable { mutableStateOf(List(Section.entries.size) { 0 }) }
    val visit = "${section.name}-${visits[section.ordinal]}"
    // Repart de zéro à sa prochaine ouverture
    val restart = { chosen: Section ->
        screens.removeState("section-${chosen.name}-${visits[chosen.ordinal]}")
        visits = visits.mapIndexed { index, count -> if (index == chosen.ordinal) count + 1 else count }
    }
    // D'où viennent les tags touchés sur une fiche : l'onglet, puis ses pages. « Retour » y ramène
    var tagTrail by rememberSaveable { mutableStateOf(emptyList<List<String>>()) }
    val openTag = { tag: String, offered: List<String> ->
        tagTrail = tagTrail + listOf(listOf(section.name) + pages)
        container.search.openTag(tag, offered)
        restart(Section.SEARCH)
        section = Section.SEARCH
        pages = emptyList()
    }
    val select = { chosen: Section ->
        tagTrail = emptyList()
        container.search.forget()
        // L'onglet déjà ouvert : retour à sa base
        if (chosen == section) {
            myLists = false
            tab = ActivityTab.SYNCKAI
            if (chosen == Section.SEARCH) container.search.clear()
            restart(section)
        }
        section = chosen
        container.feed.closeTalk()
        forYou = false
        duo = false
        leavePeople()
        previewed = null
        pages = emptyList()
    }
    // Une activité et ses commentaires, dans l'onglet du fil
    val openTalk = { item: FeedItem ->
        section = Section.ACTIVITY
        tab = ActivityTab.FOLLOWING
        forYou = false
        duo = false
        pages = emptyList()
        container.feed.openTalk(item)
    }
    // Traduits sur le téléphone, comme les synopsis
    val translation by container.translator.state.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0].language
    fun talkActions(reader: FeedReader, onBack: () -> Unit) = TalkActions(
        onBack,
        reader::draft,
        reader::send,
        { reader.like(it) },
        { reader.openLikers(it) },
        reader::delete,
        reader::moreReplies,
        context::openPage,
        { reader.follow() }.takeIf { session.connected },
        { page, text, accepted -> container.translator.translate(page, text, language, accepted) },
        container.translator::close,
    ) { hide(it.id, it.name) }
    // Un sujet du forum, par-dessus la fiche de son anime
    val openThread = { topic: Topic, ahead: Boolean ->
        container.thread.openTalk(threadOf(topic.id, ahead))
        pages = pages + "$THREAD_PAGE${topic.id}/$ahead"
        screens.removeState(pageKey(pages))
    }
    val openSettings = {
        if (section != Section.SETTINGS) beforeSettings = section
        // La roue ouvre toujours l'accueil des réglages, pas la page où l'on était
        restart(Section.SETTINGS)
        section = Section.SETTINGS
        pages = emptyList()
    }
    // Sa carte est déjà à l'écran dans « En cours »
    val following = playing?.takeIf { settings.playingEverywhere && (section != Section.WATCHING || forYou || myLists || (pages.isNotEmpty() && alone)) }
    val update by container.updater.state.collectAsStateWithLifecycle()
    val askUpdate = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { container.updater.answered(it.resultCode) }
    // Aussi au retour : le téléchargement a pu finir pendant ce temps
    LifecycleResumeEffect(container) {
        container.updater.check(askUpdate, settings.refusedUpdate)
        onPauseOrDispose {}
    }
    val bell by container.bell.state.collectAsStateWithLifecycle()
    // Le nombre seulement : ne marque rien comme lu
    LifecycleResumeEffect(section, mainSession.since) {
        container.bell.refresh()
        onPauseOrDispose {}
    }
    if (bell.open) {
        val now by minuteClock()
        fun closing(then: () -> Unit) {
            container.bell.close()
            then()
        }
        BellSheet(bell, now, main == Tracker.MAL, BellActions(
            container.bell::close,
            container.bell::more,
            { closing { openFromList(aniListPage(it)) } },
            { closing { openFromList(personPage(PersonKind.MEMBER, it)) } },
            { item -> closing { openTalk(item) } },
            { closing { context.openPage(it) } },
        ))
    }
    // Une seule place pour le contenu : tourner la tablette ne fait pas perdre la page ouverte
    CompositionLocalProvider(LocalOpenSettings provides openSettings, LocalBell provides BellButton(bell.unread, container.bell::open).takeIf { mainSession.connected }, LocalFreshNews provides (settings.seenNews < NEWS.first().version), LocalOutfit provides outfitNamed(settings.outfit), LocalPreferred provides settings.preferred) { Row {
        if (wide) SectionRail(section, toCheck, select)
        Column(Modifier.weight(1f)) {
            // Le menu occupe déjà la place de la navigation d'Android, ou du bord gauche
            Box(Modifier.weight(1f).consumeWindowInsets(if (!wide) WindowInsets.navigationBars else WindowInsets.safeDrawing.only(if (following == null) WindowInsetsSides.Start else WindowInsetsSides.Start + WindowInsetsSides.Bottom))) {
                val links = EntryLinks(malSession.connected, malFirst, Platform.entries.toSet() - settings.ignored, aniList = main == Tracker.ANILIST)
                val showOrder = { id: Int, title: String ->
                    container.franchise.open(id, title)
                    // Les suites absentes de la liste, pour « + À regarder »
                    container.announced.refresh()
                }
                // Barre du bas de la fiche
                val foot = remember { mutableIntStateOf(0) }
                val opened = pages.lastOrNull()
                val openedAnime = opened?.animeId()
                // À droite de la liste, l'aperçu passe devant la fiche, qui retrouve ensuite sa place ; sinon la liste revient sous sa feuille
                val peeked = series.series?.find { it.id == previewed }?.takeUnless { alone }
                ListAndPage(peeked != null || (opened != null && (previewed == null || !alone)), peeked?.id ?: openedAnime, flight, list = { screens.SaveableStateProvider("section-$visit") { when (section) {
                    Section.SEARCH -> {
                        val search by container.search.state.collectAsStateWithLifecycle()
                        val trail = tagTrail.lastOrNull()
                        val leaveTag = {
                            if (trail != null) {
                                container.search.goBack()
                                tagTrail = tagTrail.dropLast(1)
                                section = Section.valueOf(trail.first())
                                pages = trail.drop(1)
                            }
                        }
                        BackHandler(enabled = trail != null && pages.isEmpty(), onBack = leaveTag)
                        SearchScreen(
                            search,
                            LocalDate.now().year,
                            SearchActions(container.search::type, container.search::now, container.search::filter, container.search::more, openFromList, leaveTag),
                            trail?.let { from -> from.last().animeId()?.let { container.page.recent(it)?.title } ?: stringResource(R.string.page_title) },
                        )
                    }
                    Section.WATCHING -> if (forYou && duo && session.connected) {
                        val state by container.duo.state.collectAsStateWithLifecycle()
                        val back = { if (state.member != null) container.duo.leave() else duo = false }
                        BackHandler(onBack = back)
                        LaunchedEffect(session) { container.duo.open() }
                        DuoScreen(state, DuoActions(back, container.duo::choose, container.duo::more, container.duo::pick, openFromList))
                    } else if (forYou && session.connected) {
                        BackHandler { forYou = false }
                        LifecycleResumeEffect(session) {
                            container.reco.open()
                            onPauseOrDispose {}
                        }
                        ForYouScreen(
                            reco,
                            ForYouActions(
                                onBack = { forYou = false },
                                onFilter = container.reco::filter,
                                onAnother = container.reco::another,
                                onAdd = container.reco::add,
                                onDismiss = container.reco::dismiss,
                                onUndo = container.reco::undo,
                                onRestore = { container.reco.restore(reopen = true) },
                                onRetry = container.reco::open,
                                onSource = container.reco::choose,
                                onMember = { openFromList(personPage(PersonKind.MEMBER, it)) },
                                onDuo = {
                                    container.duo.leave()
                                    duo = true
                                },
                                onOpen = openFromList,
                            ),
                        )
                    } else if (myLists && mainSession.connected) {
                        val since = (if (listsService == Tracker.MAL) malSession else session).since
                        val lists by listsReader.state.collectAsStateWithLifecycle()
                        LifecycleResumeEffect(listsReader, since) {
                            listsReader.refresh()
                            onPauseOrDispose {}
                        }
                        KaiRefresh(lists.loading, lists.failed, { listsReader.refresh(force = true) }) {
                            // La liste choisie, le texte cherché et la position restent en changeant de section
                            screens.SaveableStateProvider("lists-$visit-$listsService-$since") {
                                val openListed: (Int) -> Unit = { id ->
                                    if (id > 0) openFromList(aniListPage(id)) else container.scope.launch { container.malList.mediaId(-id)?.let { openFromList(aniListPage(it)) } ?: context.openPage(malPage(-id)) }
                                }
                                ListsScreen(lists, openListed, ListView(settings.listFormat, settings.listSort, settings.pinned), { change ->
                                    container.scope.launch { container.settingsStore.updateData { it -> change(ListView(it.listFormat, it.listSort, it.pinned)).let { now -> it.copy(listFormat = now.format, listSort = now.sort, pinned = now.pinned) } } }
                                }) { ListsTabs(listsService, bothConnected, { chosenService = it }, watchingBubble, serviceBubble) { myLists = it } }
                            }
                        }
                    } else {
                        val now by minuteClock()
                        LifecycleResumeEffect(listSession.since) {
                            container.series.refresh()
                            onPauseOrDispose {}
                        }
                        KaiRefresh(series.loading, series.failed, { container.series.refresh(force = true) }.takeIf { listSession.connected }) {
                            SeriesScreen(
                                series,
                                listSession,
                                settings.seriesSort,
                                now,
                                SeriesActions(
                                    onEdit = container.series::edit,
                                    onAddOne = container.series::addOne,
                                    onRate = container.series::rate,
                                    onExclude = { it, excluded -> if (excluded) container.exclude(it.id, it.title) else container.reactivate(it.id) },
                                    onSort = { sort -> container.scope.launch { container.settingsStore.updateData { it.copy(seriesSort = sort) } } },
                                    onOrder = { showOrder(it.id, it.title) },
                                    onDetails = { if (it.id > 0) openFromList(aniListPage(it.id)) else it.malId?.let { id -> context.openPage(malPage(id)) } },
                                    onSimilar = { container.similar.open(it.id, it.title, dismissed) },
                                    onForYou = { forYou = true },
                                    onOpen = context::openPage,
                                    onSignIn = if (main == Tracker.MAL) signInMal else signIn,
                                    onNotes = { container.series.openNotes(it) },
                                    onRemove = container.series::remove,
                                    onPreview = { previewed = it },
                                ),
                                settings.excluded.keys,
                                links,
                                settings.dormantDays,
                                plan,
                                { plan = false },
                                previewed,
                                tabs = { if (mainSession.connected) WatchingTabs(false, watchingBubble) { myLists = it } },
                            ) {
                                if (!online) item { OfflineCard(activity.waiting.size + series.waiting.values.sumOf { abs(it) }) }
                                if (!permissions.all) item { PermissionCards(permissions) }
                                playing?.let { now ->
                                    item {
                                        NowPlayingCard(
                                            now,
                                            animes,
                                            found,
                                            NowPlayingActions(container.anime::answer, { question, choice -> container.scope.launch { container.entries.choose(question, choice) } }, container.entries::search, openFromList),
                                            finished.inARow(now.platform, now.verdict.seriesOrNull(), now.verdict.episodeOrNull(), System.currentTimeMillis()),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Section.ACTIVITY -> if (tab != ActivityTab.SYNCKAI && (session.connected || malSession.connected)) {
                        val malOnly = !session.connected
                        val reader = if (malOnly) container.malFeed else container.feed
                        val global = tab == ActivityTab.GLOBAL && !malOnly
                        val now by minuteClock()
                        val read by reader.state.collectAsStateWithLifecycle()
                        val feed = read.without(settings.hidden.keys)
                        LifecycleResumeEffect(reader, tab, session.since, malSession.since) {
                            reader.open(global)
                            // Son image, que la liste ne donne pas
                            if (malOnly) container.malProfile.refresh()
                            onPauseOrDispose {}
                        }
                        val actions = FeedActions(
                            { reader.open(global, force = true) },
                            reader::more,
                            { if (it > 0) openFromList(aniListPage(it)) else context.openPage(malPage(-it)) },
                            { openFromList(personPage(PersonKind.MEMBER, it)) },
                            { container.feed.like(it) },
                            container.feed::openTalk,
                            { container.feed.openLikers(it) },
                        )
                        val talk = feed.talk
                        val feeds = rememberSaveableStateHolder()
                        // L'état du fil garde sa place pendant la lecture des commentaires
                        feeds.SaveableStateProvider(if (talk == null) "feed-$global" else "talk-${talk.item.forum}-${talk.item.id}") {
                            if (talk == null) {
                                val shown = feed.takeIf { it.global == global } ?: FeedState(global)
                                KaiRefresh(shown.loading, shown.failed, actions.onRefresh) { FeedScreen(shown, now, actions, if (malOnly) stringResource(R.string.feed_mal_hint) else null, malProfile.profile?.picture, settings.feedByAnime, { on: Boolean -> container.scope.launch { container.settingsStore.updateData { it.copy(feedByAnime = on) } }; Unit }.takeIf { !malOnly }) { ActivityTabs(tab, malOnly, activityBubble) { tab = it } } }
                            } else {
                                BackHandler { container.feed.closeTalk() }
                                TalkScreen(talk, now, stringResource(R.string.nav_activity), actions, talkActions(container.feed, container.feed::closeTalk), settings.spoilerShield, translation?.takeIf { it.language == language })
                            }
                        }
                        feed.likers?.let { likers ->
                            LikersSheet(likers, { member ->
                                container.feed.closeLikers()
                                actions.onMember(member)
                            }, container.feed::moreLikers, container.feed::closeLikers)
                        }
                    } else {
                        LifecycleResumeEffect(session, malSession) {
                            container.announced.refresh()
                            // Le format des notes du profil
                            container.series.refresh()
                            onPauseOrDispose {}
                        }
                        val fillable = if (session.connected) container.lists else container.malLists
                        // Une lecture suffit : ce qui est complété ici est changé sur place
                        LaunchedEffect(mainSession.since, settings.fillPrompt) { if (settings.fillPrompt && mainSession.connected && fillable.state.value.lists == null) fillable.refresh() }
                        val filled by fillable.state.collectAsStateWithLifecycle()
                        val waiting = remember(series.toRate) { series.toRate.map { it.id }.toSet() }
                        val fillCard = filled.lists?.takeIf { settings.fillPrompt && mainSession.connected }?.let { lists -> @Composable {
                            FillCard(
                                lists.missing(Gap.SCORE, settings.unknownScores + waiting),
                                lists.missing(Gap.DATE, settings.unknownDates),
                                series.pageFormat,
                                FillActions(
                                    onRate = { anime, score -> container.fill(fillable, anime.id, { it.copy(score = score) }) { fillScore(ToRate(anime.id, anime.title, anime.cover), score) } },
                                    onYear = { anime, year -> container.fill(fillable, anime.id, { it.copy(dated = true) }) { fillYear(ToRate(anime.id, anime.title, anime.cover), year) } },
                                    onSkip = { anime, gap -> container.scope.launch { container.settingsStore.updateData { if (gap == Gap.SCORE) it.copy(unknownScores = it.unknownScores + anime.id) else it.copy(unknownDates = it.unknownDates + anime.id) } } },
                                    onHide = { container.scope.launch { container.settingsStore.updateData { it.copy(fillPrompt = false) } } },
                                ),
                            )
                        } }
                        ActivityScreen(
                            activity,
                            found,
                            announced,
                            isExcluded = { verdict(it) == AnimeVerdict.NOT_ANIME },
                            mainSession,
                            ActivityActions(
                                onAnime = { watched -> watched.series?.let { container.anime.answer(watched.platform, it, anime = true) } },
                                onExclude = { watched -> watched.series?.let { container.anime.answer(watched.platform, it, anime = false) } },
                                onIgnore = container.list::ignore,
                                onConfirm = { watched, question, choice ->
                                    container.scope.launch {
                                        // La fiche d'abord : l'envoi ne doit jamais partir vers l'ancienne
                                        container.entries.choose(question, choice)
                                        container.list.confirm(watched)
                                    }
                                },
                                onSearch = container.entries::search,
                                onAbandon = container.list::abandon,
                                onRetry = {
                                    container.entries.retry()
                                    container.list.retry()
                                },
                                onOpen = openFromList,
                                onAdd = container.announced::add,
                                onHide = container.announced::hide,
                                onSignIn = if (main == Tracker.MAL) signInMal else signIn,
                                onRate = container.series::rate,
                                onIgnoreRating = container.series::ignoreScore,
                            ),
                            series,
                            main,
                            if (session.connected || malSession.connected) ({ ActivityTabs(ActivityTab.SYNCKAI, !session.connected, activityBubble) { tab = it } }) else null,
                            settings.thresholdPercent,
                            remember(left, finished, animes, settings.thresholdPercent) { left.unfinished(finished, settings.thresholdPercent, System.currentTimeMillis()).filter { verdict(it) == AnimeVerdict.ANIME } },
                            fillCard,
                        )
                    }
                    Section.AGENDA -> Agenda(container, series, settings, listSession, if (listSession === malSession) Tracker.MAL else Tracker.ANILIST, { if (it == Tracker.MAL) signInMal() else signIn() }, openFromList)
                    Section.PROFILE -> if (people && session.connected) {
                        val found by container.members.state.collectAsStateWithLifecycle()
                        BackHandler(onBack = leavePeople)
                        LaunchedEffect(session, found.items == null) { container.members.open() }
                        MembersScreen(found, MembersActions(leavePeople, container.members::choose, container.members::type, container.members::more) { openFromList(personPage(PersonKind.MEMBER, it.id)) })
                    } else {
                        val now by minuteClock()
                        LifecycleResumeEffect(session, malSession) {
                            container.profile.refresh()
                            if (session.connected) container.members.count()
                            container.malProfile.refresh()
                            container.series.refresh()
                            onPauseOrDispose {}
                        }
                        val readAll = {
                            container.profile.refresh(force = true)
                            if (session.connected) container.members.count(force = true)
                            container.malProfile.refresh(force = true)
                            // Le temps qu'il reste à rattraper
                            container.series.refresh(force = true)
                        }
                        KaiRefresh(profile.loading || malProfile.loading || series.loading, profile.failed || malProfile.failed || series.failed, readAll.takeIf { profiles.any { it.account.connected } }) {
                            val circle by container.members.circle.collectAsStateWithLifecycle()
                            val game by container.guessStore.data.collectAsStateWithLifecycle(GuessGame())
                            // Au retour de « Membres », ses rubriques sont restées ouvertes
                            screens.SaveableStateProvider("profile-$visit") { ProfileScreen(
                                profiles,
                                history = finished,
                                remaining = series.series.orEmpty().map { it.remainingMinutes(now) },
                                today = LocalDate.now(),
                                zone = ZoneId.systemDefault(),
                                default = if (settings.malFirst) Tracker.MAL else Tracker.ANILIST,
                                onAnime = { openFromList(aniListPage(it)) },
                                onPerson = { kind, id -> openFromList(personPage(kind, id)) },
                                year = YearActions(container::readYear, container::readCast) { container.scope.launch { context.shareImage(it) } },
                                wardrobe = WardrobeActions(
                                    container::readYear,
                                    settings.outfit,
                                    settings.seenOutfits,
                                    onWear = { outfit -> container.scope.launch { container.settingsStore.updateData { it.copy(outfit = outfit) } } },
                                    onSeen = { names -> container.scope.launch { container.settingsStore.updateData { it.copy(seenOutfits = names) } } },
                                ),
                                guess = GuessActions(container::readYear, game, { change -> container.scope.launch { container.guessStore.updateData { change(it) } } }) { openFromList(aniListPage(it)) },
                                circle = CircleActions(circle?.without(settings.hidden.keys)) {
                                    container.members.show(it)
                                    people = true
                                },
                            ) }
                        }
                    }
                    Section.SETTINGS -> SettingsScreen(
                        settings,
                        permissions,
                        answers.orEmpty().values.filterNot { it.anime },
                        profiles,
                        SettingsActions(
                            onChange = { change -> container.scope.launch { container.settingsStore.updateData { change(it) } } },
                            onNotification = { on ->
                                container.scope.launch { container.settingsStore.updateData { it.copy(notification = on) } }
                                // Android ne repose pas la question après un refus : ses réglages marchent toujours
                                if (on && !permissions.notifications) context.startActivity(notificationSettings(context))
                            },
                            onSyncNotification = { on ->
                                container.scope.launch { container.settingsStore.updateData { it.copy(syncNotification = on) } }
                                if (on && !permissions.notifications) context.startActivity(notificationSettings(context))
                            },
                            onEpisodeNotification = { on ->
                                container.scope.launch { container.settingsStore.updateData { it.copy(episodeNotification = on) } }
                                if (on && !permissions.notifications) context.startActivity(notificationSettings(context))
                            },
                            onSequelNotification = { on ->
                                container.scope.launch { container.settingsStore.updateData { it.copy(sequelNotification = on) } }
                                if (on && !permissions.notifications) context.startActivity(notificationSettings(context))
                            },
                            choices = ChoicesActions(container.choices::open, container.choices::change, container.choices::undo),
                            onShowAgain = container::reactivate,
                            onReactivate = container::reactivate,
                            onForget = container.entries::forget,
                            backup = backupActions,
                            compare = CompareActions(container.compare::analyze, container.compare::align, container.compare::stop, openFromList),
                            onClearHistory = {
                                container.tracking.forgetEpisodes()
                                // Le journal nomme aussi les épisodes terminés
                                container.journal.clear()
                                container.scope.launch { container.historyStore.updateData { emptyList() } }
                            },
                            releases = {
                                val (now, zone) = System.currentTimeMillis() to ZoneId.systemDefault()
                                container.widgets.read()
                                (container.widgets.content(now, zone) as? WidgetContent.Ready)?.plan
                            },
                            onBedside = { context.open(Settings.ACTION_DREAM_SETTINGS) },
                            onRestoreReco = { container.reco.restore(reopen = false) },
                            onShareJournal = { context.shareText(container.journal.read().takeLast(MAX_SHARED)) },
                            onClearJournal = container.journal::clear,
                            onLanguage = {
                                context.language = it
                                // Android 13 et plus recrée l'activité lui-même
                                if (Build.VERSION.SDK_INT < 33) host?.recreate()
                            },
                            translations = container.translator::languages,
                            onRemoveTranslation = container.translator::remove,
                            onOpen = context::openPage,
                            onUpdate = { if (update.step == UpdateStep.READY) container.updater.restart() else container.updater.check(askUpdate, settings.refusedUpdate, pressed = true) },
                        ),
                        dismissed.size,
                        context.language,
                        context.phoneLanguage,
                        stringResource(beforeSettings.label),
                        leave,
                        found.chosen(),
                        backup,
                        comparison,
                        pulse = pulseReport(container, finished, found, animes, session, malSession, settings.askBefore),
                        autoCopy = autoCopy,
                        choices = accountChoices,
                        update = update.step,
                    )
                } } }) { beside ->
                    if (peeked != null) {
                        val now by minuteClock()
                        SeriesPreviewPane(peeked, series, now, SeriesActions(container.series::edit, container.series::addOne, container.series::rate, onOpen = context::openPage, onNotes = { container.series.openNotes(it) })) { previewed = null }
                        return@ListAndPage
                    }
                    if (opened == null) return@ListAndPage
                    BackHandler(onBack = back)
                    val now by minuteClock()
                    // Ouverte depuis une autre fiche : « retour » y revient
                    val previous = pages.getOrNull(pages.lastIndex - 1)?.let { page -> (page.animeId()?.let { container.page.recent(it)?.title } ?: container.person.recent(page)?.name) ?: stringResource(if (page.startsWith(THREAD_PAGE)) R.string.feed_comments else if (page.startsWith(CRITIQUE_PAGE)) R.string.critic_title else R.string.page_title) }
                    val parent = previous ?: if (beside) null else stringResource(if (section == Section.PROFILE && people) R.string.members_title else section.label)
                    val openPerson = { kind: PersonKind, id: Int -> openEntry(personPage(kind, id)) }
                    val translated = translation?.takeIf { it.page == opened && it.language == language }
                    if (opened.startsWith(CRITIQUE_PAGE)) {
                        val (id, anime) = opened.removePrefix(CRITIQUE_PAGE).split('/').map(String::toInt)
                        LaunchedEffect(opened) { container.critique.open(id) }
                        val read by container.critique.state.collectAsStateWithLifecycle()
                        // Celles de la fiche d'où l'on vient, dans son ordre
                        val page = container.page.recent(anime)?.without(settings.hidden.keys)
                        val others = page?.details?.let { it.reviews + it.harsh }.orEmpty().distinctBy { it.id }
                        val entry = series.series?.find { it.id == anime }
                        val seen = entry?.let { seenOf(it.status, it.progress, it.episodes) } ?: page?.listed?.let { seenOf(it.status, it.progress, page.episodes) }
                        val total = page?.episodes ?: entry?.episodes
                        screens.SaveableStateProvider(pageKey(pages)) {
                            CritiqueScreen(
                                read?.takeIf { it.id == id } ?: CritiqueState(id),
                                parent ?: stringResource(section.label),
                                settings.spoilerShield && (seen == null || seen < (total ?: Int.MAX_VALUE)),
                                seen,
                                others.getOrNull(others.indexOfFirst { it.id == id } + 1)?.takeIf { it.id != id },
                                CritiqueActions(
                                    onBack = back,
                                    onRetry = { container.critique.open(id) },
                                    onOpen = context::openPage,
                                    onMember = { openPerson(PersonKind.MEMBER, it) },
                                    onNext = { pages = pages.dropLast(1) + "$CRITIQUE_PAGE$it/$anime" },
                                    onTranslate = { text, accepted -> container.translator.translate(opened, text, language, accepted) },
                                    onKeepOriginal = container.translator::close,
                                    onHide = { hide(it.id, it.name) },
                                ),
                                translated,
                            )
                        }
                        return@ListAndPage
                    }
                    if (opened.startsWith(THREAD_PAGE)) {
                        val (thread, ahead) = opened.removePrefix(THREAD_PAGE).split('/')
                        val asked = remember(opened) { threadOf(thread.toInt(), ahead.toBoolean()) }
                        val read by container.thread.state.collectAsStateWithLifecycle()
                        // Rouverte par Android, ou retrouvée derrière une autre
                        LaunchedEffect(opened) { if (container.thread.state.value.talk?.item?.id != asked.id) container.thread.openTalk(asked) }
                        val shown = read.without(settings.hidden.keys)
                        val onMember = { id: Int -> openPerson(PersonKind.MEMBER, id) }
                        val feedActions = FeedActions(onMember = onMember, onLike = { container.thread.like(it) }, onLikers = { container.thread.openLikers(it) })
                        screens.SaveableStateProvider(pageKey(pages)) {
                            TalkScreen(shown.talk?.takeIf { it.item.id == asked.id } ?: Talk(asked, loading = true), now, parent ?: stringResource(section.label), feedActions, talkActions(container.thread, back), settings.spoilerShield, translation?.takeIf { it.language == language })
                        }
                        shown.likers?.let { likers ->
                            LikersSheet(likers, { member ->
                                container.thread.closeLikers()
                                onMember(member)
                            }, container.thread::moreLikers, container.thread::closeLikers)
                        }
                        return@ListAndPage
                    }
                    if (openedAnime == null) {
                        val (path, number) = opened.split('/')
                        val kind = PersonKind.entries.first { it.path == path }
                        val load = { container.person.open(kind, number.toInt(), opened) }
                        LaunchedEffect(opened) { load() }
                        val person by container.person.state.collectAsStateWithLifecycle()
                        // Son propre profil n'a ni abonnement ni message ; sans savoir qui elle est, rien non plus
                        val me by produceState<Int?>(null, opened, session.since) { if (session.connected && kind == PersonKind.MEMBER) value = container.me() }
                        val someone = person?.takeIf { it.page == opened }?.person?.takeIf { kind == PersonKind.MEMBER && (!session.connected || me != null && it.id != me) }
                        val met by container.member.state.collectAsStateWithLifecycle()
                        val bond = met?.takeIf { it.id == number.toInt() }
                        if (someone != null && session.connected) LifecycleResumeEffect(opened, session.since) {
                            container.member.open(someone.id)
                            onPauseOrDispose {}
                        }
                        val hearts by container.hearts.state.collectAsStateWithLifecycle()
                        val chat = bond?.chat
                        if (someone != null && chat != null && session.connected) {
                            BackHandler { container.member.closeChat() }
                            screens.SaveableStateProvider(pageKey(pages) + "-chat") {
                                ChatScreen(someone.name, someone.page, chat, now, ChatActions(container.member::closeChat, container.member::draft, container.member::keepPrivate, container.member::send, container.member::readChat, openTalk, context::openPage))
                            }
                            return@ListAndPage
                        }
                        screens.SaveableStateProvider(pageKey(pages)) { PersonScreen(
                            person?.takeIf { it.page == opened } ?: PersonState(opened, container.person.recent(opened)),
                            kind,
                            parent,
                            PersonActions(
                                onBack = back,
                                onRetry = load,
                                onOpen = context::openPage,
                                onAnime = { openEntry(aniListPage(it)) },
                                onPerson = openPerson,
                                onTranslate = { text, accepted -> container.translator.translate(opened, text, language, accepted) },
                                onKeepOriginal = container.translator::close,
                                bond = BondActions(container.member::follow, { container.member.open(number.toInt()) }, container.member::openChat).takeIf { someone != null && session.connected },
                                onLove = { like: Like -> container.hearts.press(opened, like) }.takeIf { session.connected },
                                onHide = someone?.let { member -> { on: Boolean -> hide(member.id, member.name.takeIf { on }) } },
                            ),
                            translated,
                            number.toInt() in settings.hidden,
                            bond,
                            hearts[opened],
                        ) }
                        return@ListAndPage
                    }
                    val state by container.page.state.collectAsStateWithLifecycle()
                    val hearts by container.hearts.state.collectAsStateWithLifecycle()
                    val origins by container.origins.state.collectAsStateWithLifecycle()
                    val around by container.around.state.collectAsStateWithLifecycle()
                    val entry = series.series?.find { it.id == openedAnime }
                    val busy = openedAnime in series.busy
                    val progress = entry?.progress ?: state?.takeIf { it.id == openedAnime }?.page?.listed?.progress ?: 0
                    LaunchedEffect(openedAnime, progress, around[openedAnime]?.next != null) { container.around.seek(openedAnime, progress) }
                    var changed by remember(openedAnime) { mutableStateOf(false) }
                    // L'entrée et le commentaire viennent de la fiche : relue après chaque changement
                    LaunchedEffect(busy) {
                        if (!busy && changed) {
                            container.page.open(openedAnime)
                            container.series.refresh()
                            container.lists.expire()
                            container.malLists.expire()
                            // Restée visible à côté, sur une tablette
                            if (beside && myLists && section == Section.WATCHING) listsReader.refresh()
                        }
                        changed = busy
                    }
                    // Relue aussi quand la série entre dans « Mes séries » ou en sort
                    LifecycleResumeEffect(openedAnime, session.since, malSession.since, entry != null) {
                        container.page.open(openedAnime)
                        container.around.open(openedAnime)
                        // Elle n'est pas à l'écran : une lecture par fiche ouverte ne servirait à rien
                        container.series.refresh(maxAge = LIST_BEHIND_MS)
                        onPauseOrDispose {}
                    }
                    screens.SaveableStateProvider(pageKey(pages)) { AnimeScreen(
                        (state?.takeIf { it.id == openedAnime } ?: AnimePageState(openedAnime, container.page.recent(openedAnime))).let { it.copy(page = it.page?.without(settings.hidden.keys)) },
                        entry,
                        busy,
                        series.notice?.takeIf { it.title == entry?.title || it.title == state?.page?.title },
                        now,
                        parent,
                        links,
                        AnimeActions(
                            onBack = back,
                            onRetry = { container.page.open(openedAnime) },
                            onAdd = { container.page.add(container.announced::plan) },
                            onEdit = container.series::edit,
                            onComment = { container.series.openNotes(it, session.connected) },
                            onEditEntry = { page -> page.ownEntry()?.let { container.series.openForm(SeriesForm(entry ?: Series(page.id, page.title, page.cover), it, page.episodes, session.connected, page.customLists.keys.toList(), format = series.pageFormat)) } },
                            onOrder = { showOrder(it.id, it.title) },
                            onSimilar = { container.similar.open(it.id, it.title, dismissed) },
                            onOpen = context::openPage,
                            onTranslate = { text, accepted -> container.translator.translate(opened, text, language, accepted) },
                            onKeepOriginal = container.translator::close,
                            onAnime = { openEntry(aniListPage(it)) },
                            onPerson = openPerson,
                            onTag = { tag -> openTag(tag, state?.takeIf { it.id == openedAnime }?.page?.details?.tags.orEmpty().map { it.name }) },
                            onLove = { like: Like -> container.hearts.press(opened, like) }.takeIf { session.connected },
                            onPlanOrigin = { id: Int -> container.origins.plan(id) }.takeIf { session.connected },
                            onDropOrigin = container.origins::drop,
                            onTalk = openThread,
                            onReview = {
                                pages = pages + "$CRITIQUE_PAGE$it/$openedAnime"
                                screens.removeState(pageKey(pages))
                            },
                            onFoot = { foot.intValue = it },
                        ),
                        translated,
                        remember(entry, finished, now) { entry?.resume(now, finished) },
                        series.format.takeIf { series.canRate },
                        hearts[opened],
                        origins,
                        around[openedAnime]?.without(settings.hidden.keys) ?: Around(),
                        settings.spoilerShield,
                    ) }
                }
                similar?.let { open ->
                    SimilarSheet(open, SimilarActions({ container.similar.open(open.id, open.title, dismissed) }, openEntry) { container.similar.add(it, container.announced::plan) }, container.similar::close)
                }
                order?.let { WatchOrderSheet(it, announced, OrderActions({ container.franchise.open(it.id, it.title) }, openEntry, container.announced::add), container.franchise::close) }
                // Au-dessus de toutes les sections : l'épisode part même si la personne change d'onglet
                Column(Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, -foot.intValue) }.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = sideMargin(), vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
                    // Hors ligne, un seul bandeau : AniList n'y est pour rien
                    if (online) BreatherBar()
                    if (update.step == UpdateStep.READY && !update.later) UpdateBar(container.updater::restart, container.updater::later)
                    series.undo?.let { UndoBar(it, container.series::undo) }
                }
            }
            if (following != null) NowPlayingBar(following, if (wide) Modifier.navigationBarsPadding() else Modifier) {
                select(Section.WATCHING)
                myLists = false
            }
            if (!wide) SectionBar(section, toCheck, select)
        }
    } }
    series.form?.let { form ->
        val remove = {
            container.series.closeForm()
            container.series.remove(form.series)
        }
        EntryFormSheet(form, series.notice, LocalDate.now(), EntryFormActions(container.series::changeForm, container.series::saveForm, remove, container.series::closeForm))
    }
    series.notes?.let { NotesDialog(it, container.series::saveNotes, container.series::closeNotes) }
}

/** Page d'un sujet du forum : son numéro, puis si la personne n'en est pas encore là. */
private const val THREAD_PAGE = "thread/"

/** Page d'une critique : son numéro, puis celui de l'anime. */
private const val CRITIQUE_PAGE = "review/"

/** Seul le numéro est connu : le reste est à lire. */
private fun threadOf(id: Int, ahead: Boolean) = FeedItem(id, 0, null, FeedAction.STATUS, null, 0, "", null, ahead = ahead, forum = true)

private fun personPage(kind: PersonKind, id: Int) = "https://anilist.co/${kind.path}/$id"

/** `null` : la fiche d'autre chose qu'un anime. */
private fun String.animeId(): Int? = takeIf { it.startsWith("anime/") }?.substringAfter('/')?.toIntOrNull()

/** Le même anime peut être ouvert deux fois à la suite d'un autre. */
private fun pageKey(pages: List<String>) = "page-${pages.size}-${pages.lastOrNull()}"

/** « Le pouls de Kai », avec ce qui attend encore pour chaque compte ouvert. */
@Composable
private fun pulseReport(container: AppContainer, history: List<Watched>, entries: EntryAnswers, animes: AnimeAnswers, aniList: Account, mal: Account, askBefore: Long): PulseReport {
    val pulses by container.pulseStore.data.collectAsStateWithLifecycle(emptyMap())
    val now by minuteClock()
    val zone = ZoneId.systemDefault()
    return remember(pulses, history, entries, animes, aniList, mal, askBefore, now) {
        val sends = listOf(Triple(Tracker.ANILIST, aniList, history), Triple(Tracker.MAL, mal, history.map { it.onMal() })).mapNotNull { (service, account, sent) ->
            account.openSince?.let { since -> service to Sends(sent.activity(entries, since, now, askBefore = askBefore) { animes.verdictOf(it.platform, it.series) }.waiting.size, sent.lastSent(since)) }
        }.toMap()
        PulseReport(Platform.entries.associateWith { (pulses[it] ?: Pulse()).with(history, it, now, zone) }, sends, now, zone)
    }
}

@Composable
private fun minuteClock(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        delay(CLOCK_MS)
        value = System.currentTimeMillis()
    }
}

/** Le calendrier dépend des séries en cours : il est relu quand l'une s'ajoute, et au retour sur l'écran. */
@Composable
private fun Agenda(container: AppContainer, series: SeriesState, settings: AppSettings, session: Account, service: Tracker, onSignIn: (Tracker) -> Unit, onOpen: (String) -> Unit) {
    val weeks by container.schedule.weeks.collectAsStateWithLifecycle()
    val announced by container.announced.state.collectAsStateWithLifecycle()
    val now by minuteClock()
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    // `null` : la semaine en cours, qui change d'elle-même le lundi
    var day by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val firstDay = WeekFields.of(LocalConfiguration.current.locales[0]).firstDayOfWeek
    val week = weekOf(day ?: today, firstDay)
    val start = { date: LocalDate -> date.atStartOfDay(zone).toInstant().toEpochMilli() }
    val ids = series.series?.mapNotNull { series -> series.id.takeIf { it > 0 } }?.toSet().orEmpty()
    val read = { force: Boolean -> container.schedule.refresh(ids, start(week.first()), start(week.last().plusDays(1)), force) }
    LifecycleResumeEffect(session) {
        container.series.refresh()
        container.announced.refresh()
        onPauseOrDispose {}
    }
    LifecycleResumeEffect(ids, week) {
        read(false)
        onPauseOrDispose {}
    }
    val shown = weeks[start(week.first())]
    ScheduleScreen(
        week = week,
        days = series.series?.let { if (ids.isEmpty()) emptyList() else shown?.releases?.byDay(week, it, settings.allDelays, zone) },
        today = today,
        failed = shown?.failed == true || series.failed,
        announced = announced,
        followed = Platform.entries.toSet() - settings.ignored,
        account = session,
        ScheduleActions(
            onWeek = { date -> day = date.takeUnless { today in weekOf(it, firstDay) } },
            onRetry = {
                container.series.refresh()
                container.announced.refresh()
                read(false)
            },
            onRefresh = { sequels ->
                if (sequels) container.announced.refresh(force = true) else {
                    container.series.refresh(force = true)
                    read(true)
                }
            },
            onOpen = onOpen,
            onSignIn = onSignIn,
            onDelay = { id, delay -> container.scope.launch { container.settingsStore.updateData { it.copy(delays = if (delay == null) it.delays - id else it.delays + (id to delay)) } } },
            onAdd = container.announced::add,
            onHide = container.announced::hide,
            onManga = { manga -> container.scope.launch { container.settingsStore.updateData { it.copy(manga = manga) } } },
        ),
        service,
        loading = series.loading || shown?.loading == true,
        manga = settings.manga,
    )
}

/** Ouvre l'application de la plateforme si elle prend ses liens, sinon le navigateur. */
private fun Context.openPage(url: String) = try {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
} catch (_: ActivityNotFoundException) {
    Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show()
}

private fun notificationSettings(context: Context) =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

/** L'image passe par le cache : l'application choisie n'a le droit de lire que ce fichier. */
private suspend fun Context.shareImage(image: ImageBitmap) {
    val file = File(cacheDir, "shared").resolve("synckai.png")
    withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        file.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    val uri = FileProvider.getUriForFile(this, "$packageName.shared", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    startActivity(Intent.createChooser(send, null))
}

private fun Context.shareText(text: String) =
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

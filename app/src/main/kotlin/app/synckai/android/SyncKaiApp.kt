package app.synckai.android

import app.synckai.android.data.GitHubReleases
import app.synckai.android.core.update.versionNumber
import app.synckai.android.service.AppUpdater
import app.synckai.android.service.ChoicesKeeper
import app.synckai.android.service.AniListChoices
import app.synckai.android.data.parseCast
import app.synckai.android.core.profile.AnimeCast
import kotlinx.coroutines.async
import app.synckai.android.core.list.ListAnime
import app.synckai.android.service.CritiqueReader
import app.synckai.android.service.AniListAround
import app.synckai.android.service.AroundReader
import app.synckai.android.service.OriginKeeper
import app.synckai.android.service.HeartKeeper
import app.synckai.android.service.AniListPages
import app.synckai.android.service.MembersReader
import app.synckai.android.service.MemberReader
import app.synckai.android.service.AniListMembers
import app.synckai.android.service.AniListDuo
import app.synckai.android.service.AutoCopy
import app.synckai.android.service.AutoCopyState
import app.synckai.android.service.PhoneFolders
import app.synckai.android.service.DuoReader
import app.synckai.android.core.profile.GuessGame
import app.synckai.android.data.parseVoice
import app.synckai.android.service.readSigned
import app.synckai.android.service.OwnBell
import app.synckai.android.service.KeptBell
import app.synckai.android.service.BellReader
import app.synckai.android.service.AniListBell
import app.synckai.android.core.list.BellKind
import app.synckai.android.core.list.BellItem
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.service.WidgetCache
import app.synckai.android.service.Widgets
import app.synckai.android.service.ListsReader
import app.synckai.android.service.MalFeedSource
import app.synckai.android.data.restoredFrom
import app.synckai.android.data.Backup
import app.synckai.android.data.backupOf
import app.synckai.android.service.BothLists
import app.synckai.android.service.bothAccounts
import app.synckai.android.service.ListComparer
import android.app.Application
import android.content.Context
import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.titlesOf
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Pulse
import app.synckai.android.core.tracking.Remembered
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListApi
import app.synckai.android.data.AniListCatalog
import app.synckai.android.data.AniListList
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Journal
import app.synckai.android.data.HiddenImage
import app.synckai.android.data.KeptAnswers
import app.synckai.android.data.forgetOldCovers
import coil3.ImageLoader
import coil3.SingletonImageLoader
import app.synckai.android.data.jsonStore
import app.synckai.android.data.MalAccount
import app.synckai.android.data.MalApi
import app.synckai.android.data.MalList
import app.synckai.android.data.OnDeviceTranslator
import app.synckai.android.data.parseFound
import app.synckai.android.data.Settings
import app.synckai.android.data.without
import app.synckai.android.data.withoutAccents
import app.synckai.android.service.AlertCache
import app.synckai.android.service.AlertJob
import app.synckai.android.service.aniListProfile
import app.synckai.android.service.AniListService
import app.synckai.android.service.AnimePageReader
import app.synckai.android.service.AnimeRecognizer
import app.synckai.android.service.AniListFeedSource
import app.synckai.android.service.AnimeSearch
import app.synckai.android.service.AnnouncedCache
import app.synckai.android.service.AnnouncedReader
import app.synckai.android.service.EntryFinder
import app.synckai.android.service.EpisodeAlerts
import app.synckai.android.service.FeedReader
import app.synckai.android.service.FranchiseReader
import app.synckai.android.service.ListSyncer
import app.synckai.android.service.MalService
import app.synckai.android.service.NetworkWatcher
import app.synckai.android.service.NowPlayingNotifier
import app.synckai.android.service.PersonReader
import app.synckai.android.service.ProfileReader
import app.synckai.android.service.readPublic
import app.synckai.android.service.RecoCache
import app.synckai.android.service.RecoReader
import app.synckai.android.service.ReleaseSchedule
import app.synckai.android.service.SeriesCache
import app.synckai.android.service.SeriesList
import app.synckai.android.service.SimilarReader
import app.synckai.android.service.SyncNotifier
import app.synckai.android.service.SynopsisTranslator
import app.synckai.android.service.ToRate
import app.synckai.android.service.TrackingCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

class SyncKaiApp : Application(), SingletonImageLoader.Factory {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.anime.start(container.tracking.nowPlaying)
        container.entries.start(container.tracking.nowPlaying, container.anime.answers, container.historyStore.data, container.session)
        container.list.start()
        container.nowPlayingNotifier.start(container)
        container.syncNotifier.start()
        container.sendWhenBackOnline()
        container.widgets.start()
        AlertJob.schedule(this)
    }

    override fun newImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context).components { add(HiddenImage) }.build()
}

private const val YEAR_FRESH_MS = 10 * 60_000L
private const val CAST_PAGE = 50

/** Objets partagés par l'interface et les deux services, qui vivent dans le même processus. */
class AppContainer(context: Context) {
    init {
        forgetOldCovers(context)
    }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    /** « Devine l'anime » du jour et la série en cours. */
    val guessStore = jsonStore(context, "guess.json", GuessGame.serializer(), GuessGame())
    val settingsStore = jsonStore(context, "settings.json", Settings.serializer(), Settings())
    val historyStore = jsonStore(context, "history.json", ListSerializer(Watched.serializer()), emptyList())

    private val history = historyStore.data.stateIn(scope, SharingStarted.Eagerly, null)

    /** `null` tant que les réglages ne sont pas lus : rien n'est suivi avant de savoir ce qui est autorisé. */
    val settings = settingsStore.data.stateIn(scope, SharingStarted.Eagerly, null)
    val journal = Journal(context) { settings.value?.diagnostic == true }
    val pulseStore = jsonStore(context, "pulse.json", MapSerializer(Platform.serializer(), Pulse.serializer()), emptyMap())
    /** Épisodes laissés avant la fin, pour « Pourquoi ? » seulement : rien ici ne part vers une liste. */
    val leftStore = jsonStore(context, "left.json", ListSerializer(Watched.serializer()), emptyList())
    val tracking = TrackingCoordinator(scope, settings, historyStore, jsonStore(context, "playing.json", ListSerializer(Remembered.serializer()), emptyList()), journal, pulseStore, leftStore)
    val network = NetworkWatcher(context)
    val updater = AppUpdater(context, scope, versionNumber(BuildConfig.VERSION_NAME), GitHubReleases) { version -> scope.launch { settingsStore.updateData { it.copy(refusedUpdate = version) } } }
    private val api = AniListApi { settings.value?.titles }
    val aniListPause = api.pausedUntil
    private val catalog = AniListCatalog(api)
    val anime = AnimeRecognizer(
        scope,
        jsonStore(context, "anime.json", MapSerializer(String.serializer(), AnimeAnswer.serializer()), emptyMap()),
        journal,
        tracking::animeSeries,
        catalog::search,
    )
    val entries = EntryFinder(
        scope,
        jsonStore(context, "entries.json", MapSerializer(String.serializer(), EntryAnswer.serializer()), emptyMap()),
        journal,
        catalog::answer,
    )
    /** Réponses et exclusions de la personne, `null` tant que tout n'est pas lu. */
    val animes = combine(anime.answers, entries.answers, settings) { answers, known, now ->
        if (answers == null || known == null || now == null) null else answers.without(now.excluded.keys, known)
    }.stateIn(scope, SharingStarted.Eagerly, null)
    val account = AniListAccount(scope, jsonStore(context, "account.json", Account.serializer(), Account()), journal)
    private val listApi = AniListList(api)
    private val malApi = MalApi()
    val malAccount = MalAccount(scope, jsonStore(context, "mal-account.json", Account.serializer(), Account()), malApi, journal)
    val malList = MalList(malAccount, malApi, listApi)

    /** Le plus ancien des comptes ouverts : ses épisodes ont besoin d'une fiche. */
    val session = combine(account.account, malAccount.account) { aniList, mal ->
        if (aniList == null || mal == null) null else listOf(aniList, mal).filter { it.connected }.minByOrNull { it.since } ?: aniList
    }
    private val aniListService = AniListService(account, listApi, journal)
    private val malService = MalService(malAccount.account, malList)
    val series = SeriesList(
        scope,
        jsonStore(context, "series.json", SeriesCache.serializer(), SeriesCache()),
        jsonStore(context, "mal-series.json", SeriesCache.serializer(), SeriesCache()),
        settings,
        aniListService,
        malService,
        journal,
        network.online,
    )
    val lists = ListsReader(scope, account.account, aniListService::lists)
    val malLists = ListsReader(scope, malAccount.account, malList::lists)
    private val kept = KeptAnswers(File(context.cacheDir, "anilist"))
    val schedule = ReleaseSchedule(scope, kept, journal, listApi::releases)
    val syncNotifier = SyncNotifier(context, this)
    val nowPlayingNotifier = NowPlayingNotifier(context)
    private val ownBell = OwnBell(jsonStore(context, "bell.json", KeptBell.serializer(), KeptBell()))
    private fun ring(new: List<BellItem>) {
        scope.launch { ownBell.add(new) }
    }
    val announced = AnnouncedReader(scope, jsonStore(context, "announced.json", AnnouncedCache.serializer(), AnnouncedCache()), account, listApi, malList, journal) { new ->
        ring(new.map { BellItem(it.id, BellKind.SEQUEL, System.currentTimeMillis(), anime = it.id, title = it.title, cover = it.cover) })
        syncNotifier.sequels(new)
    }
    val alerts = EpisodeAlerts(jsonStore(context, "alerts.json", AlertCache.serializer(), AlertCache()), session, series, schedule, journal) { new ->
        ring(new.map { BellItem(it.releaseId, BellKind.EPISODE, System.currentTimeMillis(), anime = it.series.id, title = it.series.title, cover = it.series.cover, episode = it.episode) })
        syncNotifier.episodes(new)
    }
    val page = AnimePageReader(
        scope,
        kept,
        journal,
        wroteAt = { maxOf(api.wroteAt, malApi.wroteAt) },
        fill = { malList.session?.takeIf { account.account.value?.connected != true }?.let { session -> { page -> malList.fill(session, page) } } },
    ) { id -> account.readPublic { listApi.page(it, id) } }
    val search = AnimeSearch(scope) { text, filters, page ->
        suspend fun find(words: String) = account.readPublic { listApi.find(it, words, filters, page) }?.let(::parseFound)
        // AniList range les accents à part : « pokémon » ne donne que deux titres mineurs, « pokemon » toute la série
        val plain = text.withoutAccents()
        val found = find(plain)
        if (plain == text || found == null || page > 1) found else found.copy(items = (found.items + find(text)?.items.orEmpty()).distinctBy { it.id })
    }
    val widgets = Widgets(context, this, jsonStore(context, "widget.json", WidgetCache.serializer(), WidgetCache()))
    private val feedSource = AniListFeedSource(account, listApi)
    val feed = FeedReader(scope, source = feedSource)

    /** La discussion ouverte depuis une fiche : le fil garde la sienne. */
    val thread = FeedReader(scope, source = feedSource)
    val critique = CritiqueReader(scope) { id -> account.readPublic { listApi.critique(it, id) } }
    val around = AroundReader(scope, AniListAround(account, listApi, feedSource::me))

    /** Numéro AniList de la personne, gardé après la première lecture ; `null` sans compte ou en cas d'échec. */
    suspend fun me(): Int? = feedSource.me()
    private val aniListBell = AniListBell(account, listApi, feedSource::me)
    val bell = BellReader(scope) {
        when {
            account.account.value?.connected == true -> aniListBell
            malAccount.account.value?.connected == true -> ownBell
            else -> null
        }
    }
    val malFeed = FeedReader(scope, source = MalFeedSource(malList))

    init {
        // Autre compte : son fil n'est plus à montrer. Pas depuis l'écran, qui l'effacerait à chaque rotation
        var before: Long? = null
        scope.launch { account.account.filterNotNull().map { it.since }.distinctUntilChanged().collect { since ->
            val previous = before
            before = since
            if (previous == null) return@collect
            feed.clear()
            thread.clear()
            around.clear()
            bell.clear()
            page.clear()
            member.clear()
            members.clear()
            person.clear()
            hearts.clear()
            origins.clear()
            choices.clear()
            // Gagnée avec la liste du compte précédent. Sans compte avant, elle vient d'une copie : nouveau téléphone
            if (previous != 0L) settingsStore.updateData { it.copy(outfit = null, seenOutfits = null) }
            guessStore.updateData { GuessGame() }
        } }
        // Les titres déjà lus sont dans l'ancienne langue
        scope.launch { settings.filterNotNull().map { it.titles }.distinctUntilChanged().drop(1).collect {
            api.expire()
            kept.clear()
            page.clear()
            // « À compléter » ne relit pas d'elle-même des listes déjà en mémoire
            if (lists.state.value.lists != null) lists.refresh(force = true) else lists.expire()
            series.expire().join()
            series.refresh(force = true)
        } }
        scope.launch { malAccount.account.filterNotNull().map { it.since }.distinctUntilChanged().drop(1).collect {
            malFeed.clear()
            bell.clear()
            ownBell.clear()
            page.clear()
        } }
    }

    val person = PersonReader(scope, { kind, id -> account.readPublic { listApi.person(it, kind, id) } }) { id -> account.readSigned { listApi.voice(it, id) }?.let(::parseVoice) }
    val translator = SynopsisTranslator(scope, OnDeviceTranslator, journal)
    val similar = SimilarReader(scope, account, listApi, journal)
    val reco = RecoReader(scope, jsonStore(context, "reco.json", RecoCache.serializer(), RecoCache()), account, listApi, journal, { settings.value?.hidden?.keys.orEmpty() }, announced::plan)
    val duo = DuoReader(scope, AniListDuo(account, listApi, feedSource::me))
    private val memberSource = AniListMembers(account, listApi, feedSource::me)
    val members = MembersReader(scope, memberSource)
    val member = MemberReader(scope, memberSource) {
        duo.forget()
        members.forget()
    }
    val franchise = FranchiseReader(scope, account, listApi, journal)
    val profile = ProfileReader(scope, account.account) { aniListProfile(it, account, listApi, journal) }
    private val pageSource = AniListPages(account, listApi)
    val choices = ChoicesKeeper(scope, AniListChoices(account, listApi))

    /** « Profil » montre les favoris. */
    val hearts = HeartKeeper(scope, pageSource) { profile.refresh(force = true) }
    val origins = OriginKeeper(scope, pageSource)
    val malProfile = ProfileReader(scope, malAccount.account, malList::profile)
    val list = ListSyncer(scope, historyStore, entries.answers, animes, settings, aniListService, malService, journal) { service, session, watched, entry, toRate ->
        val onAniList = service === aniListService
        series.expire().join()
        scope.launch { widgets.refresh() }
        if (onAniList && toRate) series.askScore(session, ToRate(entry.id, entry.title, entry.cover))
        // Une seule notification par épisode : celle d'AniList quand les deux comptes sont connectés
        if (onAniList || account.account.value?.connected != true) syncNotifier.saved(watched, entry, toRate && onAniList && settings.value?.ratingPrompt != false, service.name)
    }

    /** Écarts AniList ↔ MAL. */
    val compare = ListComparer(scope, bothAccounts(account.account, malAccount.account), BothLists(aniListService, malList, listApi) { series.expire() }, { result, source ->
        journal.log("écarts", "Alignement sur $source : ${result.updated} écrites, ${result.changed} ignorées, ${result.failed} échecs")
    })

    /** Attend que tout soit lu : `AlertJob` vient peut-être de lancer l'application. */
    suspend fun backup(): String =
        backupOf(settings.filterNotNull().first(), anime.answers.filterNotNull().first(), entries.answers.filterNotNull().first(), history.filterNotNull().first(), BuildConfig.VERSION_NAME, System.currentTimeMillis())

    val autoCopy = AutoCopy(scope, jsonStore(context, "auto-copy.json", AutoCopyState.serializer(), AutoCopyState()), PhoneFolders(context), ::backup)

    /** Ajoute le contenu du fichier à ce qui est déjà là. L'historique d'abord : aucun de ses épisodes ne part. */
    suspend fun restore(backup: Backup, withSettings: Boolean) {
        historyStore.updateData { it.restoredFrom(backup.history) }
        settingsStore.updateData { if (withSettings) it.restoredFrom(backup.settings) else it.copy(excluded = backup.settings.excluded + it.excluded) }
        anime.restore(backup.animes)
        entries.restore(backup.entries)
    }

    /** Retour du réseau : ce qui attendait part tout de suite, sans attendre le prochain essai. */
    fun sendWhenBackOnline() {
        scope.launch {
            network.online.drop(1).collect { online ->
                journal.log("réseau", if (online) "Réseau revenu" else "Hors ligne")
                if (!online) return@collect
                entries.retry()
                list.retry()
                series.refresh(force = true)
            }
        }
    }

    /** Dans la langue du moment. */
    fun nameChannels() {
        nowPlayingNotifier.nameChannels()
        syncNotifier.nameChannels()
        scope.launch { widgets.draw() }
    }

    /** « Ne plus synchroniser », depuis « Mes séries ». */
    fun exclude(id: Int, title: String) {
        scope.launch { settingsStore.updateData { it.copy(excluded = it.excluded + (id to title)) } }
    }

    /** « À compléter » : va au bout même si l'écran se ferme. `false` : rien n'a été écrit. */
    suspend fun fill(lists: ListsReader, id: Int, change: (ListAnime) -> ListAnime, write: suspend SeriesList.() -> Boolean): Boolean =
        scope.async { series.write().also { if (it) lists.amend(id, change) } }.await()

    /** Pour « Ton année en animes ». `null` en cas d'échec. */
    private var yearRead: Triple<Long, Long, List<YearEntry>>? = null

    /** Toute la liste, pour le bilan et la garde-robe. Relue après dix minutes, un changement de compte ou de la liste. */
    suspend fun readYear(): List<YearEntry>? {
        val session = account.account.value?.takeIf { it.connected } ?: return null
        val now = System.currentTimeMillis()
        yearRead?.let { (since, at, list) -> if (since == session.since && at > api.wroteAt && now - at in 0 until YEAR_FRESH_MS) return list }
        return aniListService.year(session)?.also { yearRead = Triple(session.since, now, it) }
    }

    private val casts = mutableMapOf<Int, AnimeCast>()

    /** Les voix et les studios de ces séries, gardés le temps de l'app. `null` si AniList ne répond pas : le bilan s'en passe. */
    suspend fun readCast(ids: List<Int>): List<AnimeCast>? {
        for (group in ids.filter { it !in casts }.chunked(CAST_PAGE)) {
            val read = account.readPublic { listApi.cast(it, group) }?.let(::parseCast) ?: return null
            read.forEach { casts[it.anime] = it }
        }
        return ids.mapNotNull { casts[it] }
    }

    /** Réactivée, une série est suivie dès le prochain épisode : ceux vus entre-temps ne partent pas. */
    fun reactivate(id: Int) {
        scope.launch {
            val titles = entries.answers.value.orEmpty().titlesOf(setOf(id)).keys
            list.skip(titles)
            settingsStore.updateData { it.copy(excluded = it.excluded - id) }
        }
    }

    fun reactivate(answer: AnimeAnswer) {
        scope.launch {
            list.skip(setOf(animeKey(answer.platform, answer.series)))
            anime.answer(answer.platform, answer.series, anime = true)
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as SyncKaiApp).container

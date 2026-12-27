package app.synckai.android

import android.app.Application
import android.content.Context
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.AniListCatalog
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Journal
import app.synckai.android.data.Settings
import app.synckai.android.data.jsonStore
import app.synckai.android.service.AnimeRecognizer
import app.synckai.android.service.EntryFinder
import app.synckai.android.service.NowPlayingNotifier
import app.synckai.android.service.TrackingCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

class SyncKaiApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.anime.start(container.tracking.nowPlaying)
        container.entries.start(container.tracking.nowPlaying, container.anime.answers)
        NowPlayingNotifier(this).start(container)
    }
}

/** Objets partagés par l'interface et les deux services, qui vivent dans le même processus. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settingsStore = jsonStore(context, "settings.json", Settings.serializer(), Settings())
    val historyStore = jsonStore(context, "history.json", ListSerializer(Watched.serializer()), emptyList())

    /** `null` tant que les réglages ne sont pas lus : rien n'est suivi avant de savoir ce qui est autorisé. */
    val settings = settingsStore.data.stateIn(scope, SharingStarted.Eagerly, null)
    val journal = Journal(context) { settings.value?.diagnostic == true }
    val tracking = TrackingCoordinator(scope, settings, historyStore, journal)
    private val catalog = AniListCatalog()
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
}

val Context.container: AppContainer get() = (applicationContext as SyncKaiApp).container

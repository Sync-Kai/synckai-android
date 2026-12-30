package app.synckai.android.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.synckai.android.R
import app.synckai.android.container
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.matching.of
import app.synckai.android.core.tracking.episodeOrNull
import app.synckai.android.core.tracking.seriesOrNull
import app.synckai.android.data.verdictOf
import app.synckai.android.ui.MainActivity
import app.synckai.android.ui.Section
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Réglages rapides : l'épisode en lecture. Un appui ouvre sa fiche, ou « En cours » si elle n'est pas connue. */
class NowPlayingTile : TileService() {
    private var reading: Job? = null

    override fun onStartListening() {
        val container = container
        container.tracking.refresh()
        reading?.cancel()
        reading = container.scope.launch {
            combine(container.tracking.nowPlaying, container.animes) { now, answers ->
                now?.takeIf { answers.orEmpty().verdictOf(it.platform, it.verdict.seriesOrNull()) != AnimeVerdict.NOT_ANIME }
            }.collect(::show)
        }
    }

    override fun onStopListening() {
        reading?.cancel()
    }

    private fun show(now: NowPlaying?) {
        val tile = qsTile ?: return
        // Ce que tu regardes ne se lit pas sur un écran verrouillé
        val text = now?.takeUnless { isLocked }?.let(container.nowPlayingNotifier::describe)
        tile.state = if (text?.playing == true) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = text?.title ?: getString(R.string.app_name)
        tile.subtitle = text?.run { this.text.ifEmpty { subText } }
        tile.updateTile()
    }

    override fun onClick() = if (isLocked) unlockAndRun(::openApp) else openApp()

    // L'ancienne forme n'est appelée qu'avant Android 14, qui n'a pas la nouvelle
    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openApp() {
        val now = container.tracking.nowPlaying.value
        val entry = now?.let { container.entries.answers.value.orEmpty().of(it.platform, it.verdict.seriesOrNull(), it.verdict.episodeOrNull())?.entry?.id }
        val intent = Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (entry != null && entry > 0) intent.putExtra(MainActivity.ANIME, entry) else intent.putExtra(MainActivity.SECTION, Section.WATCHING.name)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        else startActivityAndCollapse(intent)
    }
}

package app.synckai.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.synckai.android.AppContainer
import app.synckai.android.R
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.model.Reason
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.confidence
import app.synckai.android.core.tracking.episodeOrNull
import app.synckai.android.core.tracking.seriesOrNull
import app.synckai.android.data.verdictOf
import app.synckai.android.data.inLanguage
import app.synckai.android.ui.MainActivity
import app.synckai.android.ui.episodeText
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val CHANNEL = "now_playing"
private const val NOTIFICATION_ID = 1

/** Ce que montre la notification. */
data class NowPlayingText(val title: String, val text: String, val subText: String, val playing: Boolean)

/** Notification silencieuse de l'épisode en cours, tant qu'un lecteur est ouvert. */
class NowPlayingNotifier(private val app: Context) {
    private val context get() = app.inLanguage()
    private val manager = app.getSystemService(NotificationManager::class.java)

    fun nameChannels() {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
        )
    }

    fun start(container: AppContainer) {
        nameChannels()
        container.scope.launch {
            // Netflix vide sa session entre deux épisodes : la notification reste en place au lieu de clignoter
            container.tracking.nowPlaying.filterNot { it?.verdict?.reason == Reason.EMPTY_SESSION }
                .combine(container.settings.map { it?.notification == true }) { now, enabled -> now?.takeIf { enabled } }
                .combine(container.animes) { now, answers ->
                    now?.takeIf { answers.orEmpty().verdictOf(it.platform, it.verdict.seriesOrNull()) != AnimeVerdict.NOT_ANIME }?.let(::describe)
                }
                .distinctUntilChanged()
                .collect { if (it == null) manager.cancel(NOTIFICATION_ID) else manager.notify(NOTIFICATION_ID, build(it)) }
        }
    }

    fun describe(now: NowPlaying): NowPlayingText {
        val verdict = now.verdict
        val hint = when (verdict.reason) {
            Reason.EPISODE_NEVER_SHOWN, Reason.EPISODE_ENDED -> context.getString(R.string.hint_prime_show_controls)
            Reason.NO_SERIES -> if (now.needsSeriesPage) context.getString(R.string.hint_open_series_page) else ""
            else -> ""
        }
        val state = context.getString(
            when (verdict.confidence()) {
                Confidence.SURE -> R.string.confidence_sure
                Confidence.TO_CONFIRM -> R.string.confidence_to_confirm
                Confidence.UNKNOWN -> R.string.confidence_unknown
            },
        )
        return NowPlayingText(
            title = verdict.seriesOrNull() ?: context.getString(R.string.series_unknown),
            text = context.resources.episodeText(verdict.episodeOrNull()).ifEmpty { hint },
            subText = "${now.platform.label} · $state".let { if (now.playing) it else context.getString(R.string.notification_paused, it) },
            playing = now.playing,
        )
    }

    private fun build(content: NowPlayingText): Notification = Notification.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(context.getColor(R.color.sakura))
        .setContentTitle(content.title)
        .setContentText(content.text.ifEmpty { null })
        .setSubText(content.subText)
        .setOngoing(content.playing)
        .setShowWhen(false)
        // Ce que tu regardes ne s'affiche pas sur un écran verrouillé qui masque les contenus privés
        .setVisibility(Notification.VISIBILITY_PRIVATE)
        .setContentIntent(PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .build()
}

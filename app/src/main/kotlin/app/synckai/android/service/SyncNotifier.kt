package app.synckai.android.service

import kotlinx.coroutines.flow.map
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.synckai.android.AppContainer
import app.synckai.android.R
import app.synckai.android.core.list.NewEpisode
import app.synckai.android.core.list.Upcoming
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.sync.Doubt
import app.synckai.android.core.sync.Review
import app.synckai.android.core.sync.activity
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.verdictOf
import app.synckai.android.data.inLanguage
import app.synckai.android.ui.MainActivity
import app.synckai.android.ui.Section
import app.synckai.android.ui.episodeLabel
import app.synckai.android.ui.releaseText
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private const val CHANNEL = "synced"
private const val SEQUELS = "sequels"
private const val EPISODES = "episodes"
private const val SAVED = "saved"
private const val REVIEW = "review"
private const val UPDATED = "updated"

/** Au-delà, les épisodes sortis tiennent dans une seule notification, comme dans l'extension. */
private const val MAX_SINGLE = 3

/** Dit ce que devient un épisode terminé (ajouté à AniList, ou en attente d'une réponse), les épisodes sortis et les suites annoncées. Silencieux, comme l'épisode en cours. */
class SyncNotifier(private val app: Context, private val container: AppContainer) {
    private val context get() = app.inLanguage()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val enabled get() = container.settings.value?.syncNotification == true

    fun nameChannels() {
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.sync_channel), NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(SEQUELS, context.getString(R.string.sequel_channel), NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(EPISODES, context.getString(R.string.episode_channel), NotificationManager.IMPORTANCE_LOW))
    }

    fun start() {
        nameChannels()
        container.scope.launch {
            val started = System.currentTimeMillis()
            var shown = emptySet<Long>()
            combine(combine(container.historyStore.data, container.settings.filterNotNull().map { it.askBefore }.distinctUntilChanged(), ::Pair), container.entries.answers.filterNotNull(), container.animes.filterNotNull(), container.account.account.filterNotNull(), container.malAccount.account.filterNotNull()) { (history, askBefore), entries, animes, account, mal ->
                // Les cartes d'avant le démarrage ont déjà été annoncées. Sans série, il n'y a rien à répondre
                history.activity(entries, account.openSince, System.currentTimeMillis(), mal.openSince, askBefore) { animes.verdictOf(it.platform, it.series) }
                    .reviews.filter { it.watched.at >= started && it.doubt != Doubt.SERIES }
            }.distinctUntilChanged().collect { reviews ->
                val asked = reviews.mapTo(mutableSetOf()) { it.watched.at }
                (shown - asked).forEach { manager.cancel(REVIEW, it.hashCode()) }
                if (enabled) reviews.filter { it.watched.at !in shown }.forEach(::ask)
                shown = asked
            }
        }
    }

    /** `toRate` : la série vient de se terminer, sans note. */
    fun saved(watched: Watched, entry: EntryChoice, toRate: Boolean, service: String) {
        if (!enabled) return
        val title = if (toRate) context.getString(R.string.rate_question) else context.getString(R.string.sync_saved, service)
        show(SAVED, entry.id, title, context.resources.episodeLabel(watched), Section.ACTIVITY.takeIf { toRate })
    }

    /** Une notification pour une suite, une seule pour plusieurs. */
    fun sequels(new: List<Upcoming>) {
        if (container.settings.value?.sequelNotification != true) return
        val resources = context.resources
        val first = new.first()
        val (title, text) = if (new.size > 1) resources.getQuantityString(R.plurals.sequel_new, new.size, new.size) to new.joinToString { it.title }
        else resources.getString(R.string.sequel_new_title, first.title) to
            (first.sequelOf?.let { resources.getString(R.string.sequel_new_text, resources.releaseText(first), it) } ?: resources.releaseText(first))
        show(SEQUELS, first.id, title, text, Section.ACTIVITY, SEQUELS)
    }

    fun episodes(new: List<NewEpisode>) {
        if (container.settings.value?.episodeNotification != true) return
        val resources = context.resources
        if (new.size > MAX_SINGLE) {
            val titles = new.map { it.series.title }.distinct().joinToString()
            return show(EPISODES, new.last().releaseId, resources.getQuantityString(R.plurals.episode_new, new.size, new.size), titles, Section.AGENDA, EPISODES)
        }
        new.forEach { (id, series, episode) ->
            val platform = series.links.firstOrNull()?.platform?.label
            // L'heure de la plateforme est estimée
            val text = if (platform == null) resources.getString(R.string.episode_new_japan) else resources.getString(R.string.episode_new_platform, platform)
            show(EPISODES, id, resources.getString(R.string.episode_new_title, episode, series.title), text, Section.AGENDA, EPISODES)
        }
    }

    /** SyncKai vient de se mettre à jour, ce qui l'a fermé. */
    fun updated() = show(UPDATED, 0, context.getString(R.string.update_done), context.getString(R.string.update_done_text), null)

    private fun ask(review: Review) =
        show(REVIEW, review.watched.at.hashCode(), context.getString(R.string.sync_to_check), context.resources.episodeLabel(review.watched), Section.ACTIVITY)

    private fun show(tag: String, id: Int, title: String, text: String, section: Section?, channel: String = CHANNEL) {
        val open = Intent(context, MainActivity::class.java).apply { if (section != null) putExtra(MainActivity.SECTION, section.name) }
        manager.notify(
            tag,
            id,
            Notification.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(context.getColor(R.color.sakura))
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(PendingIntent.getActivity(context, section?.ordinal?.plus(1) ?: 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .build(),
        )
    }
}

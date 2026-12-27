package app.synckai.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.synckai.android.AppContainer
import app.synckai.android.R
import app.synckai.android.core.list.Upcoming
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.sync.Doubt
import app.synckai.android.core.sync.Review
import app.synckai.android.core.sync.activity
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.verdictOf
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
private const val SAVED = "saved"
private const val REVIEW = "review"

/** Dit ce que devient un épisode terminé (ajouté à AniList, ou en attente d'une réponse), et les suites annoncées. Silencieux, comme l'épisode en cours. */
class SyncNotifier(private val context: Context, private val container: AppContainer) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val enabled get() = container.settings.value?.syncNotification == true

    fun start() {
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.sync_channel), NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(SEQUELS, context.getString(R.string.sequel_channel), NotificationManager.IMPORTANCE_LOW))
        container.scope.launch {
            val started = System.currentTimeMillis()
            var shown = emptySet<Long>()
            combine(container.historyStore.data, container.entries.answers.filterNotNull(), container.animes.filterNotNull(), container.account.account.filterNotNull()) { history, entries, animes, account ->
                if (!account.connected) return@combine emptyList()
                // Les cartes d'avant le démarrage ont déjà été annoncées. Sans série, il n'y a rien à répondre
                history.activity(entries, account.since, System.currentTimeMillis()) { animes.verdictOf(it.platform, it.series) }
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
    fun saved(watched: Watched, entry: EntryChoice, toRate: Boolean) {
        if (!enabled) return
        val title = context.getString(if (toRate) R.string.rate_question else R.string.sync_saved)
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
                .setContentIntent(PendingIntent.getActivity(context, if (section == null) 0 else 1, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .build(),
        )
    }
}

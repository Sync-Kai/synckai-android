package app.synckai.android.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.RemoteViews
import androidx.datastore.core.DataStore
import app.synckai.android.AppContainer
import app.synckai.android.container
import app.synckai.android.core.list.Release
import app.synckai.android.core.list.WIDGET_AFTER_MS
import app.synckai.android.core.list.WIDGET_BEFORE_MS
import app.synckai.android.core.list.widgetPlan
import app.synckai.android.data.inLanguage
import app.synckai.android.ui.WidgetContent
import app.synckai.android.ui.WidgetSize
import app.synckai.android.ui.widgetSizes
import app.synckai.android.ui.widgetViews
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Scale
import coil3.toBitmap
import coil3.transform.RoundedCornersTransformation
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import java.time.ZoneId

private const val REDRAW = "app.synckai.android.REDRAW"

/** Âge de la liste et du calendrier qui suffit au widget. */
private const val FRESH_MS = 3 * 3_600_000L

/** Android arrête un récepteur après 10 secondes. */
private const val RECEIVER_MS = 8_000L

/** Calendrier lu pour le widget. `releases` : `null` tant que rien n'a été lu. */
@Serializable
data class WidgetCache(val at: Long = 0, val seriesIds: Set<Int> = emptySet(), val releases: List<Release>? = null)

class SyncKaiWidget : AppWidgetProvider() {
    /** Posé, redimensionné, téléphone redémarré, ou l'heure d'un épisode. */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != AppWidgetManager.ACTION_APPWIDGET_UPDATE && intent.action != AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED && intent.action != REDRAW) return
        val container = context.container
        val pending = goAsync()
        val work = container.scope.launch {
            container.widgets.draw()
            container.widgets.refresh()
        }
        container.scope.launch {
            withTimeoutOrNull(RECEIVER_MS) { work.join() }
            pending?.finish()
        }
    }
}

/** Dessine les widgets posés sur l'écran d'accueil, et donne le même contenu à l'écran de veille. Sans l'un ni l'autre, rien n'est lu ni gardé. */
class Widgets(private val app: Context, private val container: AppContainer, private val store: DataStore<WidgetCache>) {
    private val manager = AppWidgetManager.getInstance(app)
    private val drawing = Mutex()
    private val ids get() = manager.getAppWidgetIds(ComponentName(app, SyncKaiWidget::class.java)).sorted()

    /** Ce qui change dans SyncKai se voit tout de suite. */
    fun start() {
        container.scope.launch {
            combine(container.series.state.map { it.series }, container.settings.filterNotNull().map { it.allDelays to it.preferred }, container.session.map { it?.connected }) { series, settings, connected -> Triple(series, settings, connected) }
                .distinctUntilChanged().collect { draw() }
        }
    }

    /** Relit la liste et le calendrier s'ils datent, puis redessine. */
    suspend fun refresh() {
        if (ids.isEmpty()) return
        read()
        draw()
    }

    /** Relit la liste et le calendrier s'ils datent. */
    suspend fun read() {
        container.settings.filterNotNull().first()
        if (container.session.filterNotNull().first().connected) {
            val now = System.currentTimeMillis()
            // Le calendrier ne connaît que les fiches d'AniList
            val series = container.series.current(FRESH_MS)?.mapTo(HashSet()) { it.id }?.filterTo(HashSet()) { it > 0 }
            val cache = store.data.first()
            if (series != null && (now - cache.at !in 0 until FRESH_MS || !cache.seriesIds.containsAll(series))) {
                val releases = if (series.isEmpty()) emptyList() else container.schedule.read(series, now - WIDGET_BEFORE_MS, now + WIDGET_AFTER_MS)
                if (releases != null) store.updateData { WidgetCache(now, series, releases) }
            }
        }
    }

    /** Ce qu'il y a à montrer d'après la dernière lecture. */
    suspend fun content(now: Long, zone: ZoneId): WidgetContent {
        val settings = container.settings.filterNotNull().first()
        if (!container.session.filterNotNull().first().connected) return WidgetContent.SignedOut
        val releases = store.data.first().releases
        val series = container.series.current(Long.MAX_VALUE)
        return if (releases == null || series == null) WidgetContent.Loading else WidgetContent.Ready(releases.widgetPlan(series, settings.allDelays, now, zone))
    }

    suspend fun draw() = drawing.withLock {
        val placed = ids
        if (placed.isEmpty()) return@withLock
        val context = app.inLanguage()
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val content = content(now, zone)
        var index = 0
        for (id in placed) {
            val (portrait, landscape) = manager.getAppWidgetOptions(id).sizes()
            val rank = if (portrait.large) 0 else index++
            suspend fun views(size: WidgetSize) = widgetViews(context, size, rank, content, now, zone, ::cover)
            // L'écran d'accueil choisit selon son sens, sans rappeler SyncKai quand il tourne. Deux dessins restent loin de la limite de poids d'Android
            manager.updateAppWidget(id, RemoteViews(views(landscape), views(portrait)))
        }
        // Sans réveiller le téléphone : un écran éteint n'a pas besoin d'être à l'heure
        if (content is WidgetContent.Ready) app.getSystemService(AlarmManager::class.java).set(
            AlarmManager.RTC,
            content.plan.changesAt,
            PendingIntent.getBroadcast(app, 0, Intent(app, SyncKaiWidget::class.java).setAction(REDRAW), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
    }

    private fun Bundle.sizes() = widgetSizes(
        minWidth = getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
        maxWidth = getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
        minHeight = getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
        maxHeight = getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
    )

    private suspend fun cover(url: String, width: Int, height: Int, radius: Int): Bitmap? {
        val request = ImageRequest.Builder(app).data(url).size(width, height).scale(Scale.FILL)
            // L'écran d'accueil ne sait pas lire une image gardée par la carte graphique
            .allowHardware(false)
            .transformations(RoundedCornersTransformation(radius.toFloat())).build()
        return (app.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
    }
}

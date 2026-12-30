package app.synckai.android.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.net.toUri
import app.synckai.android.R
import app.synckai.android.core.list.WidgetCard
import app.synckai.android.core.list.WidgetPlan
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import androidx.core.graphics.createBitmap

private const val OPEN = "app.synckai.android.OPEN"
private const val EVENING = 18

/** En dp. */
private const val SMALL_WIDTH = 200
private const val LARGE_HEIGHT = 260
private const val WATCH_HEIGHT = 150
private const val TWO_LINES_HEIGHT = 172
private const val PADDING = 24
private const val KAI_ABOVE = 32
private const val LARGE_HEADER = 48
private const val ROW = 68
private const val COVER_RATIO = 84f / 119

/** Place donnée au widget, en dp. */
data class WidgetSize(val width: Int, val height: Int, val large: Boolean = width >= SMALL_WIDTH && height >= LARGE_HEIGHT) {
    val small get() = width < SMALL_WIDTH
}

/**
 * Place en portrait, puis en paysage, d'après les bornes d'Android : la plus petite largeur va avec la plus grande hauteur, et
 * l'inverse. Celle du moyen quand l'écran d'accueil ne dit rien (0).
 */
fun widgetSizes(minWidth: Int, maxWidth: Int, minHeight: Int, maxHeight: Int): Pair<WidgetSize, WidgetSize> {
    val portrait = WidgetSize(minWidth.takeIf { it > 0 } ?: 320, maxHeight.takeIf { it > 0 } ?: 160)
    val landscape = WidgetSize(maxWidth.takeIf { it > 0 } ?: portrait.width, minHeight.takeIf { it > 0 } ?: portrait.height)
    // Un grand le reste une fois couché, tant que deux rangées y tiennent
    return portrait to if (portrait.large && landscape.height >= LARGE_HEADER + 2 * ROW) landscape.copy(large = true) else landscape
}

/** Sans plan, ce qu'il y a à dire à la place. */
sealed interface WidgetContent {
    /** Aucun compte connecté. */
    data object SignedOut : WidgetContent
    data object Loading : WidgetContent
    data class Ready(val plan: WidgetPlan) : WidgetContent
}

/** Affiche aux coins arrondis, tailles en pixels ; `null` si elle ne se charge pas. */
typealias CoverLoader = suspend (url: String, width: Int, height: Int, radius: Int) -> Bitmap?

/**
 * Le widget : petit (une série), moyen (la prochaine sortie) ou grand (la semaine) selon sa place. Android le dessine chez
 * l'écran d'accueil, d'où des vues classiques et la police du téléphone. `index` : rang parmi les petits et moyens posés, qui montrent
 * chacun une autre série.
 */
suspend fun widgetViews(context: Context, size: WidgetSize, index: Int, content: WidgetContent, now: Long, zone: ZoneId, load: CoverLoader): RemoteViews =
    WidgetPainter(context, size, now, zone, load).paint(index, content)

private class WidgetPainter(private val context: Context, private val size: WidgetSize, private val now: Long, private val zone: ZoneId, private val load: CoverLoader) {
    private val locale = context.resources.configuration.locales[0]
    private val lavender = context.getColor(R.color.widget_lavender)
    private val mint = context.getColor(R.color.widget_mint)
    private val home = open(0)

    suspend fun paint(index: Int, content: WidgetContent): RemoteViews = when (content) {
        WidgetContent.SignedOut -> message(R.drawable.kai, context.getString(R.string.app_name), context.getString(R.string.widget_connect))
        WidgetContent.Loading -> message(R.drawable.kai, context.getString(R.string.app_name), context.getString(R.string.schedule_loading))
        is WidgetContent.Ready -> {
            val plan = content.plan
            val cards = plan.today + plan.others
            when {
                size.large && plan.week.isNotEmpty() -> large(plan)
                size.large && plan.others.any { it.toSee > 0 } -> catchUp(plan.others.filter { it.toSee > 0 })
                // Les jours calmes, le premier moyen le dit au lieu de rappeler un retard
                cards.isEmpty() || (!size.small && index == 0 && plan.today.isEmpty()) -> quiet(plan)
                size.small -> small(cards[index % cards.size])
                else -> medium(cards[index % cards.size])
            }
        }
    }

    private fun quiet(plan: WidgetPlan): RemoteViews {
        val next = plan.next
        return message(R.drawable.kai_asleep, context.getString(R.string.widget_quiet), nextText(context, next, now, zone), if (next == null) home else open(next.series.id))
    }

    private fun message(kai: Int, title: String, text: String, onClick: PendingIntent = home) =
        RemoteViews(context.packageName, if (size.small) R.layout.widget_message_small else R.layout.widget_message).apply {
            setImageViewResource(R.id.widget_kai, kai)
            setTextViewText(R.id.widget_title, title)
            setTextViewText(R.id.widget_text, text)
            setOnClickPendingIntent(android.R.id.background, onClick)
        }

    private suspend fun small(card: WidgetCard) = RemoteViews(context.packageName, R.layout.widget_small).apply {
        cover(card, size.width.px, size.height.px, 24)
        heading(card)
    }

    private suspend fun medium(card: WidgetCard) = RemoteViews(context.packageName, R.layout.widget_medium).apply {
        val soon = card.soon(now)
        setViewVisibility(R.id.widget_kai, if (soon) View.VISIBLE else View.GONE)
        setViewPadding(R.id.widget_holder, 0, if (soon) KAI_ABOVE.px else 0, 0, 0)
        val height = (size.height - PADDING - if (soon) KAI_ABOVE else 0).coerceAtLeast(1)
        cover(card, (height * COVER_RATIO).roundToInt().px, height.px, 10)
        heading(card)
        setImageViewResource(R.id.widget_icon, if (card.out) R.drawable.ic_check else R.drawable.ic_clock)
        setInt(R.id.widget_icon, "setColorFilter", if (card.out) mint else lavender)
        setTextViewText(R.id.widget_episode, context.getString(R.string.episode_number, card.episode))
        val episodes = card.series.episodes
        setViewVisibility(R.id.widget_progress, if (episodes == null) View.GONE else View.VISIBLE)
        if (episodes != null) setProgressBar(R.id.widget_progress, episodes, card.series.progress, false)
        val link = card.series.links.firstOrNull()?.takeIf { card.out && size.height >= WATCH_HEIGHT }
        setViewVisibility(R.id.widget_watch, if (link == null) View.GONE else View.VISIBLE)
        setInt(R.id.widget_title, "setMaxLines", if (size.height < TWO_LINES_HEIGHT) 1 else 2)
        if (link != null) setOnClickPendingIntent(R.id.widget_watch, activity(Intent(Intent.ACTION_VIEW, link.url.toUri()), card.series.id))
    }

    private suspend fun large(plan: WidgetPlan) = RemoteViews(context.packageName, R.layout.widget_large).apply {
        setTextViewText(R.id.widget_count, context.resources.getQuantityString(R.plurals.widget_releases, plan.week.size, plan.week.size))
        setOnClickPendingIntent(android.R.id.background, home)
        // L'écran d'accueil garde les rangées du dessin précédent
        removeAllViews(R.id.widget_rows)
        var day: String? = null
        for (card in plan.week.take(((size.height - LARGE_HEADER) / ROW).coerceAtLeast(1))) {
            val at = local(card.at)
            val name = at.format(DateTimeFormatter.ofPattern("EEE d", locale)).replaceFirstChar { it.titlecase(locale) }
            addView(R.id.widget_rows, RemoteViews(context.packageName, R.layout.widget_row).apply {
                // Une fois par jour
                setTextViewText(R.id.widget_day, if (name == day) "" else name)
                cover(card, 36.px, 51.px, 6)
                setTextViewText(R.id.widget_title, card.series.title)
                setTextViewText(R.id.widget_episode, context.getString(R.string.episode_number, card.episode))
                setTextViewText(R.id.widget_when, if (card.out) context.getString(R.string.widget_available) else at.format(clock))
                setTextColor(R.id.widget_when, if (card.out) mint else lavender)
                setOnClickPendingIntent(R.id.widget_row, open(card.series.id))
            })
            day = name
        }
    }

    /** Grand widget d'une semaine sans sortie : ce qui reste à voir, plutôt qu'une carte vide. */
    private suspend fun catchUp(cards: List<WidgetCard>) = RemoteViews(context.packageName, R.layout.widget_large).apply {
        setTextViewText(R.id.widget_title, context.getString(R.string.widget_quiet))
        setTextViewText(R.id.widget_count, "")
        setOnClickPendingIntent(android.R.id.background, home)
        removeAllViews(R.id.widget_rows)
        for (card in cards.take(((size.height - LARGE_HEADER) / ROW).coerceAtLeast(1))) addView(R.id.widget_rows, RemoteViews(context.packageName, R.layout.widget_row).apply {
            setViewVisibility(R.id.widget_day, View.GONE)
            cover(card, 36.px, 51.px, 6)
            setTextViewText(R.id.widget_title, card.series.title)
            setTextViewText(R.id.widget_episode, context.getString(R.string.episode_number, card.episode))
            // Court : la place est pour le titre
            setTextViewText(R.id.widget_when, context.resources.getQuantityString(R.plurals.widget_to_see_short, card.toSee, card.toSee))
            setContentDescription(R.id.widget_when, context.resources.getQuantityString(R.plurals.widget_to_see, card.toSee, card.toSee))
            setTextColor(R.id.widget_when, mint)
            setOnClickPendingIntent(R.id.widget_row, open(card.series.id))
        })
    }

    /** Moment, titre et appui, communs au petit et au moyen. */
    private fun RemoteViews.heading(card: WidgetCard) {
        val soon = card.soon(now)
        setViewVisibility(R.id.widget_when, if (soon) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.widget_countdown, if (soon) View.VISIBLE else View.GONE)
        if (soon) {
            setChronometerCountDown(R.id.widget_countdown, true)
            setChronometer(R.id.widget_countdown, SystemClock.elapsedRealtime() + card.at - now, context.getString(R.string.widget_in), true)
        }
        val text = when {
            card.toSee > 0 -> context.resources.getQuantityString(R.plurals.widget_to_see, card.toSee, card.toSee)
            card.out -> context.getString(R.string.widget_available)
            else -> time(card.at)
        }
        setTextViewText(R.id.widget_when, text)
        setTextColor(R.id.widget_when, if (card.out) mint else lavender)
        setTextViewText(R.id.widget_title, card.series.title)
        setOnClickPendingIntent(android.R.id.background, open(card.series.id))
    }

    private suspend fun RemoteViews.cover(card: WidgetCard, width: Int, height: Int, radius: Int) {
        // Transparente, elle garde sa place
        val image = card.series.cover?.let { load(it, width, height, radius.px) } ?: createBitmap(width, height, Bitmap.Config.ALPHA_8)
        setImageViewBitmap(R.id.widget_cover, image)
    }

    private val clock = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)

    private fun time(at: Long) = releaseTime(context, at, now, zone)

    private fun local(at: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone)

    private val Int.px get() = (this * context.resources.displayMetrics.density).roundToInt()

    /** La fiche de la série ; SyncKai seul si AniList ne la connaît pas (numéro négatif). */
    private fun open(id: Int) = activity(Intent(context, MainActivity::class.java).setAction(OPEN).putExtra(MainActivity.ANIME, id), id)

    private fun activity(intent: Intent, code: Int) = PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

/** « Ce soir à 19:00 », « Demain à 7:00 », « Vendredi à 18:30 ». */
private fun releaseTime(context: Context, at: Long, now: Long, zone: ZoneId): String {
    val locale = context.resources.configuration.locales[0]
    fun local(at: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone)
    val time = local(at)
    val today = local(now).toLocalDate()
    val hour = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    return when (time.toLocalDate()) {
        today -> context.getString(if (time.hour >= EVENING) R.string.widget_tonight else R.string.widget_today, hour)
        today.plusDays(1) -> context.getString(R.string.widget_tomorrow, hour)
        else -> context.getString(R.string.widget_day, time.format(DateTimeFormatter.ofPattern("EEEE", locale)).replaceFirstChar { it.titlecase(locale) }, hour)
    }
}

/** La prochaine sortie, quel que soit son jour. */
internal fun nextText(context: Context, next: WidgetCard?, now: Long, zone: ZoneId): String {
    if (next == null) return context.getString(R.string.widget_no_release)
    val locale = context.resources.configuration.locales[0]
    val time = releaseTime(context, next.at, now, zone).let { text -> if (locale.language == "de") text else text.replaceFirstChar { it.lowercase(locale) } }
    return context.getString(R.string.widget_next, next.series.title, next.episode, time)
}

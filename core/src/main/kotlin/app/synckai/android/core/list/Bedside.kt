package app.synckai.android.core.list

import java.time.Instant
import java.time.ZoneId

/** Heures entre lesquelles un réveil est celui du matin, et sans réveil, celles où la nuit finit et commence. */
private val WAKING = 4..10
private const val MORNING = 7
private const val NIGHT = 23
private const val NOON = 12

private const val DAWN_MS = 20 * 60_000L

/** Affiches que le ciel peut porter sans se couvrir. */
private const val MOST = 8

enum class SkyTime { NIGHT, DAWN, DAY }

/** Le ciel de l'écran de veille. `light` : du noir (0) au plein jour (1). */
data class Sky(val time: SkyTime, val light: Float)

/**
 * `alarm` : prochain réveil du téléphone ; `rang` : le dernier passé, car Android ne donne plus alors que celui du lendemain ;
 * `dawn` : le jour se lève avant le réveil. Un réveil de l'après-midi ne fait pas revenir la nuit.
 */
fun sky(now: Long, alarm: Long?, rang: Long?, dawn: Boolean, zone: ZoneId): Sky {
    fun local(at: Long) = Instant.ofEpochMilli(at).atZone(zone)
    val time = local(now)
    fun thisMorning(at: Long?) = at?.takeIf { local(it).toLocalDate() == time.toLocalDate() && local(it).hour in WAKING }
    val night = Sky(SkyTime.NIGHT, 0f)
    val day = Sky(SkyTime.DAY, 1f)
    if (time.hour >= NIGHT) return night
    if (time.hour >= NOON || thisMorning(rang)?.let { it <= now } == true) return day
    val wake = thisMorning(alarm)?.takeIf { it > now } ?: return if (time.hour < MORNING) night else day
    return if (dawn && wake - now <= DAWN_MS) Sky(SkyTime.DAWN, 1f - (wake - now).toFloat() / DAWN_MS) else night
}

/** Un épisode du jour. `place` : la sienne sur l'arc, de 7 h (0) à minuit (1). */
data class SkyCard(val card: WidgetCard, val place: Float)

fun skyPlace(at: Long, zone: ZoneId): Float {
    val time = Instant.ofEpochMilli(at).atZone(zone).toLocalTime()
    return ((time.toSecondOfDay() / 3600f - MORNING) / (24 - MORNING)).coerceIn(0f, 1f)
}

/** Le même plan vu à une autre heure, pour un aperçu : ce qui est déjà sorti, et le prochain, en dépendent. */
fun WidgetPlan.at(now: Long) = copy(week = week.map { it.copy(out = it.at <= now) })

/** Les épisodes du jour, une affiche par série, celles déjà sorties comprises tant qu'elles ne sont pas vues. */
fun WidgetPlan.skyCards(now: Long, zone: ZoneId): List<SkyCard> {
    fun day(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    return week.filter { day(it.at) == day(now) }.distinctBy { it.series.id }.take(MOST).map { SkyCard(it, skyPlace(it.at, zone)) }
}

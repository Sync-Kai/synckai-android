package app.synckai.android.ui

import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.util.ULocale
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Pulse
import app.synckai.android.data.Settings
import app.synckai.android.service.Permissions
import app.synckai.android.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val HOUR_MS = 3_600_000L

/** Envois vers un compte : épisodes en attente, et date du dernier écrit dans la liste. */
class Sends(val waiting: Int = 0, val last: Long? = null)

/** Ce que montre « Le pouls de Kai ». `sends` : comptes connectés seulement. */
class PulseReport(val platforms: Map<Platform, Pulse> = emptyMap(), val sends: Map<Tracker, Sends> = emptyMap(), val now: Long = System.currentTimeMillis(), val zone: ZoneId = ZoneId.systemDefault()) {
    internal fun lost(settings: Settings): List<Platform> = Platform.entries.filter { it !in settings.ignored && platforms[it]?.lost == true }

    internal fun isFine(settings: Settings, permissions: Permissions, profiles: List<ServiceProfile>): Boolean =
        permissions.all && lost(settings).isEmpty() && profiles.none { it.account.expired } && sends.values.none { it.waiting > 0 }
}

@Composable
internal fun PulsePage(report: PulseReport, settings: Settings, permissions: Permissions, profiles: List<ServiceProfile>, onOpen: (Page) -> Unit) {
    val fine = report.isFine(settings, permissions, profiles)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Kai(if (fine) KaiFace.CONTENT else KaiFace.SEARCHING, Modifier.size(64.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(stringResource(if (fine) R.string.pulse_ok else R.string.pulse_trouble), style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(R.string.pulse_text))
        }
    }
    report.lost(settings).forEach { LostPlatform(it) }
    SectionTitle(stringResource(R.string.pulse_episodes))
    SettingsCard {
        Text(stringResource(R.string.pulse_two_weeks), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.End).padding(top = 8.dp, end = 12.dp))
        Platform.entries.filter { it !in settings.ignored }.forEachIndexed { index, platform ->
            if (index > 0) RowDivider()
            PlatformPulse(platform, report.platforms[platform] ?: Pulse(), report)
        }
    }
    SettingsCard {
        SettingsRow(
            stringResource(Page.PERMISSIONS.title),
            stringResource(if (permissions.all) R.string.settings_permissions_all else R.string.settings_permissions_missing),
            if (permissions.all) R.drawable.ic_check else R.drawable.ic_triangle,
            if (permissions.all) Palette.Mint else Palette.Butter,
        ) { onOpen(Page.PERMISSIONS) }
        val shown = profiles.filter { it.account.connected || it.account.expired }
        shown.forEach { profile ->
            RowDivider()
            val sends = report.sends[profile.service] ?: Sends()
            val last = sends.last
            val blocked = profile.account.expired || sends.waiting > 0
            val text = when {
                profile.account.expired -> stringResource(R.string.pulse_reconnect)
                sends.waiting > 0 -> pluralStringResource(R.plurals.pulse_waiting, sends.waiting, sends.waiting)
                last != null -> stringResource(R.string.pulse_sent, moment(last, report.now, report.zone))
                else -> stringResource(R.string.pulse_never_sent)
            }
            SettingsRow(profile.service.label, text, if (blocked) R.drawable.ic_triangle else R.drawable.ic_check, if (blocked) Palette.Butter else Palette.Mint) { onOpen(Page.ACCOUNTS) }
        }
        if (shown.isEmpty()) {
            RowDivider()
            SettingsRow(stringResource(Page.ACCOUNTS.title), stringResource(R.string.settings_no_account), R.drawable.ic_user, Palette.Muted) { onOpen(Page.ACCOUNTS) }
        }
    }
}

/** L'état est dit par l'icône et le texte, jamais par la couleur seule. */
@Composable
private fun PlatformPulse(platform: Platform, pulse: Pulse, report: PulseReport) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    val seenAt = pulse.seenAt
    val missed = pulse.missed.size
    val (icon, tone) = when {
        pulse.lost -> R.drawable.ic_triangle to Palette.Butter
        seenAt != null -> R.drawable.ic_check to Palette.Mint
        else -> R.drawable.ic_minus to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val text = when {
        pulse.lost || (seenAt == null && missed > 0) -> pluralStringResource(R.plurals.pulse_missed, missed, missed)
        seenAt != null -> LocalConfiguration.current.locales[0].let { locale -> moment(seenAt, report.now, report.zone).replaceFirstChar { it.titlecase(locale) } }
        else -> stringResource(R.string.pulse_none)
    }
    PlatformLogo(platform, 24.dp)
    Column(Modifier.weight(1f)) {
        Text(platform.label, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallIcon(icon, null, 12.dp, tone)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Beats(pulse.beats(report.now, report.zone), tone)
}

/** Un battement, dans une case de 9 sur 30 dont la ligne est à 18. */
private val BEAT = listOf(2f to 18f, 3.5f to 6f, 6f to 24f, 8f to 18f)

@Composable
private fun Beats(days: List<Boolean>, tone: Color) {
    val label = stringResource(R.string.pulse_days, days.count { it })
    Canvas(Modifier.size(126.dp, 30.dp).semantics { contentDescription = label }) {
        val unit = size.width / (days.size * 9)
        val line = Path().apply {
            moveTo(0f, 18 * unit)
            days.forEachIndexed { index, seen ->
                val x = index * 9f
                if (seen) BEAT.forEach { (dx, y) -> lineTo((x + dx) * unit, y * unit) }
                lineTo((x + 9) * unit, 18 * unit)
            }
        }
        drawPath(line, tone, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun LostPlatform(platform: Platform) = ActivityCard(Palette.Butter) {
    Text(stringResource(R.string.pulse_lost, platform.label), style = MaterialTheme.typography.titleMedium)
    listOf(stringResource(R.string.pulse_step_open, platform.label), stringResource(R.string.pulse_step_tap), stringResource(R.string.pulse_step_back)).forEachIndexed { index, step ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape), Alignment.Center) { Text("${index + 1}", style = MaterialTheme.typography.labelMedium) }
            Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
    Text(stringResource(R.string.pulse_films), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun moment(at: Long, now: Long, zone: ZoneId): String = momentText(at, now, zone, LocalConfiguration.current.locales[0])

/** « il y a 5 min », « hier à 21:47 », « mardi à 21:47 », puis « 12 déc. à 21:47 ». */
internal fun momentText(at: Long, now: Long, zone: ZoneId, locale: Locale): String {
    if (now - at < HOUR_MS) return agoText(now - at, locale)
    val moment = Instant.ofEpochMilli(at).atZone(zone)
    val relative = RelativeDateTimeFormatter.getInstance(ULocale.forLocale(locale))
    val day = when (ChronoUnit.DAYS.between(moment.toLocalDate(), Instant.ofEpochMilli(now).atZone(zone).toLocalDate())) {
        0L -> relative.format(Direction.THIS, AbsoluteUnit.DAY)
        1L -> relative.format(Direction.LAST, AbsoluteUnit.DAY)
        in 2L..6L -> moment.format(DateTimeFormatter.ofPattern("EEEE", locale))
        else -> moment.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale))
    }
    return relative.combineDateAndTime(day, moment.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)))
}

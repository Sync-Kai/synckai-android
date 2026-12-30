package app.synckai.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.synckai.android.R
import app.synckai.android.core.model.Platform
import app.synckai.android.data.Settings

/** `page` : celle qui s'ouvre ; `place` : nom de celle où se trouve le réglage ; `words` : tout ce que lit la recherche. */
internal class SettingEntry(val page: Page, val title: String, val place: String, val words: String)

@Composable
private fun entry(page: Page, title: String, vararg texts: String): SettingEntry {
    // Une ligne qui ouvre sa propre page se trouve sur la page d'avant
    val place = stringResource((page.parent?.takeIf { title == stringResource(page.title) } ?: page).title)
    return SettingEntry(page, title, place, (listOf(title, place) + texts).joinToString(" "))
}

/** Les réglages visibles, dans l'ordre des pages, avec les textes qu'elles affichent. Un réglage ajouté à une page s'ajoute ici. */
@Composable
internal fun settingEntries(settings: Settings, dismissed: Int, translations: Boolean = false): List<SettingEntry> = listOf(
    entry(Page.HOME, stringResource(R.string.settings_notification_switch), stringResource(R.string.settings_notification_text)),
    entry(Page.HOME, stringResource(R.string.settings_sync_notification), stringResource(R.string.settings_sync_notification_text)),
    entry(Page.HOME, stringResource(R.string.settings_episode_notification), stringResource(R.string.settings_episode_notification_text)),
    entry(Page.HOME, stringResource(R.string.settings_sequel_notification), stringResource(R.string.settings_sequel_notification_text)),
    entry(Page.ACCOUNTS, stringResource(R.string.accounts_lists), stringResource(R.string.accounts_privacy)),
    entry(Page.ACCOUNTS, stringResource(R.string.accounts_default), stringResource(R.string.accounts_default_text)),
    entry(Page.ANILIST, stringResource(R.string.choices_publish), stringResource(R.string.choices_publish_text)),
    entry(Page.ANILIST, stringResource(R.string.choices_bell), stringResource(R.string.choices_likes), stringResource(R.string.choices_followers)),
    entry(Page.ANILIST, stringResource(R.string.choices_write)),
    entry(Page.SYNC, stringResource(R.string.settings_auto_sync), stringResource(if (settings.autoSync) R.string.settings_auto_sync_on else R.string.settings_auto_sync_off)),
    entry(Page.SYNC, stringResource(R.string.settings_rating), stringResource(R.string.settings_rating_text)),
    entry(Page.SYNC, stringResource(R.string.settings_fill), stringResource(R.string.settings_fill_text)),
    // « Seuil » et « pourcentage » ne sont écrits nulle part à l'écran
    entry(Page.SYNC, stringResource(R.string.settings_threshold), stringResource(R.string.settings_threshold_text, settings.thresholdPercent), stringResource(R.string.settings_threshold_words)),
    entry(Page.MATCHES, stringResource(R.string.settings_matches_title), stringResource(R.string.settings_matches), stringResource(R.string.settings_matches_row)),
    entry(Page.EXCLUDED, stringResource(R.string.settings_not_anime), stringResource(R.string.settings_excluded_row)),
) + Platform.entries.map { entry(Page.PLATFORMS, it.label) } + listOf(
    entry(Page.PLATFORMS, stringResource(R.string.settings_player), stringResource(R.string.settings_player_text)),
    entry(Page.PLATFORMS, stringResource(R.string.settings_offsets), stringResource(R.string.settings_offsets_text)),
    entry(Page.DISPLAY, stringResource(R.string.settings_theme), stringResource(R.string.settings_theme_dark), stringResource(R.string.settings_theme_light), stringResource(R.string.settings_theme_phone)),
    entry(Page.DISPLAY, stringResource(R.string.titles_title), stringResource(R.string.titles_text), stringResource(R.string.titles_romaji)),
    entry(Page.DISPLAY, stringResource(R.string.settings_opening)),
    entry(Page.DISPLAY, stringResource(R.string.settings_playing), stringResource(R.string.settings_playing_everywhere), stringResource(R.string.settings_playing_watching, stringResource(R.string.nav_watching))),
    entry(Page.DISPLAY, stringResource(R.string.settings_shield), stringResource(R.string.settings_shield_text)),
    entry(Page.DISPLAY, stringResource(R.string.series_dormant), stringResource(R.string.settings_dormant_text)),
    entry(Page.BEDSIDE, stringResource(R.string.bedside_title), stringResource(R.string.bedside_text), stringResource(R.string.bedside_dawn)),
    entry(Page.HIDDEN, stringResource(R.string.hidden_members), stringResource(R.string.hidden_members_text)),
    entry(Page.PERMISSIONS, stringResource(R.string.permission_playback_title), stringResource(R.string.permission_playback_text)),
    entry(Page.PERMISSIONS, stringResource(R.string.permission_screen_title), stringResource(R.string.permission_screen_text)),
    entry(Page.PULSE, stringResource(R.string.pulse_title), stringResource(R.string.pulse_text), stringResource(R.string.pulse_episodes)),
    entry(Page.LANGUAGE, stringResource(R.string.settings_language)),
    entry(Page.COMPARE, stringResource(R.string.compare_title), stringResource(R.string.compare_filter_progress), stringResource(R.string.compare_filter_status), stringResource(R.string.compare_filter_score)),
    entry(Page.DATA, stringResource(R.string.backup_title), stringResource(R.string.backup_help), stringResource(R.string.backup_export), stringResource(R.string.backup_import)),
    entry(Page.DATA, stringResource(R.string.auto_copy), stringResource(R.string.auto_copy_text)),
    entry(Page.DATA, stringResource(R.string.settings_history), stringResource(R.string.settings_clear_history)),
) + listOfNotNull(
    // Seulement s'il y a une langue à retirer ou des suggestions à réafficher, comme sur la page
    if (translations) entry(Page.LANGUAGE, stringResource(R.string.settings_translations), stringResource(R.string.settings_translations_text)) else null,
    if (dismissed > 0) entry(Page.DATA, stringResource(R.string.reco_title), pluralStringResource(R.plurals.settings_reco_restore, dismissed, dismissed)) else null,
    entry(Page.NEWS, stringResource(R.string.news_title)),
    entry(Page.HELP, stringResource(R.string.settings_diagnostic), stringResource(R.string.settings_diagnostic_text), stringResource(R.string.settings_share_journal), stringResource(R.string.settings_clear_journal)),
    entry(Page.HELP, stringResource(R.string.settings_about), stringResource(R.string.settings_affiliation), stringResource(R.string.settings_privacy)),
)

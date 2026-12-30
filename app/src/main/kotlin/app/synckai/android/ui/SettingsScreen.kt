package app.synckai.android.ui

import app.synckai.android.service.UpdateStep
import app.synckai.android.service.ChoicesState
import app.synckai.android.data.TitleLanguage
import app.synckai.android.core.list.WidgetPlan
import app.synckai.android.core.matching.from
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.compose.ui.platform.LocalFocusManager
import app.synckai.android.data.ThemeChoice
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import app.synckai.android.service.AutoCopyState
import app.synckai.android.service.CompareState
import androidx.compose.foundation.layout.widthIn
import app.synckai.android.core.list.DELAYS
import app.synckai.android.core.list.DELAY_STEP
import app.synckai.android.core.list.DEFAULT_DELAY
import app.synckai.android.core.matching.EntryAnswer
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.synckai.android.BuildConfig
import app.synckai.android.R
import app.synckai.android.core.model.Platform
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Settings
import app.synckai.android.data.languageName
import app.synckai.android.data.languages
import app.synckai.android.data.matching
import app.synckai.android.service.Permissions
import app.synckai.android.ui.theme.Palette
import kotlin.math.roundToInt

/** Actions de l'écran Réglages. */
class SettingsActions(
    val onChange: ((Settings) -> Settings) -> Unit = {},
    val onNotification: (Boolean) -> Unit = {},
    val onSyncNotification: (Boolean) -> Unit = {},
    val onEpisodeNotification: (Boolean) -> Unit = {},
    val onSequelNotification: (Boolean) -> Unit = {},
    val onShowAgain: (AnimeAnswer) -> Unit = {},
    /** Série exclue par sa fiche AniList. */
    val onReactivate: (Int) -> Unit = {},
    /** Correspondance choisie par la personne. */
    val onForget: (EntryAnswer) -> Unit = {},
    val onClearHistory: () -> Unit = {},
    val backup: BackupActions = BackupActions(),
    val compare: CompareActions = CompareActions(),
    val choices: ChoicesActions = ChoicesActions(),
    val onRestoreReco: () -> Unit = {},
    val onShareJournal: () -> Unit = {},
    val onClearJournal: () -> Unit = {},
    /** `null` : celle du téléphone. */
    val onLanguage: (String?) -> Unit = {},
    /** Langues téléchargées pour traduire. */
    val translations: suspend () -> List<String> = { emptyList() },
    /** Rend celles qui restent. */
    val onRemoveTranslation: suspend (String) -> List<String> = { emptyList() },
    val onOpen: (String) -> Unit = {},
    /** Télécharge la nouvelle version, ou redémarre si elle est prête. */
    val onUpdate: () -> Unit = {},
    /** Épisodes à venir, pour l'aperçu de l'écran de veille ; `null` : pas encore lus. */
    val releases: suspend () -> WidgetPlan? = { null },
    /** Ouvre le choix de l'écran de veille, dans les réglages d'Android. */
    val onBedside: () -> Unit = {},
)

private const val SITE = "synckai.app"
internal const val PRIVACY_PAGE = "https://github.com/Sync-Kai/synckai-android/blob/HEAD/PRIVACY.md"

/** Pages des réglages, comme dans l'extension. `parent` : où ramène la flèche. */
internal enum class Page(@StringRes val title: Int, val parent: Page? = null) {
    HOME(R.string.settings_title),
    ACCOUNTS(R.string.settings_accounts, HOME),
    ANILIST(R.string.choices_title, ACCOUNTS),
    SYNC(R.string.settings_sync, HOME),
    EXCLUDED(R.string.settings_not_anime, SYNC),
    MATCHES(R.string.settings_matches_title, SYNC),
    PLATFORMS(R.string.settings_platforms, HOME),
    DISPLAY(R.string.settings_display, HOME),
    HIDDEN(R.string.hidden_members, DISPLAY),
    BEDSIDE(R.string.bedside_title, DISPLAY),
    PERMISSIONS(R.string.settings_permissions, HOME),
    PULSE(R.string.pulse_title, HOME),
    LANGUAGE(R.string.settings_language, HOME),
    DATA(R.string.settings_data, HOME),
    COMPARE(R.string.compare_title, DATA),
    NEWS(R.string.news_title, HOME),
    HELP(R.string.settings_help, HOME),
}

/** `from` : la section d'où l'on vient. */
@Composable
fun SettingsScreen(settings: Settings, permissions: Permissions, notAnime: List<AnimeAnswer>, profiles: List<ServiceProfile>, actions: SettingsActions, dismissed: Int = 0, language: String? = null, phoneLanguage: String = "en", from: String? = null, onBack: () -> Unit = {}, matches: List<EntryAnswer> = emptyList(), backup: BackupState = BackupState(), compare: CompareState = CompareState(), pulse: PulseReport = PulseReport(), autoCopy: AutoCopyState = AutoCopyState(), choices: ChoicesState = ChoicesState(), update: UpdateStep = UpdateStep.NONE) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    // Ouverte depuis le pouls de Kai, une page y ramène
    var fromPulse by rememberSaveable { mutableStateOf(false) }
    val parent = if (fromPulse) Page.PULSE else page.parent
    // En revenant d'une page, la précédente est là où elle avait été laissée
    val pages = rememberSaveableStateHolder()
    val up = {
        pages.removeState(page.name)
        page = parent ?: Page.HOME
        fromPulse = false
    }
    BackHandler(enabled = parent != null, onBack = up)
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    BackHandler(enabled = parent == null && query.isNotEmpty()) { query = "" }
    var translations by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(Unit) { translations = actions.translations() }
    val scope = rememberCoroutineScope()
    pages.SaveableStateProvider(page.name) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(), vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (parent == null) 16.dp else 12.dp),
        ) {
            if (parent == null) { if (from == null) ScreenTitle(stringResource(page.title)) else BackLine(from, stringResource(page.title), onBack) } else BackLine(stringResource(parent.title), stringResource(page.title), up)
            when (page) {
                Page.HOME -> {
                    val label = stringResource(R.string.settings_search)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompactField(query, { query = it }, Modifier.weight(1f).semantics { contentDescription = label }, label, action = ImeAction.Search, icon = R.drawable.ic_search) { focus.clearFocus() }
                        if (query.isNotEmpty()) RowButton(R.drawable.ic_close, stringResource(R.string.action_clear), true, 48.dp) { query = "" }
                    }
                    if (query.isBlank()) Home(settings, permissions, profiles, actions, languageSummary(language, phoneLanguage), pulse.isFine(settings, permissions, profiles)) { page = it } else FoundSettings(settingEntries(settings, dismissed, translations.isNotEmpty()).matching(query) { listOf(it.words) }) {
                        focus.clearFocus()
                        // Le réglage est sur cet accueil : la recherche s'efface pour le montrer
                        if (it == Page.HOME) query = "" else page = it
                    }
                }
                Page.ACCOUNTS -> {
                    SectionTitle(stringResource(R.string.accounts_lists))
                    profiles.forEach {
                        AccountCard(it)
                        if (it.service == Tracker.ANILIST && it.account.connected) SettingsCard { SettingsRow(stringResource(R.string.choices_title), stringResource(R.string.choices_text)) { page = Page.ANILIST } }
                    }
                    val both = profiles.all { it.account.connected }
                    SectionTitle(stringResource(R.string.accounts_both))
                    Panel {
                        Text(stringResource(R.string.accounts_default), style = MaterialTheme.typography.labelLarge, color = if (both) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                        Hint(stringResource(R.string.accounts_default_text))
                        Segmented(Tracker.entries.map { it.short }, if (settings.malFirst) 1 else 0, both) { choice -> actions.onChange { it.copy(malFirst = choice == 1) } }
                        if (!both) Hint(stringResource(R.string.accounts_default_unavailable))
                    }
                    Text(stringResource(R.string.accounts_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Page.ANILIST -> ChoicesPage(choices, actions.choices)
                Page.SYNC -> {
                    SettingsCard {
                        SwitchRow(stringResource(R.string.settings_auto_sync), settings.autoSync, stringResource(if (settings.autoSync) R.string.settings_auto_sync_on else R.string.settings_auto_sync_off)) { on -> actions.onChange { it.withAutoSync(on, System.currentTimeMillis()) } }
                        RowDivider()
                        SwitchRow(stringResource(R.string.settings_rating), settings.ratingPrompt, stringResource(R.string.settings_rating_text)) { on -> actions.onChange { it.copy(ratingPrompt = on) } }
                        RowDivider()
                        SwitchRow(stringResource(R.string.settings_fill), settings.fillPrompt, stringResource(R.string.settings_fill_text)) { on -> actions.onChange { it.copy(fillPrompt = on) } }
                    }
                    SectionTitle(stringResource(R.string.settings_threshold))
                    Panel { ThresholdSlider(settings.thresholdPercent) { value -> actions.onChange { it.copy(thresholdPercent = value) } } }
                    SectionTitle(stringResource(R.string.settings_per_series))
                    SettingsCard {
                        SettingsRow(stringResource(R.string.settings_matches), stringResource(R.string.settings_matches_row), summary = matches.size.toString()) { page = Page.MATCHES }
                        RowDivider()
                        SettingsRow(stringResource(R.string.settings_not_anime), stringResource(R.string.settings_excluded_row), summary = (notAnime.size + settings.excluded.size).toString()) { page = Page.EXCLUDED }
                    }
                }
                Page.MATCHES -> if (matches.isEmpty()) Panel { Hint(stringResource(R.string.settings_matches_empty)) } else Panel {
                    Hint(stringResource(R.string.settings_matches_text))
                    matches.forEach { MatchRow(it) { actions.onForget(it) } }
                }
                Page.DISPLAY -> {
                    Display(settings, actions.onChange)
                    SettingsCard {
                        SettingsRow(stringResource(R.string.bedside_title), stringResource(R.string.bedside_text)) { page = Page.BEDSIDE }
                        RowDivider()
                        SettingsRow(stringResource(R.string.hidden_members), stringResource(R.string.hidden_members_text), summary = settings.hidden.size.toString()) { page = Page.HIDDEN }
                    }
                }
                Page.BEDSIDE -> BedsidePage(settings.dawn, actions)
                Page.HIDDEN -> if (settings.hidden.isEmpty()) Panel { Hint(stringResource(R.string.hidden_members_empty)) } else Panel {
                    Hint(stringResource(R.string.hidden_members_text))
                    settings.hidden.forEach { (id, name) -> HiddenRow(name) { actions.onChange { it.copy(hidden = it.hidden - id) } } }
                }
                Page.EXCLUDED -> {
                    SectionTitle(stringResource(R.string.settings_never_synced))
                    if (notAnime.isEmpty() && settings.excluded.isEmpty()) Panel { Hint(stringResource(R.string.settings_excluded_empty)) } else Panel {
                        Hint(stringResource(R.string.settings_not_anime_text))
                        notAnime.forEach { ExcludedRow(it.series, it.platform) { actions.onShowAgain(it) } }
                        settings.excluded.forEach { (id, title) -> ExcludedRow(title, null) { actions.onReactivate(id) } }
                    }
                }
                Page.PLATFORMS -> {
                    SettingsCard {
                        Platform.entries.forEachIndexed { index, platform ->
                            if (index > 0) RowDivider()
                            SwitchRow(platform.label, checked = platform !in settings.ignored, logo = { PlatformLogo(platform, 28.dp) }) { on ->
                                actions.onChange { it.copy(ignored = if (on) it.ignored - platform else it.ignored + platform) }
                            }
                        }
                    }
                    PlatformChoices(settings, actions.onChange)
                }
                Page.PERMISSIONS -> PermissionCards(permissions)
                Page.PULSE -> PulsePage(pulse, settings, permissions, profiles) {
                    page = it
                    fromPulse = true
                }
                Page.LANGUAGE -> {
                    LanguagePage(language, phoneLanguage) {
                        // Des mots de l'ancienne langue ne trouveraient plus rien au retour
                        query = ""
                        actions.onLanguage(it)
                    }
                    if (translations.isNotEmpty()) {
                        SectionTitle(stringResource(R.string.settings_translations))
                        Panel {
                            Hint(stringResource(R.string.settings_translations_text))
                            translations.forEach { tag -> TranslationRow(tag) { scope.launch { translations = actions.onRemoveTranslation(tag) } } }
                        }
                    }
                }
                Page.DATA -> {
                    SettingsCard {
                        SettingsRow(stringResource(R.string.compare_title), listOf(R.string.compare_filter_progress, R.string.compare_filter_status, R.string.compare_filter_score).map { stringResource(it) }.joinToString(" · "), summary = compare.comparison?.items?.size?.let { numberText(it) }) { page = Page.COMPARE }
                    }
                    SectionTitle(stringResource(R.string.backup_title))
                    BackupPanel(backup, actions.backup, autoCopy)
                    SectionTitle(stringResource(R.string.settings_history))
                    ClearHistoryButton(actions.onClearHistory)
                    if (dismissed > 0) {
                        SectionTitle(stringResource(R.string.reco_title))
                        SecondaryButton(onClick = actions.onRestoreReco, modifier = Modifier.fillMaxWidth()) { Text(pluralStringResource(R.plurals.settings_reco_restore, dismissed, dismissed)) }
                    }
                }
                Page.COMPARE -> CompareLists(compare, profiles.size > 1 && profiles.all { it.account.connected }, actions.compare)
                Page.NEWS -> {
                    NewsPage()
                    LaunchedEffect(Unit) { actions.onChange { it.copy(seenNews = NEWS.first().version) } }
                }
                Page.HELP -> Help(settings, actions, update)
            }
        }
    }
}

/** Nom de chaque réglage trouvé, et où il se trouve. */
@Composable
private fun FoundSettings(found: List<SettingEntry>, onOpen: (Page) -> Unit) = if (found.isEmpty()) Panel { Hint(stringResource(R.string.settings_search_none)) } else SettingsCard {
    found.forEachIndexed { index, entry ->
        if (index > 0) RowDivider()
        SettingsRow(entry.title, entry.place) { onOpen(entry.page) }
    }
}

/** « Comptes » et l'état de chacun, avec leurs logos : gris sans connexion. */
@Composable
private fun AccountsRow(profiles: List<ServiceProfile>, onClick: () -> Unit) {
    val tone = when {
        profiles.any { it.account.expired } -> MaterialTheme.colorScheme.error
        profiles.any { it.account.connected } -> Palette.Mint
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val summary = if (profiles.none { it.account.connected || it.account.expired }) stringResource(R.string.settings_no_account) else profiles.map {
        val text = if (it.account.connected) R.string.settings_connected else if (it.account.expired) R.string.settings_expired else R.string.settings_not_connected
        stringResource(text, it.service.short)
    }.joinToString(" · ")
    val logos = @Composable { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { profiles.forEach { TrackerLogo(it.service, 32.dp, active = it.account.connected) } } }
    SettingsRow(stringResource(Page.ACCOUNTS.title), summary, tone = tone, dot = true, logos = logos, onClick = onClick)
}

/** Carte du compte, accès rapide, puis les catégories. */
@Composable
private fun Home(settings: Settings, permissions: Permissions, profiles: List<ServiceProfile>, actions: SettingsActions, language: String, fine: Boolean, onOpen: (Page) -> Unit) {
    SettingsCard { AccountsRow(profiles) { onOpen(Page.ACCOUNTS) } }
    SettingsCard {
        SwitchRow(stringResource(R.string.settings_notification_switch), settings.notification && permissions.notifications, stringResource(R.string.settings_notification_text), onChange = actions.onNotification)
        RowDivider()
        SwitchRow(stringResource(R.string.settings_sync_notification), settings.syncNotification && permissions.notifications, stringResource(R.string.settings_sync_notification_text), onChange = actions.onSyncNotification)
        RowDivider()
        SwitchRow(stringResource(R.string.settings_episode_notification), settings.episodeNotification && permissions.notifications, stringResource(R.string.settings_episode_notification_text), onChange = actions.onEpisodeNotification)
        RowDivider()
        SwitchRow(stringResource(R.string.settings_sequel_notification), settings.sequelNotification && permissions.notifications, stringResource(R.string.settings_sequel_notification_text), onChange = actions.onSequelNotification)
    }
    SettingsCard {
        SettingsRow(stringResource(Page.SYNC.title), stringResource(R.string.settings_sync_summary, settings.thresholdPercent), R.drawable.ic_sync, Palette.Lavender) { onOpen(Page.SYNC) }
        RowDivider()
        val active = Platform.entries.count { it !in settings.ignored }
        SettingsRow(stringResource(Page.PLATFORMS.title), pluralStringResource(R.plurals.settings_platforms_summary, active, active, Platform.entries.size), R.drawable.ic_monitor, Palette.Mint) { onOpen(Page.PLATFORMS) }
        RowDivider()
        SettingsRow(stringResource(Page.DISPLAY.title), listOf(R.string.settings_theme, R.string.settings_opening).map { stringResource(it) }.joinToString(" · "), R.drawable.ic_list, Palette.Lavender) { onOpen(Page.DISPLAY) }
        RowDivider()
        val allowed = permissions.all
        SettingsRow(
            stringResource(Page.PERMISSIONS.title),
            stringResource(if (allowed) R.string.settings_permissions_all else R.string.settings_permissions_missing),
            if (allowed) R.drawable.ic_check else R.drawable.ic_triangle,
            if (allowed) Palette.Mint else Palette.Butter,
        ) { onOpen(Page.PERMISSIONS) }
        RowDivider()
        SettingsRow(stringResource(Page.PULSE.title), stringResource(if (fine) R.string.pulse_ok else R.string.pulse_trouble), R.drawable.ic_heart, if (fine) Palette.Mint else Palette.Butter) { onOpen(Page.PULSE) }
        RowDivider()
        SettingsRow(stringResource(Page.LANGUAGE.title), language, R.drawable.ic_globe, Palette.Lavender) { onOpen(Page.LANGUAGE) }
    }
    SettingsCard {
        SettingsRow(stringResource(Page.DATA.title), listOf(R.string.settings_history, R.string.backup_title).map { stringResource(it) }.joinToString(" · "), R.drawable.ic_folder, Palette.Muted) { onOpen(Page.DATA) }
        RowDivider()
        val new = settings.seenNews < NEWS.first().version
        SettingsRow(stringResource(Page.NEWS.title), stringResource(NEWS.first().lines).lines().first(), R.drawable.ic_sparkles, if (new) MaterialTheme.colorScheme.primary else Palette.Butter, dot = new) { onOpen(Page.NEWS) }
        RowDivider()
        SettingsRow(stringResource(Page.HELP.title), stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), R.drawable.ic_help, Palette.Muted) { onOpen(Page.HELP) }
    }
}

/** Plateforme préférée, puis délai de sortie de chacune. */
@Composable
private fun PlatformChoices(settings: Settings, onChange: ((Settings) -> Settings) -> Unit) {
    SectionTitle(stringResource(R.string.settings_player))
    SettingsCard {
        Column(Modifier.padding(4.dp).selectableGroup()) {
            Box(Modifier.padding(8.dp)) { Hint(stringResource(R.string.settings_player_text)) }
            // Les liens AniList vers Disney+ ne sont pas fiables : jamais ouverte en priorité, comme dans l'extension
            (listOf(null) + (Platform.entries - Platform.DISNEY)).forEach { platform ->
                ChoiceRow(platform?.label ?: stringResource(R.string.settings_language_auto), null, settings.preferred == platform) { onChange { it.copy(preferred = platform) } }
            }
        }
    }
    SectionTitle(stringResource(R.string.settings_offsets))
    Panel {
        Hint(stringResource(R.string.settings_offsets_text))
        Platform.entries.forEach { platform ->
            val delay = settings.platformDelays[platform] ?: DEFAULT_DELAY
            val change = { step: Int -> onChange { it.copy(platformDelays = it.platformDelays + (platform to (delay + step).coerceIn(DELAYS))) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformLogo(platform, 24.dp)
                Text(platform.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f).padding(start = 12.dp))
                RowButton(R.drawable.ic_minus, stringResource(R.string.settings_offset_less, platform.label), delay > DELAYS.first, 48.dp) { change(-DELAY_STEP) }
                Text(stringResource(R.string.settings_offset_value, numberText(delay)), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 72.dp))
                RowButton(R.drawable.ic_plus, stringResource(R.string.settings_offset_more, platform.label), delay < DELAYS.last, 48.dp) { change(DELAY_STEP) }
            }
        }
    }
}

private val DORMANT_CHOICES = listOf(30, 60, 90, 0)

@Composable
private fun Display(settings: Settings, onChange: ((Settings) -> Settings) -> Unit) {
    SectionTitle(stringResource(R.string.settings_theme))
    SettingsCard {
        Column(Modifier.padding(4.dp).selectableGroup()) {
            for ((theme, label) in listOf(ThemeChoice.DARK to R.string.settings_theme_dark, ThemeChoice.LIGHT to R.string.settings_theme_light, ThemeChoice.PHONE to R.string.settings_theme_phone))
                ChoiceRow(stringResource(label), null, settings.theme == theme) { onChange { it.copy(theme = theme) } }
        }
    }
    SectionTitle(stringResource(R.string.titles_title))
    SettingsCard {
        Column(Modifier.padding(4.dp).selectableGroup()) {
            // Le même anime dans chaque langue : l'exemple dit mieux que le nom ce qu'on verra
            for ((titles, label, example) in listOf(Triple(null, R.string.titles_account, null), Triple(TitleLanguage.ROMAJI, R.string.titles_romaji, "Sousou no Frieren"), Triple(TitleLanguage.ENGLISH, R.string.titles_english, "Frieren: Beyond Journey’s End"), Triple(TitleLanguage.JAPANESE, R.string.titles_japanese, "葬送のフリーレン")))
                ChoiceRow(stringResource(label), example, settings.titles == titles) { onChange { it.copy(titles = titles) } }
            Box(Modifier.padding(8.dp)) { Hint(stringResource(R.string.titles_text)) }
        }
    }
    SectionTitle(stringResource(R.string.settings_opening))
    SettingsCard {
        Column(Modifier.padding(4.dp).selectableGroup()) {
            MENU.forEach { section -> ChoiceRow(stringResource(section.label), null, (settings.opening ?: Section.WATCHING.name) == section.name) { onChange { it.copy(opening = section.name) } } }
        }
    }
    SectionTitle(stringResource(R.string.settings_playing))
    SettingsCard {
        Column(Modifier.padding(4.dp).selectableGroup()) {
            ChoiceRow(stringResource(R.string.settings_playing_everywhere), null, settings.playingEverywhere) { onChange { it.copy(playingEverywhere = true) } }
            ChoiceRow(stringResource(R.string.settings_playing_watching, stringResource(R.string.nav_watching)), null, !settings.playingEverywhere) { onChange { it.copy(playingEverywhere = false) } }
        }
    }
    SettingsCard { SwitchRow(stringResource(R.string.settings_shield), settings.spoilerShield, stringResource(R.string.settings_shield_text)) { on -> onChange { it.copy(spoilerShield = on) } } }
    SectionTitle(stringResource(R.string.series_dormant))
    SettingsCard {
        Column(Modifier.padding(4.dp).selectableGroup()) {
            Box(Modifier.padding(8.dp)) { Hint(stringResource(R.string.settings_dormant_text)) }
            DORMANT_CHOICES.forEach { days ->
                ChoiceRow(if (days == 0) stringResource(R.string.settings_dormant_never) else stringResource(R.string.settings_dormant_days, numberText(days)), null, settings.dormantDays == days) { onChange { it.copy(dormantDays = days) } }
            }
        }
    }
}

/** Saison de la plateforme, puis la fiche AniList choisie. */
@Composable
private fun MatchRow(answer: EntryAnswer, onForget: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    val rule = answer.from?.let { stringResource(R.string.sequel_from, it) }
    PlatformLogo(answer.platform, 24.dp)
    Column(Modifier.weight(1f)) {
        Text(listOfNotNull(answer.series, answer.season?.let { "S$it" }, rule).joinToString(" · "), style = MaterialTheme.typography.labelLarge)
        Text(answer.entry?.title.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val label = stringResource(R.string.settings_matches_forget_label, listOfNotNull(answer.series, rule).joinToString(" · "))
    PlainButton(onClick = onForget, modifier = Modifier.semantics { contentDescription = label }) { Text(stringResource(R.string.settings_matches_forget)) }
}

@Composable
private fun languageSummary(language: String?, phoneLanguage: String) =
    if (language == null) stringResource(R.string.settings_language_summary, languageName(phoneLanguage)) else languageName(language)

/** « Automatique », toujours en tête, puis les langues retenues par la recherche. */
@Composable
private fun LanguagePage(language: String?, phoneLanguage: String, onLanguage: (String?) -> Unit) {
    val display = LocalConfiguration.current.locales[0]
    val all = remember(display) { languages(display) }
    var query by rememberSaveable { mutableStateOf("") }
    // La recherche ne vaut plus dans la nouvelle langue : elle cacherait celle qui vient d'être choisie
    val pick = { tag: String? ->
        query = ""
        onLanguage(tag)
    }
    val label = stringResource(R.string.settings_language_search)
    CompactField(query, { query = it }, Modifier.fillMaxWidth().semantics { contentDescription = label }, label, action = ImeAction.Search, icon = R.drawable.ic_search)
    SettingsCard {
        Column(Modifier.padding(4.dp).selectableGroup()) {
            ChoiceRow(stringResource(R.string.settings_language_auto), stringResource(R.string.settings_language_phone, languageName(phoneLanguage)), language == null, stacked = true) { pick(null) }
            HorizontalDivider(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            val shown = all.matching(query)
            shown.forEach { ChoiceRow(it.name, it.translated, language == it.tag) { pick(it.tag) } }
            if (shown.isEmpty()) Box(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) { Hint(stringResource(R.string.settings_language_none)) }
        }
    }
}

/** `stacked` : précision sous le nom, sinon à droite. */
@Composable
private fun ChoiceRow(name: String, detail: String?, selected: Boolean, stacked: Boolean = false, onSelect: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
        .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
        .selectable(selected, role = Role.RadioButton, onClick = onSelect)
        .heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 8.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    val tone = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
    Box(Modifier.size(20.dp).border(2.dp, tone, CircleShape), Alignment.Center) {
        if (selected) Box(Modifier.size(8.dp).background(tone, CircleShape))
    }
    val title = @Composable { Text(name, style = MaterialTheme.typography.labelLarge) }
    val note = @Composable { if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = if (stacked) null else TextAlign.End) }
    if (stacked) Column(Modifier.weight(1f)) {
        title()
        note()
    } else {
        Box(Modifier.weight(1f)) { title() }
        note()
    }
}

@Composable
private fun Help(settings: Settings, actions: SettingsActions, update: UpdateStep) {
    SectionTitle(stringResource(R.string.settings_diagnostic))
    SettingsCard {
        SwitchRow(stringResource(R.string.settings_diagnostic), settings.diagnostic) { on -> actions.onChange { it.copy(diagnostic = on) } }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            Hint(stringResource(R.string.settings_diagnostic_text))
            SecondaryButton(onClick = actions.onShareJournal, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_share_journal)) }
            PlainButton(onClick = actions.onClearJournal, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_clear_journal)) }
        }
    }
    SectionTitle(stringResource(R.string.settings_about))
    Panel {
        Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium)
        UpdateLine(update, actions.onUpdate)
        Hint(stringResource(R.string.settings_affiliation))
        SecondaryButton(onClick = { actions.onOpen("https://$SITE") }, modifier = Modifier.fillMaxWidth()) {
            Text(SITE, Modifier.padding(end = 8.dp))
            SmallIcon(R.drawable.ic_external, null, 14.dp)
        }
        SecondaryButton(onClick = { actions.onOpen(PRIVACY_PAGE) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_privacy)) }
        Text(stringResource(R.string.google_translate_disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) { Column(content = content) }

@Composable
internal fun RowDivider() = HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)

/** Ligne qui ouvre une page. `tone` : teinte de l'icône ; `dot` : la rappelle devant la description. */
@Composable
internal fun SettingsRow(title: String, description: String, @DrawableRes icon: Int? = null, tone: Color = Palette.Lavender, dot: Boolean = false, summary: String? = null, logos: (@Composable () -> Unit)? = null, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    logos?.invoke()
    if (icon != null) Box(Modifier.size(32.dp).background(tone.copy(alpha = 0.16f), RoundedCornerShape(8.dp)), Alignment.Center) { SmallIcon(icon, null, 16.dp, tone) }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dot) Box(Modifier.size(6.dp).background(tone, CircleShape))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (summary != null) Text(summary, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp).rotate(-90f))
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, description: String? = null, logo: (@Composable () -> Unit)? = null, onChange: (Boolean) -> Unit) = Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    logo?.invoke()
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(
        checked = checked,
        onCheckedChange = null,
        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary, checkedThumbColor = MaterialTheme.colorScheme.onSecondary),
    )
}

@Composable
private fun ExcludedRow(series: String, platform: Platform?, onReactivate: () -> Unit) = Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (platform == null) SmallIcon(R.drawable.ic_ban, null, 24.dp, MaterialTheme.colorScheme.onSurfaceVariant) else PlatformLogo(platform, 24.dp)
    Text(series, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
    val label = stringResource(R.string.settings_show_again_label, series)
    PlainButton(onClick = onReactivate, modifier = Modifier.semantics { contentDescription = label }) { Text(stringResource(R.string.settings_show_again)) }
}

@Composable
private fun HiddenRow(name: String, onShow: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Text(name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
    val label = stringResource(R.string.member_show_label, name)
    PlainButton(onClick = onShow, modifier = Modifier.semantics { contentDescription = label }) { Text(stringResource(R.string.member_show)) }
}

/** `tag` : langue de ML Kit, sans pays. */
@Composable
private fun TranslationRow(tag: String, onRemove: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    val display = LocalConfiguration.current.locales[0]
    val name = Locale.forLanguageTag(tag).getDisplayLanguage(display).replaceFirstChar { it.titlecase(display) }
    Text(name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
    val label = stringResource(R.string.settings_translations_remove, name)
    PlainButton(onClick = onRemove, modifier = Modifier.semantics { contentDescription = label }) { Text(stringResource(R.string.series_remove_confirm)) }
}

/** N'enregistre la valeur qu'au relâchement. */
@Composable
private fun ThresholdSlider(value: Int, onChange: (Int) -> Unit) {
    var shown by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val label = stringResource(R.string.settings_threshold)
    // Sinon un lecteur d'écran dit la place sur la barre : 60 % pour 85 %
    val percent = "${shown.roundToInt()} %"
    Text(stringResource(R.string.settings_threshold_text, shown.roundToInt()), style = MaterialTheme.typography.bodyMedium)
    Slider(
        value = shown,
        onValueChange = { shown = it },
        onValueChangeFinished = { onChange(shown.roundToInt()) },
        valueRange = 70f..95f,
        steps = 4,
        modifier = Modifier.semantics {
            contentDescription = label
            stateDescription = percent
        },
        colors = sliderColors(),
    )
}

@Composable
private fun ClearHistoryButton(onClear: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    SecondaryButton(onClick = { asking = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_clear_history)) }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            text = { Text(stringResource(R.string.settings_clear_history_confirm), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                PlainButton(onClick = {
                    asking = false
                    onClear()
                }) { Text(stringResource(R.string.action_clear), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { PlainButton(onClick = { asking = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

package app.synckai.android.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.synckai.android.AppContainer
import app.synckai.android.R
import app.synckai.android.container
import app.synckai.android.service.Permissions
import app.synckai.android.ui.theme.SyncKaiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MAX_SHARED = 100_000
private const val REFRESH_MS = 5_000L

/** Les délais avant une sortie sont écrits à la minute. */
private const val CLOCK_MS = 60_000L

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.Transparent.toArgb())
        enableEdgeToEdge(bars, bars)
        if (savedInstanceState == null) signInWith(intent)
        setContent {
            SyncKaiTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { AppContent(container) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        signInWith(intent)
    }

    private fun signInWith(intent: Intent) {
        val answer = intent.data ?: return
        // Le jeton ne reste pas dans l'activité
        setIntent(Intent(this, MainActivity::class.java))
        val text = if (container.account.onRedirect(answer)) R.string.account_connected else R.string.account_failed
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun AppContent(container: AppContainer) {
    val context = LocalContext.current
    val settings = container.settings.collectAsStateWithLifecycle().value ?: return
    val nowPlaying by container.tracking.nowPlaying.collectAsStateWithLifecycle()
    val last by container.tracking.last.collectAsStateWithLifecycle()
    val finished by container.historyStore.data.collectAsStateWithLifecycle(emptyList())
    val answers by container.anime.answers.collectAsStateWithLifecycle()
    val entries by container.entries.answers.collectAsStateWithLifecycle()
    val account by container.account.account.collectAsStateWithLifecycle()
    val series by container.series.state.collectAsStateWithLifecycle()
    var showSeries by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // Les autorisations se donnent dans les réglages d'Android : relues à chaque retour
    var permissions by remember { mutableStateOf(Permissions.read(context)) }
    LifecycleResumeEffect(Unit) {
        permissions = Permissions.read(context)
        onPauseOrDispose {}
    }

    LifecycleResumeEffect(container) {
        val ticker = container.scope.launch {
            while (true) {
                container.tracking.refresh()
                delay(REFRESH_MS)
            }
        }
        onPauseOrDispose { ticker.cancel() }
    }

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissions = Permissions.read(context)
    }

    val signIn = { context.startActivity(Intent(Intent.ACTION_VIEW, container.account.signInPage())) }

    when {
        !settings.welcomed -> WelcomeScreen(permissions) {
            if (!permissions.notifications && Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            container.scope.launch { container.settingsStore.updateData { it.copy(welcomed = true) } }
        }
        showSettings -> {
            BackHandler { showSettings = false }
            SettingsScreen(
                settings,
                permissions,
                answers.orEmpty().values.filterNot { it.anime },
                account,
                SettingsActions(
                    onSignIn = signIn,
                    onSignOut = container.account::signOut,
                    onBack = { showSettings = false },
                    onChange = { change -> container.scope.launch { container.settingsStore.updateData { change(it) } } },
                    onNotification = { on ->
                        container.scope.launch { container.settingsStore.updateData { it.copy(notification = on) } }
                        // Android ne repose pas la question après un refus : ses réglages marchent toujours
                        if (on && !permissions.notifications) context.startActivity(notificationSettings(context))
                    },
                    onShowAgain = { container.anime.answer(it.platform, it.series, anime = true) },
                    onClearHistory = { container.scope.launch { container.historyStore.updateData { emptyList() } } },
                    onShareJournal = { context.shareText(container.journal.read().takeLast(MAX_SHARED)) },
                    onClearJournal = container.journal::clear,
                ),
            )
        }
        else -> Column {
            // La barre du bas occupe déjà la place de la navigation d'Android
            Box(Modifier.weight(1f).consumeWindowInsets(NavigationBarDefaults.windowInsets.only(WindowInsetsSides.Bottom))) {
                if (showSeries) {
                    BackHandler { showSeries = false }
                    val now by produceState(System.currentTimeMillis()) {
                        while (true) {
                            delay(CLOCK_MS)
                            value = System.currentTimeMillis()
                        }
                    }
                    LifecycleResumeEffect(account) {
                        container.series.refresh()
                        onPauseOrDispose {}
                    }
                    SeriesScreen(
                        series,
                        account,
                        settings.seriesSort,
                        now,
                        SeriesActions(
                            onEdit = container.series::edit,
                            onRate = container.series::rate,
                            onSort = { sort -> container.scope.launch { container.settingsStore.updateData { it.copy(seriesSort = sort) } } },
                            onRefresh = { container.series.refresh(force = true) },
                            onOpen = context::openPage,
                            onSignIn = signIn,
                        ),
                    )
                } else {
                    HomeScreen(
                        nowPlaying,
                        last,
                        finished,
                        permissions,
                        answers.orEmpty(),
                        entries.orEmpty(),
                        account,
                        HomeActions(container.anime::answer, container.entries::choose, container.entries::search, container.list::confirm, signIn, onSettings = { showSettings = true }),
                    )
                }
            }
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab(R.string.nav_live, R.drawable.ic_live, !showSeries) { showSeries = false }
                Tab(R.string.nav_series, R.drawable.ic_series, showSeries) { showSeries = true }
            }
        }
    }
}

@Composable
private fun RowScope.Tab(@StringRes label: Int, @DrawableRes icon: Int, selected: Boolean, onClick: () -> Unit) = NavigationBarItem(
    selected = selected,
    onClick = onClick,
    icon = { Icon(painterResource(icon), contentDescription = null) },
    label = { Text(stringResource(label)) },
    colors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
        selectedTextColor = MaterialTheme.colorScheme.onSurface,
        indicatorColor = MaterialTheme.colorScheme.primary,
    ),
)

/** Ouvre l'application de la plateforme si elle prend ses liens, sinon le navigateur. */
private fun Context.openPage(url: String) = try {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
} catch (_: ActivityNotFoundException) {
    Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show()
}

private fun notificationSettings(context: Context) =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

private fun Context.shareText(text: String) =
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

package app.synckai.android.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import android.os.Build
import android.os.SystemClock
import androidx.core.content.IntentCompat
import app.synckai.android.SyncKaiApp
import app.synckai.android.data.Release
import app.synckai.android.data.ReleaseSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val CHECK_EVERY_MS = 60 * 60_000L

/** `NEW` : publiée, pas encore téléchargée. `READY` : il ne manque que l'installation. `FAILED` : le téléchargement ou l'installation n'a pas abouti. */
enum class UpdateStep { NONE, NEW, DOWNLOADING, READY, FAILED }

/** `later` : la personne n'en veut pas maintenant. Le bandeau ne revient pas pour cette version, le bouton des réglages reste. */
data class UpdateState(val step: UpdateStep = UpdateStep.NONE, val later: Boolean = false)

/**
 * La mise à jour depuis l'application : l'APK de la page GitHub, installé par Android, qui refuse un fichier signé par une autre clé.
 * Rien n'est téléchargé ni installé sans un appui. `version` : `null` pour une version de test, jamais remplacée.
 */
class AppUpdater(private val context: Context, private val scope: CoroutineScope, private val version: Int?, private val source: ReleaseSource, private val onRefuse: (Int) -> Unit) {
    private val shown = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = shown.asStateFlow()

    private val installer get() = context.packageManager.packageInstaller
    private var release: Release? = null
    private var session = 0
    private var checkedAt = 0L

    /** `refused` : version que la personne n'a pas voulue. */
    fun check(refused: Int) {
        val now = SystemClock.elapsedRealtime()
        if (version == null || shown.value.step != UpdateStep.NONE || (checkedAt != 0L && now - checkedAt < CHECK_EVERY_MS)) return
        checkedAt = now
        scope.launch {
            val latest = source.latest()
            // Sans réponse, nouvel essai à la prochaine ouverture
            if (latest == null) checkedAt = 0
            if (latest == null || latest.version <= version) return@launch
            release = latest
            shown.value = UpdateState(UpdateStep.NEW, later = latest.version == refused)
        }
    }

    /** L'appui sur « Mettre à jour », puis sur « Installer ». */
    fun advance() = when (shown.value.step) {
        UpdateStep.NEW, UpdateStep.FAILED -> download()
        UpdateStep.READY -> install()
        UpdateStep.NONE, UpdateStep.DOWNLOADING -> Unit
    }

    fun later() {
        release?.let { onRefuse(it.version) }
        shown.update { it.copy(later = true) }
    }

    /** Réponse d'Android. Réussie, il a déjà fermé SyncKai. */
    fun installed(status: Int) {
        marker(context).delete()
        // Abandonnée : la personne a dit non à Android, il n'y a rien à signaler
        shown.update { it.copy(step = if (status == PackageInstaller.STATUS_FAILURE_ABORTED) UpdateStep.NEW else UpdateStep.FAILED) }
    }

    private fun download() {
        val release = release ?: return
        shown.value = UpdateState(UpdateStep.DOWNLOADING)
        scope.launch {
            // Réseau coupé, plus de place, ou refus d'Android
            val written = withContext(Dispatchers.IO) { runCatching { write(release) }.getOrNull() }
            session = written ?: 0
            shown.update { it.copy(step = if (written == null) UpdateStep.FAILED else UpdateStep.READY) }
        }
    }

    /** Écrit l'APK là où Android l'attend : aucun fichier à ranger ensuite. */
    private fun write(release: Release): Int {
        // Les essais précédents gardent leur place sur le téléphone
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(release.size)
            // La personne vient d'appuyer sur « Installer » : dès la deuxième mise à jour, Android ne le redemande pas
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("synckai.apk", 0, release.size).use { file ->
                val copied = source.open(release).use { it.copyTo(file) }
                if (copied != release.size) throw IOException("$copied / ${release.size}")
                session.fsync(file)
            }
        }
        return id
    }

    private fun install() {
        val answer = PendingIntent.getBroadcast(context, 0, Intent(context, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        marker(context).createNewFile()
        // Android a pu oublier la session, l'application restée ouverte
        runCatching { installer.openSession(session).use { it.commit(answer.intentSender) } }.onFailure { installed(PackageInstaller.STATUS_FAILURE) }
    }

    companion object {
        /** Posé juste avant l'installation : la version suivante sait qu'elle vient d'ici. */
        fun marker(context: Context) = File(context.filesDir, "updating")
    }
}

/** Les réponses d'Android à une installation, puis le premier réveil de la nouvelle version. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as SyncKaiApp).container
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // L'installation a fermé SyncKai : la notification permet d'y revenir
            if (AppUpdater.marker(context).delete()) container.syncNotifier.updated()
            return
        }
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> container.updater.installed(status)
        }
    }
}

package app.synckai.android.service

import android.app.Activity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** `NEW` : au Play Store, pas encore téléchargée. `READY` : il ne manque que le redémarrage. */
enum class UpdateStep { NONE, NEW, DOWNLOADING, READY }

/** `later` : la personne redémarrera plus tard, le bandeau ne revient pas avant la prochaine ouverture de l'application. */
data class UpdateState(val step: UpdateStep = UpdateStep.NONE, val later: Boolean = false)

/** La mise à jour depuis l'application, par Google Play : il demande l'accord, télécharge et installe. Installée autrement, SyncKai n'y voit jamais de nouvelle version. */
class AppUpdater(private val manager: AppUpdateManager, private val onRefuse: (Int) -> Unit) {
    private val shown = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = shown.asStateFlow()

    /** Dernière version proposée : une seule fois par ouverture de l'application. */
    private var asked = 0

    init {
        manager.registerListener { follow(it.installStatus()) }
    }

    /** `refused` : version déjà refusée, qui n'est plus proposée que si la personne appuie elle-même. */
    fun check(launcher: ActivityResultLauncher<IntentSenderRequest>, refused: Int, pressed: Boolean = false) {
        // Sans réseau ou hors du Play Store, Google répond par une erreur : il n'y a rien à dire
        manager.appUpdateInfo.addOnSuccessListener { info ->
            if (follow(info.installStatus())) return@addOnSuccessListener
            val version = info.availableVersionCode()
            val new = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
            shown.update { it.copy(step = if (new) UpdateStep.NEW else UpdateStep.NONE) }
            if (!new || (!pressed && (version == refused || version == asked))) return@addOnSuccessListener
            asked = version
            // L'écran a pu se fermer pendant la réponse
            runCatching { manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE)) }
        }
    }

    /** La réponse à la question de Google Play. */
    fun answered(result: Int) {
        if (result == Activity.RESULT_CANCELED) onRefuse(asked)
    }

    /** Ferme l'application et la rouvre dans sa nouvelle version. */
    fun restart() {
        manager.completeUpdate()
    }

    fun later() = shown.update { it.copy(later = true) }

    /** `false` si rien n'est en route. */
    private fun follow(status: Int): Boolean {
        val step = when (status) {
            InstallStatus.PENDING, InstallStatus.DOWNLOADING -> UpdateStep.DOWNLOADING
            InstallStatus.DOWNLOADED -> UpdateStep.READY
            InstallStatus.FAILED, InstallStatus.CANCELED -> UpdateStep.NONE
            else -> return false
        }
        shown.update { it.copy(step = step) }
        return step != UpdateStep.NONE
    }
}

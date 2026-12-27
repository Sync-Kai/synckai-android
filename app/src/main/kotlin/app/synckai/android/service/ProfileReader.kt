package app.synckai.android.service

import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.Profile
import app.synckai.android.data.parseProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Les statistiques d'AniList bougent peu : une lecture par heure suffit. */
private const val FRESH_MS = 3_600_000L

/** `profile` : `null` tant que rien n'a été lu avec ce compte. */
data class ProfileState(val profile: Profile? = null, val loading: Boolean = false, val failed: Boolean = false)

/** Profil AniList de la personne connectée, gardé en mémoire seulement. */
class ProfileReader(
    private val scope: CoroutineScope,
    private val account: AniListAccount,
    private val list: AniListList,
    private val journal: Journal,
) {
    private val shown = MutableStateFlow(ProfileState())
    private var readAt = 0L
    val state: StateFlow<ProfileState> = shown.asStateFlow()

    init {
        // Déconnexion, session expirée ou autre compte : rien ne reste du profil précédent
        scope.launch { account.account.collect { shown.value = ProfileState() } }
    }

    fun refresh() {
        val session = account.account.value?.takeIf { it.connected } ?: return
        val now = shown.value
        if (now.loading || (now.profile != null && System.currentTimeMillis() - readAt in 0 until FRESH_MS)) return
        shown.update { it.copy(loading = true, failed = false) }
        scope.launch {
            val profile = load(session)
            // Le compte a changé pendant la lecture : la réponse n'est plus la sienne
            if (account.account.value != session) return@launch
            if (profile != null) readAt = System.currentTimeMillis()
            shown.update { ProfileState(profile ?: it.profile, failed = profile == null) }
        }
    }

    private suspend fun load(session: Account): Profile? {
        val reply = account.open(session)?.let { list.profile(it) } ?: ApiReply.InvalidToken
        if (reply == ApiReply.InvalidToken) {
            journal.log("compte", "AniList ne reconnaît plus la connexion")
            account.reject(session)
        }
        return (reply as? ApiReply.Data)?.data?.let(::parseProfile)
    }
}

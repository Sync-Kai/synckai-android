package app.synckai.android.data

import android.net.Uri
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import java.net.HttpURLConnection

/** Client MyAnimeList de l'application (type « other », public, sans secret). */
const val MAL_CLIENT_ID = "e7bb9f8c6e3f440d632839a737ca111a"
private const val MAL_AUTHORIZE = "https://myanimelist.net/v1/oauth2/authorize"
private const val MAL_REDIRECT = "synckai://mal"
/** 48 octets donnent 64 caractères, entre les 43 et 128 de PKCE. */
private const val VERIFIER_BYTES = 48
private const val MAL_STATE_BYTES = 24
/** Un jeton n'expire pas au milieu d'un envoi. */
private const val REFRESH_MARGIN_MS = 5 * 60_000L

private class SignIn(val state: String, val verifier: String)

sealed interface MalToken {
    class Valid(val value: String) : MalToken
    /** Déconnecté, ou session refusée : il faut se reconnecter. */
    data object Closed : MalToken
    /** MyAnimeList ne répond pas : la session reste valide. */
    data object Later : MalToken
}

/** Connexion à MyAnimeList avec PKCE, sans mot de passe ni secret dans l'application. Le jeton dure peu et se renouvelle seul. */
class MalAccount(private val scope: CoroutineScope, private val store: DataStore<Account>, private val api: MalApi, private val journal: Journal) {
    /** `null` tant que rien n'est lu. */
    val account: StateFlow<Account?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)
    private var asked: SignIn? = null
    /** Deux renouvellements en même temps fermeraient la session. */
    private val refreshing = Mutex()

    /** Page de connexion à ouvrir dans le navigateur. MyAnimeList n'accepte que la méthode « plain ». */
    fun signInPage(): Uri {
        val now = SignIn(randomText(MAL_STATE_BYTES), randomText(VERIFIER_BYTES)).also { asked = it }
        return MAL_AUTHORIZE.toUri().buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", MAL_CLIENT_ID)
            .appendQueryParameter("code_challenge", now.verifier)
            .appendQueryParameter("code_challenge_method", "plain")
            .appendQueryParameter("state", now.state)
            .appendQueryParameter("redirect_uri", MAL_REDIRECT)
            .build()
    }

    /** Retour du navigateur. `false` : refusé par la personne, réponse qui n'est pas la nôtre, ou échange impossible. */
    suspend fun onRedirect(uri: Uri): Boolean {
        val expected = asked
        asked = null
        val code = expected?.let { parseMalRedirect(uri, it.state) }
        val grant = code?.let { api.token(mapOf("grant_type" to "authorization_code", "code" to it, "code_verifier" to expected.verifier, "redirect_uri" to MAL_REDIRECT)).data?.let(::parseMalGrant) }
        journal.log("compte", if (grant == null) "Connexion à MyAnimeList refusée ou incomplète" else "Connexion à MyAnimeList réussie")
        if (grant == null) return false
        // Reconnexion après un refus : les épisodes vus entre-temps partent aussi
        store.updateData { before -> grant.toAccount(if (before.expired) before.since else System.currentTimeMillis()) }
        return true
    }

    fun signOut() {
        scope.launch { store.updateData { Account() } }
    }

    /** Jeton en clair de la session ouverte à `since`, renouvelé s'il expire ou si MyAnimeList vient de refuser `rejected`. */
    suspend fun token(since: Long, rejected: String? = null): MalToken = withContext(NonCancellable) {
        refreshing.withLock {
            val now = store.data.first()
            if (!now.connected || now.since != since) return@withLock MalToken.Closed
            val current = now.token?.let(::unseal)
            if (current != null && current != rejected && now.expiresAt - REFRESH_MARGIN_MS > System.currentTimeMillis()) return@withLock MalToken.Valid(current)
            val refresh = now.refresh?.let(::unseal) ?: return@withLock close(now)
            val reply = api.token(mapOf("grant_type" to "refresh_token", "refresh_token" to refresh))
            if (reply.status == HttpURLConnection.HTTP_BAD_REQUEST || reply.status == HttpURLConnection.HTTP_UNAUTHORIZED) return@withLock close(now)
            val grant = reply.data?.let(::parseMalGrant) ?: return@withLock MalToken.Later
            // Déconnexion pendant le renouvellement : la session reste fermée
            val saved = store.updateData { if (it == now) grant.toAccount(since) else it }
            if (saved.since == since && saved.connected) MalToken.Valid(grant.access) else MalToken.Closed
        }
    }

    private suspend fun close(session: Account): MalToken {
        journal.log("compte", "MyAnimeList ne reconnaît plus la connexion")
        store.updateData { if (it == session) it.copy(token = null, refresh = null) else it }
        return MalToken.Closed
    }
}

private fun MalGrant.toAccount(since: Long) = Account(seal(access), System.currentTimeMillis() + seconds * 1000, since, seal(refresh))

@Serializable
internal data class MalGrant(@SerialName("access_token") val access: String, @SerialName("refresh_token") val refresh: String, @SerialName("expires_in") val seconds: Long)

internal fun parseMalGrant(data: JsonObject): MalGrant? = try {
    apiJson.decodeFromJsonElement(MalGrant.serializer(), data).takeIf { it.access.isNotEmpty() && it.refresh.isNotEmpty() && it.seconds > 0 }
} catch (_: SerializationException) {
    null
}

/** `synckai://mal?code=…&state=…` ; `null` si la réponse ne correspond pas à notre demande. */
internal fun parseMalRedirect(uri: Uri, state: String): String? {
    if (uri.getQueryParameter("state") != state || uri.getQueryParameter("error") != null) return null
    return uri.getQueryParameter("code")?.takeIf { it.isNotEmpty() }
}

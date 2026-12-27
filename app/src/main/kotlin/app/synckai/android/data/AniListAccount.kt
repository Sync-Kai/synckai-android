package app.synckai.android.data

import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Client AniList de l'application (public, sans secret). Son adresse de retour est `synckai://anilist`. */
const val ANILIST_CLIENT_ID = "61750"
private const val AUTHORIZE = "https://anilist.co/api/v2/oauth/authorize"
private const val KEY_ALIAS = "anilist-token"
private const val KEYSTORE = "AndroidKeyStore"
private const val CIPHER = "AES/GCM/NoPadding"
private const val TAG_BITS = 128
private const val STATE_BYTES = 24

/** Session d'un service. `token` : jeton chiffré, `null` quand le service l'a refusé ; `since` : date de la connexion ; `refresh` : jeton de renouvellement chiffré, MyAnimeList seulement. */
@Serializable
data class Account(val token: String? = null, val expiresAt: Long = 0, val since: Long = 0, val refresh: String? = null) {
    val connected: Boolean get() = token != null
    /** Date de la connexion, `null` si elle n'est pas ouverte. */
    val openSince: Long? get() = since.takeIf { connected }
    /** Déjà connecté, mais le service ne reconnaît plus le jeton. */
    val expired: Boolean get() = token == null && since > 0
}

/** Connexion par « Implicit Grant », sans mot de passe ni secret dans l'application. */
class AniListAccount(private val scope: CoroutineScope, private val store: DataStore<Account>, private val journal: Journal) {
    /** `null` tant que rien n'est lu. */
    val account: StateFlow<Account?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)
    private var state: String? = null

    /** Page de connexion à ouvrir dans le navigateur. `redirect_uri` n'est jamais envoyé : AniList refuserait la demande. */
    fun signInPage(): Uri {
        val value = randomText(STATE_BYTES).also { state = it }
        return AUTHORIZE.toUri().buildUpon()
            .appendQueryParameter("client_id", ANILIST_CLIENT_ID)
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter("state", value)
            .build()
    }

    /** Retour du navigateur. `false` : refusé par la personne, ou réponse qui ne correspond pas à notre demande. */
    fun onRedirect(uri: Uri): Boolean {
        val expected = state
        state = null
        val grant = expected?.let { parseRedirect(uri, it) }
        journal.log("compte", if (grant == null) "Connexion à AniList refusée ou incomplète" else "Connexion à AniList réussie")
        if (grant == null) return false
        val now = System.currentTimeMillis()
        val sealed = seal(grant.token)
        // Reconnexion après un refus : les épisodes vus entre-temps partent aussi
        scope.launch { store.updateData { before -> Account(sealed, now + grant.seconds * 1000, if (before.expired) before.since else now) } }
        return true
    }

    fun signOut() {
        scope.launch { store.updateData { Account() } }
    }

    /** Jeton refusé : seule la session qui l'a envoyé est fermée. */
    suspend fun reject(rejected: Account) {
        store.updateData { if (it == rejected) it.copy(token = null) else it }
    }

    /** Jeton en clair, au moment d'une requête seulement. `null` : expiré ou illisible, il faut se reconnecter. */
    fun open(account: Account): String? {
        if (account.expiresAt <= System.currentTimeMillis()) return null
        return account.token?.let(::unseal)
    }
}

internal fun randomText(bytes: Int): String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(bytes).also(SecureRandom()::nextBytes))

internal data class Grant(val token: String, val seconds: Long)

/** Le jeton arrive dans le fragment : `synckai://anilist#access_token=…&expires_in=…&state=…`. */
internal fun parseRedirect(uri: Uri, state: String): Grant? {
    val answer = "synckai://anilist?${uri.encodedFragment.orEmpty()}".toUri()
    if (answer.getQueryParameter("state") != state || answer.getQueryParameter("error") != null) return null
    val token = answer.getQueryParameter("access_token")?.takeIf { it.isNotEmpty() } ?: return null
    val seconds = answer.getQueryParameter("expires_in")?.toLongOrNull()?.takeIf { it > 0 } ?: return null
    return Grant(token, seconds)
}

/** Clé des jetons de tous les services, gardée par Android, impossible à extraire du téléphone. */
private fun key(): SecretKey {
    val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
    (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
    val spec = KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply { init(spec) }.generateKey()
}

internal fun seal(text: String): String {
    val cipher = Cipher.getInstance(CIPHER).apply { init(Cipher.ENCRYPT_MODE, key()) }
    val encoder = Base64.getEncoder()
    return encoder.encodeToString(cipher.iv) + ":" + encoder.encodeToString(cipher.doFinal(text.encodeToByteArray()))
}

internal fun unseal(sealed: String): String? = try {
    val (iv, data) = sealed.split(":").map(Base64.getDecoder()::decode)
    Cipher.getInstance(CIPHER).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv)) }.doFinal(data).decodeToString()
} catch (_: GeneralSecurityException) {
    null
}

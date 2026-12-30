package app.synckai.android.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import app.synckai.android.core.backup.copiesToDelete
import app.synckai.android.core.backup.copyDue
import app.synckai.android.core.backup.copyName
import app.synckai.android.data.BACKUP_TYPE
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.IOException
import java.time.ZoneId

/** `LOST` : dossier supprimé ou accès retiré ; `FAILED` : fichier créé, mais pas écrit jusqu'au bout. */
enum class CopyProblem { LOST, FAILED }

/** Hors de `Settings` : l'adresse du dossier ne vaut que sur ce téléphone et n'entre pas dans la copie. `written` : fichiers écrits ici, le plus ancien d'abord. */
@Serializable
data class AutoCopyState(val on: Boolean = false, val folder: String? = null, val last: Long = 0, val written: List<String> = emptyList(), val problem: CopyProblem? = null)

/** Dossiers choisis par la personne. Un fichier y est désigné par son identifiant. */
interface CopyFolders {
    fun keepAccess(folder: String)
    fun release(folder: String)

    /** `null` : le dossier n'est plus accessible. */
    fun create(folder: String, name: String): String?
    fun write(folder: String, file: String, text: String): Boolean

    /** Nom de chaque fichier, vide si le dossier ne peut pas être lu. */
    fun names(folder: String): Map<String, String>
    fun delete(folder: String, file: String): Boolean
}

/** Une copie par semaine dans le dossier choisi. Vérifiée chaque heure par `AlertJob` : une copie manquée part au passage suivant. */
class AutoCopy(private val scope: CoroutineScope, private val store: DataStore<AutoCopyState>, private val folders: CopyFolders, private val backup: suspend () -> String) {
    val state = store.data.stateIn(scope, SharingStarted.Eagerly, AutoCopyState())
    private val writing = Mutex()

    /** La première copie part tout de suite. Le même dossier garde la liste de ses copies : les plus anciennes partiront encore. */
    fun choose(folder: String, now: Long): Job = scope.launch {
        writing.withLock {
            val before = store.data.first().folder
            if (before != null && before != folder) folders.release(before)
            folders.keepAccess(folder)
            store.updateData { if (it.folder == folder) it.copy(on = true, problem = null) else AutoCopyState(on = true, folder = folder) }
            copy(folder, now)
        }
    }

    fun stop(): Job = scope.launch { store.updateData { it.copy(on = false, problem = null) }.folder?.let(folders::release) }

    suspend fun copyIfDue(now: Long) = writing.withLock {
        val current = store.data.first()
        val folder = current.folder
        if (current.on && folder != null && copyDue(current.last, now)) copy(folder, now)
    }

    private suspend fun copy(folder: String, now: Long) {
        val text = backup()
        withContext(Dispatchers.IO) {
            val file = folders.create(folder, copyName(now, ZoneId.systemDefault()))
            if (file == null || !folders.write(folder, file, text)) {
                // À moitié écrite, elle passerait pour la dernière bonne copie
                if (file != null) folders.delete(folder, file)
                store.updateData { it.copy(problem = if (file == null) CopyProblem.LOST else CopyProblem.FAILED) }
                return@withContext
            }
            val written = store.data.first().written + file
            val deleted = copiesToDelete(written, folders.names(folder)).filter { folders.delete(folder, it) }
            store.updateData { it.copy(last = now, written = written - deleted.toSet(), problem = null) }
        }
    }
}

/** Dossiers d'Android, sur le téléphone ou en ligne. */
class PhoneFolders(private val context: Context) : CopyFolders {
    private val resolver = context.contentResolver

    override fun keepAccess(folder: String) {
        attempt { resolver.takePersistableUriPermission(folder.toUri(), ACCESS) }
    }

    override fun release(folder: String) {
        attempt { resolver.releasePersistableUriPermission(folder.toUri(), ACCESS) }
    }

    override fun create(folder: String, name: String): String? = attempt {
        val tree = folder.toUri()
        DocumentsContract.createDocument(resolver, fileIn(folder, DocumentsContract.getTreeDocumentId(tree)), BACKUP_TYPE, name)?.let { DocumentsContract.getDocumentId(it) }
    }

    override fun write(folder: String, file: String, text: String): Boolean = attempt { context.write(fileIn(folder, file), text) } == true

    override fun names(folder: String): Map<String, String> = attempt {
        val tree = folder.toUri()
        val files = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        resolver.query(files, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0).orEmpty(), cursor.getString(1).orEmpty()) }
        }
    }.orEmpty()

    override fun delete(folder: String, file: String): Boolean = attempt { DocumentsContract.deleteDocument(resolver, fileIn(folder, file)) } == true

    private fun fileIn(folder: String, file: String): Uri = DocumentsContract.buildDocumentUriUsingTree(folder.toUri(), file)

    /** Le dossier appartient à une autre application : aucune de ses erreurs ne doit arrêter SyncKai. */
    private fun <T> attempt(block: () -> T): T? = try {
        block()
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }

    private companion object {
        const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}

internal fun Context.write(uri: Uri, text: String): Boolean = try {
    contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.encodeToByteArray()) } != null
} catch (_: IOException) {
    false
} catch (_: SecurityException) {
    false
}

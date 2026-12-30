package app.synckai.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException

private const val MAX_KEPT = 30
private const val MAX_AGE_MS = 3 * 24 * 3_600_000L

/** Ce que la personne a ouvert ces derniers jours, pour le revoir aussitôt, même sans réseau. Dans le cache du téléphone : Android peut l'effacer. Rien n'est lu d'avance. */
class KeptAnswers(private val folder: File) {
    private val oneAtATime = Mutex()

    /** `null` s'il n'y est pas, est trop ancien ou illisible. */
    suspend fun <T> read(name: String, serializer: KSerializer<T>): T? = onDisk {
        val file = File(folder, name).takeIf { it.isRecent() } ?: return@onDisk null
        try {
            apiJson.decodeFromString(serializer, file.readText())
        } catch (_: SerializationException) {
            null
        }
    }

    suspend fun <T> write(name: String, serializer: KSerializer<T>, value: T) = onDisk {
        folder.mkdirs()
        // Coupée en route, l'écriture ne laisse pas un fichier à moitié plein
        val draft = File(folder, "$name.tmp")
        draft.writeText(apiJson.encodeToString(serializer, value))
        draft.renameTo(File(folder, name))
        folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }.filterIndexed { index, file -> index >= MAX_KEPT || !file.isRecent() }.forEach { it.delete() }
    }

    suspend fun clear() = onDisk { folder.listFiles()?.forEach { it.delete() } }

    private fun File.isRecent() = System.currentTimeMillis() - lastModified() in 0 until MAX_AGE_MS

    /** Une panne du disque n'empêche rien : la réponse sera relue. */
    private suspend fun <T> onDisk(block: suspend () -> T): T? = withContext(Dispatchers.IO) {
        oneAtATime.withLock {
            try {
                block()
            } catch (_: IOException) {
                null
            }
        }
    }
}

package app.synckai.android.data

import app.synckai.android.core.list.translatable
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Ce que SyncKai demande à un traducteur, de l'anglais vers `language` (« fr »). */
interface SynopsisEngine {
    suspend fun ready(language: String): Boolean
    suspend fun download(language: String)
    suspend fun translate(text: String, language: String): String

    /** Langues téléchargées, sans l'anglais, fourni avec ML Kit. */
    suspend fun languages(): List<String>
    suspend fun remove(language: String)
}

/** ML Kit de Google : le texte est traduit sur le téléphone. */
object OnDeviceTranslator : SynopsisEngine {
    override suspend fun ready(language: String): Boolean = RemoteModelManager.getInstance().isModelDownloaded(TranslateRemoteModel.Builder(language).build()).await()

    // Wi-Fi non exigé : la personne vient d'accepter le téléchargement, taille comprise
    override suspend fun download(language: String) {
        translator(language).use { it.downloadModelIfNeeded(DownloadConditions.Builder().build()).await<Void?>() }
    }

    /** Un paragraphe à la fois, pour garder les retours à la ligne. */
    override suspend fun translate(text: String, language: String): String =
        translator(language).use { translator -> text.lines().map { line -> translatable(line)?.let { translator.translate(it).await() } ?: line }.joinToString("\n") }

    override suspend fun languages(): List<String> =
        RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).await().map { it.language }.filter { it != TranslateLanguage.ENGLISH }.sorted()

    override suspend fun remove(language: String) {
        RemoteModelManager.getInstance().deleteDownloadedModel(TranslateRemoteModel.Builder(language).build()).await<Void?>()
    }

    private fun translator(language: String) =
        Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.ENGLISH).setTargetLanguage(language).build())
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { wait ->
    addOnSuccessListener { wait.resume(it) }
    addOnFailureListener { wait.resumeWithException(it) }
    addOnCanceledListener { wait.cancel() }
}

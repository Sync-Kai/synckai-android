package app.synckai.android.service

import app.synckai.android.data.Journal
import app.synckai.android.data.SynopsisEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Sans réseau, le téléchargement attendrait sans fin. */
private const val DOWNLOAD_MS = 180_000L
private const val TRANSLATE_MS = 30_000L

enum class TranslationStep { ASKING, DOWNLOADING, TRANSLATING, FAILED, DONE;
    val waiting get() = this == DOWNLOADING || this == TRANSLATING
}

/** Traduction du texte de la fiche `page` (`anime/12`) vers `language`. `text` : une fois faite. */
data class SynopsisTranslation(val page: String, val language: String, val step: TranslationStep, val text: String? = null)

/** Traduit à la demande. Les traductions faites sont gardées jusqu'à la fermeture de l'application. */
class SynopsisTranslator(private val scope: CoroutineScope, private val engine: SynopsisEngine, private val journal: Journal) {
    private val shown = MutableStateFlow<SynopsisTranslation?>(null)
    private val done = mutableMapOf<Pair<String, String>, String>()
    private var working: Job? = null
    val state = shown.asStateFlow()

    /** `accepted` : la personne a accepté de télécharger la langue. */
    fun translate(page: String, text: String, language: String, accepted: Boolean = false) {
        working?.cancel()
        fun show(step: TranslationStep, result: String? = null) { shown.value = SynopsisTranslation(page, language, step, result) }
        done[page to language]?.let { return show(TranslationStep.DONE, it) }
        show(if (accepted) TranslationStep.DOWNLOADING else TranslationStep.TRANSLATING)
        working = scope.launch {
            try {
                if (accepted) withTimeout(DOWNLOAD_MS) { engine.download(language) }
                else if (!engine.ready(language)) return@launch show(TranslationStep.ASKING)
                show(TranslationStep.TRANSLATING)
                val result = withTimeout(TRANSLATE_MS) { engine.translate(text, language) }
                done[page to language] = result
                show(TranslationStep.DONE, result)
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                journal.log("traduction", "Vers $language : échec (${e.javaClass.simpleName})")
                show(TranslationStep.FAILED)
            }
        }
    }

    /** Langues téléchargées. Aucune si ML Kit ne répond pas. */
    suspend fun languages(): List<String> = attempt { engine.languages() }.orEmpty()

    /** Rend celles qui restent. */
    suspend fun remove(language: String): List<String> {
        attempt { engine.remove(language) }
        return languages()
    }

    private suspend fun <T> attempt(work: suspend () -> T): T? = try {
        work()
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        journal.log("traduction", "Langues téléchargées : échec (${e.javaClass.simpleName})")
        null
    }

    /** Téléchargement refusé. */
    fun close() {
        working?.cancel()
        shown.value = null
    }
}

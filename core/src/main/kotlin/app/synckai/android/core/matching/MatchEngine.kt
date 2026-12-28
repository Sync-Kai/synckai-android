package app.synckai.android.core.matching

import app.synckai.android.core.model.Platform
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.QuickJsException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Épisode à retrouver. `minutes` : durée ; `anime` : la plateforme ou la personne l'a dit ; `day` : aujourd'hui, en jours depuis 1970. */
@Serializable
data class MatchQuery(
    val platform: String,
    val series: String,
    val season: Int?,
    val number: Int?,
    val title: String?,
    val minutes: Double?,
    val anime: Boolean,
    val day: Long,
    val film: Boolean = false,
    val year: Int? = null,
) {
    constructor(platform: Platform, series: String, season: Int?, number: Int?, title: String?, minutes: Double?, anime: Boolean, day: Long, film: Boolean = false, year: Int? = null) :
        this(platform.name.lowercase(), series, season, number, title, minutes, anime, day, film, year)
}

@Serializable
enum class MatchStatus {
    @SerialName("high") SURE,
    @SerialName("low") TO_CONFIRM,
    @SerialName("ignored") IGNORED,
    @SerialName("not-found") NOT_FOUND,
}

/** Fiche AniList proposée. `progress` : numéro de l'épisode dans cette fiche, `null` s'il n'y tient pas. */
@Serializable
data class EntryChoice(val id: Int, val title: String, val format: String?, val episodes: Int?, val year: Int?, val progress: Int?, val cover: String? = null)

@Serializable
data class Match(val status: MatchStatus, val mediaId: Int?, val progress: Int?, val reason: String, val choices: List<EntryChoice>)

/** Ce que le moteur demande à AniList : une liste de fiches par recherche, ou une seule pour des identifiants. */
sealed interface CatalogRequest {
    data class Search(val titles: List<String>) : CatalogRequest
    data class ByIds(val ids: List<Int>) : CatalogRequest
}

/** Une étape du moteur : une demande (`search` ou `ids`), ou le résultat. */
@Serializable
private data class Step(val search: List<String>? = null, val ids: List<Int>? = null, val result: Match? = null)

private val source by lazy { MatchEngine::class.java.getResource("/engine.js")!!.readText() }

/** Le moteur de correspondance de l'extension, inchangé, exécuté par QuickJS (dossier `engine/`). */
object MatchEngine {
    /** `null` si `answer` n'a pas pu répondre, ou si le moteur échoue. */
    suspend fun find(query: MatchQuery, answer: suspend (CatalogRequest) -> List<JsonArray>?): Match? = try {
        withContext(Dispatchers.Default) { run("start", Json.encodeToString(MatchQuery.serializer(), query), answer) }
    } catch (_: QuickJsException) {
        null
    }

    /** Épisode complet de l'extension : sert à vérifier que les résultats sont les mêmes. */
    internal suspend fun findFull(episode: JsonObject, answer: suspend (CatalogRequest) -> List<JsonArray>?): Match? =
        run("startFull", episode.toString(), answer)

    private suspend fun run(function: String, episode: String, answer: suspend (CatalogRequest) -> List<JsonArray>?): Match? {
        val js = QuickJs.create(Dispatchers.Default)
        try {
            js.evaluate<Any?>("$source\nnull")
            var step = js.call(function, episode)
            while (step.result == null) {
                val request = step.search?.let(CatalogRequest::Search) ?: CatalogRequest.ByIds(step.ids.orEmpty())
                val media = answer(request) ?: return null
                step = js.call("next", Json.encodeToString(ListSerializer(JsonArray.serializer()), media))
            }
            return step.result
        } finally {
            js.close()
        }
    }

    /** Un texte JSON est aussi un texte JavaScript valide. */
    private suspend fun QuickJs.call(function: String, argument: String): Step =
        Json.decodeFromString(Step.serializer(), evaluate<String>("engine.$function(${Json.encodeToString(String.serializer(), argument)})"))
}

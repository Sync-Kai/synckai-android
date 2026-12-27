package app.synckai.android.data

import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Publique ; `mediaListEntry` reste vide sans compte. */
internal const val FIND_ANIME = "query(\$search:String){Page(perPage:20){media(search:\$search,type:ANIME,isAdult:false,sort:SEARCH_MATCH){" +
    "id title{userPreferred english}coverImage{medium}format seasonYear startDate{year}episodes averageScore mediaListEntry{status}}}}"

/** Résultat d'une recherche. `english` : seulement s'il diffère ; `listed` : statut dans la liste de la personne. */
data class FoundAnime(val id: Int, val title: String, val english: String?, val cover: String?, val format: String?, val year: Int?, val episodes: Int?, val score: Int?, val listed: ListStatus?)

/** `null` si la réponse n'a pas la forme attendue. */
internal fun parseFound(data: JsonObject): List<FoundAnime>? = data.read("Page", FoundPage.serializer())?.media?.map { it.toFound() }

@Serializable private data class FoundPage(val media: List<FoundMedia>)
@Serializable private data class FoundTitle(val userPreferred: String? = null, val english: String? = null)
@Serializable private data class FoundCover(val medium: String? = null)
@Serializable private data class FoundDate(val year: Int? = null)
@Serializable private data class FoundEntry(val status: ListStatus? = null)

@Serializable
private data class FoundMedia(
    val id: Int,
    val title: FoundTitle = FoundTitle(),
    val coverImage: FoundCover = FoundCover(),
    val format: String? = null,
    val seasonYear: Int? = null,
    val startDate: FoundDate = FoundDate(),
    val episodes: Int? = null,
    val averageScore: Int? = null,
    val mediaListEntry: FoundEntry? = null,
) {
    fun toFound(): FoundAnime {
        val name = title.userPreferred ?: title.english ?: "#$id"
        return FoundAnime(id, name, title.english?.takeUnless { it.equals(name, ignoreCase = true) }, coverImage.medium?.takeIf { it.startsWith("https://") }, format, seasonYear ?: startDate.year, episodes, averageScore, mediaListEntry?.status)
    }
}

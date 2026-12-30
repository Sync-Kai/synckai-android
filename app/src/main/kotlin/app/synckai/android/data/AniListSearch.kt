package app.synckai.android.data

import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Publique ; `mediaListEntry` reste vide sans compte. Un filtre absent des variables est ignoré par AniList. */
internal const val FIND_ANIME = "query(\$page:Int,\$search:String,\$genres:[String],\$tags:[String],\$year:Int,\$season:MediaSeason,\$format:MediaFormat,\$status:MediaStatus,\$sort:[MediaSort]){Page(page:\$page,perPage:30){pageInfo{hasNextPage}" +
    "media(search:\$search,genre_in:\$genres,tag_in:\$tags,seasonYear:\$year,season:\$season,format:\$format,status:\$status,type:ANIME,isAdult:false,sort:\$sort){" +
    "id title{userPreferred english}coverImage{medium}format seasonYear startDate{year}episodes averageScore mediaListEntry{status}}}}"

/** Résultat d'une recherche. `english` : seulement s'il diffère ; `listed` : statut dans la liste de la personne. */
data class FoundAnime(val id: Int, val title: String, val english: String?, val cover: String?, val format: String?, val year: Int?, val episodes: Int?, val score: Int?, val listed: ListStatus?)

/** Une page de résultats. `more` : il y en a d'autres. */
data class FoundPage(val items: List<FoundAnime>, val more: Boolean = false)

/** `null` si la réponse n'a pas la forme attendue. */
internal fun parseFound(data: JsonObject): FoundPage? = data.read("Page", RawFound.serializer())?.let { page -> FoundPage(page.media.map { it.toFound() }, page.pageInfo.hasNextPage) }

@Serializable private data class RawFound(val media: List<FoundMedia>, val pageInfo: RawNext = RawNext())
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

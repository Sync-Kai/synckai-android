package app.synckai.android.data

import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** AniList ne sait pas chercher par date dans une liste : elle est lue entière, à l'ouverture du bilan ou de la garde-robe. */
internal const val YEAR_LIST = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME){lists{entries{status score(format:POINT_10_DECIMAL)completedAt{year month day}" +
    "media{id isAdult episodes duration genres tags{name rank}title{userPreferred}coverImage{large}}}}}}"

/** `null` si la réponse n'a pas la forme attendue. Une série rangée aussi dans une liste personnalisée ne compte qu'une fois. */
internal fun parseYear(data: JsonObject): List<YearEntry>? =
    data.read("MediaListCollection", YearCollection.serializer())?.lists?.flatMap { it.entries }?.distinctBy { it.media.id }?.map {
        val media = it.media
        YearEntry(media.id, media.title.userPreferred ?: "#${media.id}", media.coverImage.large.image(), it.status, it.score, media.episodes ?: 0, media.duration ?: 0, media.genres, it.completedAt?.toDate(), media.tags.map { tag -> AnimeTag(tag.name, tag.rank) }, media.isAdult)
    }

@Serializable private data class YearCollection(val lists: List<YearGroup> = emptyList())
@Serializable private data class YearGroup(val entries: List<YearListed> = emptyList())
@Serializable private data class YearListed(val status: ListStatus, val score: Double = 0.0, val completedAt: YearDate? = null, val media: YearMedia)
@Serializable private data class YearDate(val year: Int? = null, val month: Int? = null, val day: Int? = null) {
    fun toDate() = year?.let { PartialDate(it, month, day) }
}
@Serializable private data class YearMedia(val id: Int, val isAdult: Boolean = false, val episodes: Int? = null, val duration: Int? = null, val genres: List<String> = emptyList(), val tags: List<YearTag> = emptyList(), val title: YearTitle = YearTitle(), val coverImage: YearCover = YearCover())
@Serializable private data class YearTag(val name: String, val rank: Int = 0)
@Serializable private data class YearTitle(val userPreferred: String? = null)
@Serializable private data class YearCover(val large: String? = null)

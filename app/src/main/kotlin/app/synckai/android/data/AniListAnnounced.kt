package app.synckai.android.data

import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.ListedAnime
import app.synckai.android.core.list.Upcoming
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

private const val RELEASE = "id type format status title{userPreferred}coverImage{medium}startDate{year month day}season seasonYear"
internal const val WHOLE_LIST = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME){lists{entries{status media{$RELEASE}}}}}"
internal const val SEQUELS = "query(\$ids:[Int]){Page(perPage:50){media(id_in:\$ids,type:ANIME){relations{edges{relationType node{$RELEASE}}}}}}"

/** Fiches demandées par page de suites. */
const val SEQUELS_PER_PAGE = 50

internal fun parseWholeList(data: JsonObject): List<ListedAnime>? =
    data.read("MediaListCollection", WholeList.serializer())?.lists?.flatMap { it.entries }?.map { ListedAnime(it.media.id, it.status, it.media.toUpcoming()) }?.distinctBy { it.id }

/** Suites à venir ou en diffusion de ces fiches. */
internal fun parseSequels(data: JsonObject): List<Upcoming>? =
    data.read("Page", SequelPage.serializer())?.media?.flatMap { it.relations.edges }?.filter { it.relationType == "SEQUEL" && it.node.type == "ANIME" }?.mapNotNull { it.node.toUpcoming() }

@Serializable private data class WholeList(val lists: List<Group> = emptyList())
@Serializable private data class Group(val entries: List<Entry> = emptyList())
@Serializable private data class Entry(val status: ListStatus, val media: Media)
@Serializable private data class SequelPage(val media: List<Source>)
@Serializable private data class Source(val relations: Relations = Relations())
@Serializable private data class Relations(val edges: List<Edge> = emptyList())
@Serializable private data class Edge(val relationType: String? = null, val node: Media)
@Serializable private data class Title(val userPreferred: String? = null)
@Serializable private data class Cover(val medium: String? = null)
@Serializable private data class FuzzyDate(val year: Int? = null, val month: Int? = null, val day: Int? = null)

@Serializable
private data class Media(
    val id: Int,
    val type: String? = null,
    val format: String? = null,
    val status: AiringStatus? = null,
    val title: Title = Title(),
    val coverImage: Cover = Cover(),
    val startDate: FuzzyDate = FuzzyDate(),
    val season: AnimeSeason? = null,
    val seasonYear: Int? = null,
) {
    /** `null` pour une fiche déjà terminée, annulée, ou sans format. */
    fun toUpcoming(): Upcoming? {
        if (format == null || (status != AiringStatus.NOT_YET_RELEASED && status != AiringStatus.RELEASING)) return null
        val cover = coverImage.medium?.takeIf { it.startsWith("https://") }
        return Upcoming(id, title.userPreferred ?: "#$id", cover, format, status == AiringStatus.RELEASING, startDate.year, startDate.month, startDate.day, season, seasonYear)
    }
}

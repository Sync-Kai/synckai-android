package app.synckai.android.data

import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.ListedAnime
import app.synckai.android.core.list.Upcoming
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

private const val RELEASE = "id idMal isAdult type format status title{userPreferred}coverImage{medium}startDate{year month day}season seasonYear"
internal const val WHOLE_LIST = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME){lists{entries{status media{$RELEASE}}}}}"
internal const val SEQUELS = "query(\$ids:[Int]){Page(perPage:50){media(id_in:\$ids,type:ANIME){title{userPreferred}relations{edges{relationType node{$RELEASE}}}}}}"
internal const val BY_MAL_SEQUELS = "query(\$ids:[Int]){Page(perPage:50){media(idMal_in:\$ids,type:ANIME){$RELEASE relations{edges{relationType node{$RELEASE}}}}}}"

/** Fiches demandées par page de suites. */
const val SEQUELS_PER_PAGE = 50

internal fun parseWholeList(data: JsonObject): List<ListedAnime>? =
    data.read("MediaListCollection", WholeList.serializer())?.lists?.flatMap { it.entries }?.map { ListedAnime(it.media.id, it.status, it.media.toUpcoming()) }?.distinctBy { it.id }

/** Fiches d'une liste MyAnimeList. `statuses` : son contenu, par numéro MyAnimeList. */
internal fun parseMalSources(data: JsonObject, statuses: Map<Int, ListStatus>): List<ListedAnime>? =
    data.read("Page", UpcomingPage.serializer())?.media?.mapNotNull { media -> statuses[media.idMal]?.let { ListedAnime(media.id, it, media.toUpcoming()) } }

/** Suites à venir ou en diffusion de ces fiches. */
internal fun parseSequels(data: JsonObject): List<Upcoming>? =
    data.read("Page", SequelPage.serializer())?.media?.flatMap { source ->
        source.relations.edges.filter { it.relationType == "SEQUEL" && it.node.type == "ANIME" }.mapNotNull { it.node.toUpcoming()?.copy(sequelOf = source.title.userPreferred) }
    }

@Serializable private data class WholeList(val lists: List<WholeGroup> = emptyList())
@Serializable private data class WholeGroup(val entries: List<WholeEntry> = emptyList())
@Serializable private data class WholeEntry(val status: ListStatus, val media: UpcomingMedia)
@Serializable private data class UpcomingPage(val media: List<UpcomingMedia>)
@Serializable private data class SequelPage(val media: List<SequelSource>)
@Serializable private data class SequelSource(val title: UpcomingTitle = UpcomingTitle(), val relations: SequelRelations = SequelRelations())
@Serializable private data class SequelRelations(val edges: List<SequelEdge> = emptyList())
@Serializable private data class SequelEdge(val relationType: String? = null, val node: UpcomingMedia)
@Serializable private data class UpcomingTitle(val userPreferred: String? = null)
@Serializable private data class UpcomingCover(val medium: String? = null)
@Serializable private data class StartDate(val year: Int? = null, val month: Int? = null, val day: Int? = null)

@Serializable
private data class UpcomingMedia(
    val id: Int,
    val idMal: Int? = null,
    val type: String? = null,
    val format: String? = null,
    val status: AiringStatus? = null,
    val title: UpcomingTitle = UpcomingTitle(),
    val coverImage: UpcomingCover = UpcomingCover(),
    val startDate: StartDate = StartDate(),
    val season: AnimeSeason? = null,
    val seasonYear: Int? = null,
) {
    /** `null` pour une fiche déjà terminée, annulée, ou sans format. */
    fun toUpcoming(): Upcoming? {
        if (format == null || (status != AiringStatus.NOT_YET_RELEASED && status != AiringStatus.RELEASING)) return null
        val cover = coverImage.medium?.takeIf { it.startsWith("https://") }
        return Upcoming(id, title.userPreferred ?: "#$id", cover, format, status == AiringStatus.RELEASING, startDate.year, startDate.month, startDate.day, season, seasonYear, malId = idMal)
    }
}

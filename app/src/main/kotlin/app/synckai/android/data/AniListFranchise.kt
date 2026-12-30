package app.synckai.android.data

import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.FranchiseEntry
import app.synckai.android.core.list.FranchisePage
import app.synckai.android.core.list.Related
import app.synckai.android.core.sync.ListEntry
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Fiches par page : la limite d'AniList. */
const val FRANCHISE_PER_PAGE = 50

private const val NODE = "id isAdult type format status duration title{userPreferred}coverImage{medium}startDate{year month day}season seasonYear externalLinks{url}"
internal const val FRANCHISE = "query(\$ids:[Int]){Page(perPage:$FRANCHISE_PER_PAGE){media(id_in:\$ids,type:ANIME){$NODE relations{edges{relationType node{$NODE}}}}}}"
internal const val LIST_ENTRIES = "query(\$ids:[Int]){Page(perPage:$FRANCHISE_PER_PAGE){media(id_in:\$ids,type:ANIME){id mediaListEntry{status progress}}}}"

/** Fiches demandées et leurs relations directes, sans les mangas ni les romans. */
internal fun parseFranchise(data: JsonObject): List<FranchisePage>? = data.read("Page", RelationPage.serializer())?.media?.map { media ->
    FranchisePage(media.toEntry(), media.relations.edges.mapNotNull { edge -> edge.node?.takeIf { it.type == "ANIME" }?.let { Related(edge.relationType.orEmpty(), it.toEntry()) } })
}

/** Entrées de la personne pour ces fiches ; une fiche hors de sa liste est absente. */
internal fun parseListEntries(data: JsonObject): Map<Int, ListEntry>? =
    data.read("Page", EntryPage.serializer())?.media?.mapNotNull { media -> media.mediaListEntry?.let { media.id to it } }?.toMap()

@Serializable private data class EntryPage(val media: List<EntryNode>)
@Serializable private data class EntryNode(val id: Int, val mediaListEntry: ListEntry? = null)
@Serializable private data class RelationPage(val media: List<RelatedMedia>)
@Serializable private data class RelatedList(val edges: List<RelationEdge> = emptyList())
@Serializable private data class RelationEdge(val relationType: String? = null, val node: RelatedMedia? = null)
@Serializable private data class RelatedTitle(val userPreferred: String? = null)
@Serializable private data class RelatedCover(val medium: String? = null)
@Serializable private data class RelatedDate(val year: Int? = null, val month: Int? = null, val day: Int? = null)
@Serializable private data class RelatedLink(val url: String? = null)

@Serializable
private data class RelatedMedia(
    val id: Int,
    val type: String? = null,
    val format: String? = null,
    val status: AiringStatus? = null,
    val duration: Int? = null,
    val title: RelatedTitle = RelatedTitle(),
    val coverImage: RelatedCover = RelatedCover(),
    val startDate: RelatedDate = RelatedDate(),
    val season: AnimeSeason? = null,
    val seasonYear: Int? = null,
    val externalLinks: List<RelatedLink> = emptyList(),
    val relations: RelatedList = RelatedList(),
) {
    fun toEntry() = FranchiseEntry(
        id, title.userPreferred ?: "#$id", coverImage.medium?.takeIf { it.startsWith("https://") }, format, status, duration,
        startDate.year, startDate.month, startDate.day, season, seasonYear, externalLinks.map { it.url }.toPlatformLinks(),
    )
}

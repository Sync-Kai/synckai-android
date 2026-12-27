package app.synckai.android.data

import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeCharacter
import app.synckai.android.core.list.AnimeDetails
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.plainSynopsis
import app.synckai.android.core.list.Ranking
import app.synckai.android.core.list.RelatedAnime
import app.synckai.android.core.list.Relation
import app.synckai.android.core.list.StaffMember
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.Serializable

/** Publique ; `mediaListEntry` reste vide sans compte. */
internal const val ANIME_PAGE = "query(\$id:Int!){Media(id:\$id,type:ANIME){id idMal title{userPreferred english native}synonyms coverImage{extraLarge color}bannerImage format season seasonYear startDate{year month day}endDate{year month day}" +
    "episodes duration averageScore genres status description(asHtml:false)nextAiringEpisode{episode airingAt}studios(isMain:true){nodes{id name}}externalLinks{url}mediaListEntry{status progress repeat notes}" +
    "source(version:3)popularity favourites trailer{id site}rankings{rank type allTime season year}tags{name rank isMediaSpoiler isGeneralSpoiler}stats{scoreDistribution{score amount}}" +
    "characters(sort:[ROLE,RELEVANCE,ID],perPage:12){edges{role node{id name{full}image{medium}}voiceActors(language:JAPANESE,sort:[RELEVANCE,ID]){name{full}}}}" +
    "staff(sort:[RELEVANCE,ID],perPage:8){edges{role node{id name{full}}}}relations{edges{relationType(version:2)node{id type title{userPreferred}coverImage{large}}}}}}"

internal fun parseAnimePage(data: JsonObject): AnimePage? = data.read("Media", PageMedia.serializer())?.toPage()

private const val MAX_TITLES = 3

/** Les autres écritures ne serviraient pas aux langues de l'application ; le titre original est à part. */
private val LATIN = Regex("""[\p{IsLatin}\P{L}]+""")
private const val MAX_RELATED = 12
private const val MAX_RANK = 100
private val YOUTUBE_ID = Regex("[\\w-]{6,20}")

internal fun String?.image() = this?.takeIf { it.startsWith("https://") }

@Serializable private data class PageTitle(val userPreferred: String? = null, val english: String? = null, val native: String? = null)
@Serializable private data class PageCover(val extraLarge: String? = null, val large: String? = null, val color: String? = null)
@Serializable private data class PageDate(val year: Int? = null, val month: Int? = null, val day: Int? = null) {
    fun toDate() = year?.let { PartialDate(it, month?.takeIf { it in 1..12 }, day?.takeIf { it in 1..31 }) }
}
@Serializable private data class PageTrailer(val id: String? = null, val site: String? = null)
@Serializable private data class PageRanking(val rank: Int, val type: String? = null, val allTime: Boolean? = null, val season: AnimeSeason? = null, val year: Int? = null)
@Serializable private data class PageTag(val name: String, val rank: Int? = null, val isMediaSpoiler: Boolean? = null, val isGeneralSpoiler: Boolean? = null)
@Serializable private data class PageStats(val scoreDistribution: List<PageScore>? = null)
@Serializable private data class PageScore(val score: Int, val amount: Int)
@Serializable private data class PageName(val full: String? = null)
@Serializable private data class PageImage(val medium: String? = null)
@Serializable private data class PagePerson(val id: Int? = null, val name: PageName = PageName(), val image: PageImage? = null)
@Serializable private data class PagePeople(val edges: List<PageRole> = emptyList())
@Serializable private data class PageRole(val role: String? = null, val node: PagePerson = PagePerson(), val voiceActors: List<PagePerson>? = null)
@Serializable private data class PageRelations(val edges: List<PageRelation> = emptyList())
@Serializable private data class PageRelation(val relationType: String? = null, val node: PageRelated? = null)
@Serializable private data class PageRelated(val id: Int, val type: String? = null, val title: PageTitle = PageTitle(), val coverImage: PageCover = PageCover())
@Serializable private data class PageAiring(val episode: Int, val airingAt: Long)
@Serializable private data class PageStudios(val nodes: List<PageStudio> = emptyList())
@Serializable private data class PageStudio(val id: Int? = null, val name: String? = null)
@Serializable private data class PageEntry(val status: ListStatus, val progress: Int = 0, val repeat: Int = 0, val notes: String? = null)
@Serializable private data class PageLink(val url: String? = null)

@Serializable
private data class PageMedia(
    val id: Int,
    val idMal: Int? = null,
    val title: PageTitle = PageTitle(),
    val coverImage: PageCover = PageCover(),
    val bannerImage: String? = null,
    val format: String? = null,
    val season: AnimeSeason? = null,
    val seasonYear: Int? = null,
    val startDate: PageDate = PageDate(),
    val episodes: Int? = null,
    val duration: Int? = null,
    val averageScore: Int? = null,
    val genres: List<String> = emptyList(),
    val status: AiringStatus? = null,
    val description: String? = null,
    val nextAiringEpisode: PageAiring? = null,
    val studios: PageStudios = PageStudios(),
    val externalLinks: List<PageLink> = emptyList(),
    val mediaListEntry: PageEntry? = null,
    val synonyms: List<String> = emptyList(),
    val source: String? = null,
    val endDate: PageDate = PageDate(),
    val popularity: Int? = null,
    val favourites: Int? = null,
    val trailer: PageTrailer? = null,
    val rankings: List<PageRanking> = emptyList(),
    val tags: List<PageTag> = emptyList(),
    val stats: PageStats? = null,
    val characters: PagePeople = PagePeople(),
    val staff: PagePeople = PagePeople(),
    val relations: PageRelations = PageRelations(),
) {
    fun toPage(): AnimePage {
        val name = title.userPreferred ?: title.english ?: "#$id"
        return AnimePage(
            id, name, title.english?.takeUnless { it.equals(name, ignoreCase = true) }, coverImage.extraLarge.image(), bannerImage.image(), coverImage.color, format,
            season.takeIf { seasonYear != null }, seasonYear ?: startDate.year, episodes, duration, averageScore, studios.nodes.firstNotNullOfOrNull { it.name }, genres,
            plainSynopsis(description), status, nextAiringEpisode?.let { NextEpisode(it.episode, it.airingAt * 1000) }, externalLinks.map { it.url }.toPlatformLinks(), idMal, mediaListEntry?.let { ListEntry(it.status, it.progress, it.repeat) }, mediaListEntry?.notes?.trim()?.ifEmpty { null }, details(name),
        )
    }

    private fun details(shown: String) = AnimeDetails(
        native = title.native?.takeIf { it.isNotBlank() && it != shown },
        otherTitles = synonyms.filter { it.isNotBlank() && it != shown && it != title.english && it != title.native && LATIN.matches(it) }.distinct().take(MAX_TITLES),
        source = source,
        start = startDate.toDate(),
        end = endDate.toDate(),
        popularity = popularity?.takeIf { it > 0 },
        favourites = favourites?.takeIf { it > 0 },
        rankings = bestRankings(),
        tags = tags.filter { it.isMediaSpoiler != true && it.isGeneralSpoiler != true && it.rank != null }.sortedByDescending { it.rank }.map { AnimeTag(it.name, it.rank ?: 0) },
        characters = characters.edges.mapNotNull { edge -> edge.node.name.full?.let { AnimeCharacter(it, edge.node.image?.medium.image(), edge.role == "MAIN", edge.voiceActors?.firstNotNullOfOrNull { voice -> voice.name.full }, edge.node.id) } },
        staff = staff.edges.mapNotNull { edge -> edge.node.name.full?.let { StaffMember(it, edge.role.orEmpty().trim(), edge.node.id) } },
        // AniList compte de 10 en 10, sur 100 ; une note que personne n'a donnée manque. Sans moyenne, il y a trop peu de votes
        scores = stats?.scoreDistribution.orEmpty().associate { it.score / 10 to it.amount }.let { given -> if (averageScore == null || given.values.sum() == 0) emptyMap() else (1..10).associateWith { given[it] ?: 0 } },
        trailer = trailer?.takeIf { it.site == "youtube" }?.id?.takeIf { YOUTUBE_ID.matches(it) }?.let { "https://www.youtube.com/watch?v=$it" },
        related = relations.edges.mapNotNull { edge ->
            val relation = Relation.entries.find { it.name == edge.relationType }
            val anime = edge.node?.takeIf { it.type == "ANIME" }
            if (relation == null || anime == null) null else RelatedAnime(anime.id, anime.title.userPreferred ?: "#${anime.id}", anime.coverImage.large.image(), relation)
        }.sortedBy { it.relation }.take(MAX_RELATED),
        studios = studios.nodes.mapNotNull { studio -> if (studio.id == null || studio.name == null) null else PersonLink(PersonKind.STUDIO, studio.id, studio.name) },
    )

    /** Un classement par popularité et un par note, le plus large d'abord : de tous les temps, de l'année, de la saison. Au-delà du centième, il n'apprend rien. */
    private fun bestRankings() = listOf("RATED", "POPULAR").mapNotNull { type ->
        rankings.filter { it.type == type && it.rank <= MAX_RANK }.minByOrNull { if (it.allTime == true) 0 else if (it.season == null) 1 else 2 }
            ?.let { Ranking(it.rank, type == "POPULAR", it.season.takeIf { _ -> it.allTime != true }, it.year.takeIf { _ -> it.allTime != true }) }
    }
}

package app.synckai.android.data

import app.synckai.android.core.list.mostUseful
import app.synckai.android.core.list.Critique
import kotlinx.serialization.json.JsonElement
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeCharacter
import app.synckai.android.core.list.AnimeDetails
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.Origin
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.plainSynopsis
import app.synckai.android.core.list.Ranking
import app.synckai.android.core.list.RelatedAnime
import app.synckai.android.core.list.Relation
import app.synckai.android.core.list.MediaReview
import app.synckai.android.core.profile.orderedStatuses
import app.synckai.android.core.list.StaffMember
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.Serializable

private const val REVIEWS = "{nodes{id summary score rating ratingAmount user{id name}}}"
internal const val CRITIQUE = "query(\$id:Int){Review(id:\$id){id summary body(asHtml:false)score rating ratingAmount createdAt user{id name avatar{medium}}}}"

/** Publique ; `mediaListEntry` reste vide sans compte. */
internal const val ANIME_PAGE = "query(\$id:Int!){Media(id:\$id,type:ANIME){id idMal isAdult title{userPreferred english native}synonyms coverImage{extraLarge color}bannerImage format season seasonYear startDate{year month day}endDate{year month day}" +
    "episodes duration averageScore genres status description(asHtml:false)nextAiringEpisode{episode airingAt}studios(isMain:true){nodes{id name}}producers:studios(isMain:false){nodes{id name}}externalLinks{url}mediaListEntry{status progress repeat notes score(format:POINT_10_DECIMAL)startedAt{year month day}completedAt{year month day}customLists}" +
    "source(version:3)popularity favourites isFavourite trailer{id site}rankings{rank type allTime season year}tags{name rank isMediaSpoiler isGeneralSpoiler}meanScore stats{scoreDistribution{score amount}statusDistribution{status amount}}reviews(sort:RATING_DESC,perPage:10)$REVIEWS harsh:reviews(sort:SCORE,perPage:3)$REVIEWS " +
    "characters(sort:[ROLE,RELEVANCE,ID],perPage:12){edges{role node{id name{full}image{medium}}voiceActors(language:JAPANESE,sort:[RELEVANCE,ID]){name{full}}}}" +
    "staff(sort:[RELEVANCE,ID],perPage:8){edges{role node{id name{full}}}}relations{edges{relationType(version:2)node{id type isAdult popularity format status(version:2)chapters volumes startDate{year}endDate{year}title{userPreferred}coverImage{large}mediaListEntry{status}}}}}}"

internal fun parseCritique(data: JsonObject): Critique? = data.read("Review", WholeReview.serializer())?.let { Critique(it.id, it.user.toLink(), it.summary.orEmpty().trim(), it.body, it.score, it.rating ?: 0, it.ratingAmount ?: 0, it.createdAt * 1000) }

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
@Serializable private data class PageStats(val scoreDistribution: List<PageScore>? = null, val statusDistribution: List<PageStatus>? = null)
@Serializable private data class PageStatus(val status: ListStatus? = null, val amount: Int = 0)
@Serializable private data class PageReviews(val nodes: List<PageReview> = emptyList())
@Serializable private data class PageReview(val id: Int, val summary: String? = null, val score: Int? = null, val rating: Int? = null, val ratingAmount: Int? = null, val user: PageMember? = null) {
    fun toReview() = summary?.trim()?.ifEmpty { null }?.let { MediaReview(id, user?.name.orEmpty(), it, score, user?.id, rating ?: 0, ratingAmount ?: 0) }
}
@Serializable private data class WholeReview(val id: Int, val summary: String? = null, val body: String, val score: Int? = null, val rating: Int? = null, val ratingAmount: Int? = null, val createdAt: Long, val user: RawMember)
@Serializable private data class PageMember(val id: Int? = null, val name: String? = null)
@Serializable private data class PageScore(val score: Int, val amount: Int)
@Serializable private data class PageName(val full: String? = null)
@Serializable private data class PageImage(val medium: String? = null)
@Serializable private data class PagePerson(val id: Int? = null, val name: PageName = PageName(), val image: PageImage? = null)
@Serializable private data class PagePeople(val edges: List<PageRole> = emptyList())
@Serializable private data class PageRole(val role: String? = null, val node: PagePerson = PagePerson(), val voiceActors: List<PagePerson>? = null)
@Serializable private data class PageRelations(val edges: List<PageRelation> = emptyList())
@Serializable private data class PageRelation(val relationType: String? = null, val node: PageRelated? = null)
@Serializable private data class PageRelated(val id: Int, val type: String? = null, val popularity: Int? = null, val title: PageTitle = PageTitle(), val coverImage: PageCover = PageCover(), val isAdult: Boolean? = null, val format: String? = null, val status: AiringStatus? = null, val chapters: Int? = null, val volumes: Int? = null, val startDate: PageDate = PageDate(), val endDate: PageDate = PageDate(), val mediaListEntry: PageListed? = null) {
    fun toOrigin() = Origin(id, title.userPreferred ?: "#$id", coverImage.large.image(), format, status, chapters?.takeIf { it > 0 }, volumes?.takeIf { it > 0 }, startDate.year, endDate.year, mediaListEntry?.status)
}
@Serializable private data class PageListed(val status: ListStatus? = null)
@Serializable private data class PageAiring(val episode: Int, val airingAt: Long)
@Serializable private data class PageStudios(val nodes: List<PageStudio> = emptyList())
@Serializable private data class PageStudio(val id: Int? = null, val name: String? = null) {
    fun toLink() = if (id == null || name == null) null else PersonLink(PersonKind.STUDIO, id, name)
}
@Serializable private data class PageEntry(val status: ListStatus, val progress: Int = 0, val repeat: Int = 0, val notes: String? = null, val score: Double = 0.0, val startedAt: PageDate = PageDate(), val completedAt: PageDate = PageDate(), val customLists: JsonElement? = null)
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
    val producers: PageStudios = PageStudios(),
    val meanScore: Int? = null,
    val reviews: PageReviews = PageReviews(),
    val harsh: PageReviews = PageReviews(),
    val externalLinks: List<PageLink> = emptyList(),
    val mediaListEntry: PageEntry? = null,
    val synonyms: List<String> = emptyList(),
    val source: String? = null,
    val endDate: PageDate = PageDate(),
    val popularity: Int? = null,
    val favourites: Int? = null,
    val isFavourite: Boolean? = null,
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
            plainSynopsis(description), status, nextAiringEpisode?.let { NextEpisode(it.episode, it.airingAt * 1000) }, externalLinks.map { it.url }.toPlatformLinks(), idMal, mediaListEntry?.let { ListEntry(it.status, it.progress, it.repeat) }, mediaListEntry?.notes?.trim()?.ifEmpty { null },
            mediaListEntry?.score?.takeIf { it > 0 }, mediaListEntry?.startedAt?.toDate(), mediaListEntry?.completedAt?.toDate(), details(name), customLists = mediaListEntry?.customLists.toCustomLists(),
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
        loved = isFavourite == true,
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
        studios = studios.nodes.mapNotNull { it.toLink() },
        producers = producers.nodes.mapNotNull { it.toLink() }.distinctBy { it.id },
        mean = meanScore?.takeIf { it > 0 },
        statuses = orderedStatuses(stats?.statusDistribution.orEmpty().mapNotNull { row -> row.status?.let { it to row.amount } }.toMap()),
        reviews = reviews.nodes.mapNotNull { it.toReview() }.mostUseful().take(3),
        harsh = harsh.nodes.mapNotNull { it.toReview() },
        // Une longue série en a plusieurs (One Piece : un roman, un recueil…) : la plus suivie est l'œuvre d'origine
        origin = relations.edges.filter { it.relationType == "SOURCE" }.mapNotNull { it.node }.filter { it.type == "MANGA" && it.isAdult != true }.maxByOrNull { it.popularity ?: 0 }?.toOrigin(),
    )

    /** Un classement par popularité et un par note, le plus large d'abord : de tous les temps, de l'année, de la saison. Au-delà du centième, il n'apprend rien. */
    private fun bestRankings() = listOf("RATED", "POPULAR").mapNotNull { type ->
        rankings.filter { it.type == type && it.rank <= MAX_RANK }.minByOrNull { if (it.allTime == true) 0 else if (it.season == null) 1 else 2 }
            ?.let { Ranking(it.rank, type == "POPULAR", it.season.takeIf { _ -> it.allTime != true }, it.year.takeIf { _ -> it.allTime != true }) }
    }
}

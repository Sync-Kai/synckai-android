package app.synckai.android.data

import app.synckai.android.core.list.Friend
import app.synckai.android.core.list.RecoItem
import app.synckai.android.core.list.Candidate
import app.synckai.android.core.list.Liked
import app.synckai.android.core.list.RatedEntry
import app.synckai.android.core.list.RecoCard
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Seed
import app.synckai.android.core.list.decode
import app.synckai.android.core.list.isRelevantTag
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

private const val TAGS = "genres tags{name rank isMediaSpoiler}"
private const val CARD = "id isAdult format episodes averageScore $TAGS title{userPreferred}coverImage{large color}bannerImage startDate{year}seasonYear externalLinks{url}relations{edges{relationType node{id}}}"
internal const val RATED_LIST = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME){lists{entries{status score media{id}}}}}"
/** 50 séries de 10 recommandations passent en une requête (mesuré pour l'extension). */
internal const val RECOMMENDATIONS =
    "query(\$ids:[Int]){Page(perPage:50){media(id_in:\$ids){id isAdult title{userPreferred}$TAGS recommendations(sort:RATING_DESC,perPage:10){nodes{rating mediaRecommendation{$CARD}}}}}}"
internal const val BEST_OF_SEASON = "query(\$season:MediaSeason,\$year:Int){Page(perPage:20){media(type:ANIME,season:\$season,seasonYear:\$year,sort:SCORE_DESC,isAdult:false){$CARD}}}"

/** « À regarder », pour le tirage de « Ma liste ». */
internal const val PLANNED = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME,status:PLANNING){lists{entries{createdAt media{$CARD status}}}}}"

/** Les notes des membres suivis, parmi `ids`. */
internal const val FRIEND_SCORES = "query(\$ids:[Int],\$page:Int){Page(page:\$page,perPage:50){pageInfo{hasNextPage}mediaList(mediaId_in:\$ids,isFollowing:true,sort:SCORE_DESC){mediaId status progress score(format:POINT_10_DECIMAL)user{id name avatar{medium}}}}}"
internal const val RELATIONS = "query(\$ids:[Int]){Page(perPage:50){media(id_in:\$ids){relations{edges{relationType node{id}}}}}}"

/** Remontages de ces œuvres : seule l'œuvre d'origine les désigne comme résumés. */
internal fun parseRecaps(data: JsonObject): Set<Int>? = data.read("Page", ParentPage.serializer())
    ?.media?.flatMap { it.relations.edges }?.filter { it.relationType == "SUMMARY" }?.mapNotNull { it.node?.id }?.toSet()

/** Deux listes, avec les notes sur la même échelle. AniList refuse la demande quand l'une est privée. */
internal const val BOTH_LISTS = "query(\$me:Int!,\$them:Int!){mine:MediaListCollection(userId:\$me,type:ANIME){...rated}theirs:MediaListCollection(userId:\$them,type:ANIME){...rated}}" +
    "fragment rated on MediaListCollection{lists{entries{status score(format:POINT_100)media{id}}}}"
internal const val CARDS = "query(\$ids:[Int]){Page(perPage:50){media(id_in:\$ids,sort:SCORE_DESC){$CARD status}}}"

internal fun parseBothLists(data: JsonObject): Pair<List<RatedEntry>, List<RatedEntry>>? =
    parseRatedList(data, ScoreFormat.POINT_100, "mine")?.let { mine -> parseRatedList(data, ScoreFormat.POINT_100, "theirs")?.let { mine to it } }

/** Sans ce qui n'est pas encore sorti. */
internal fun parseCards(data: JsonObject): List<Candidate>? =
    data.read("Page", SeasonPage.serializer())?.media?.filter { it.status != "NOT_YET_RELEASED" }?.map { it.toCandidate(0) }

/** Liste entière avec les notes, ramenées sur 10. */
internal fun parseRatedList(data: JsonObject, format: ScoreFormat, key: String = "MediaListCollection"): List<RatedEntry>? = data.read(key, RatedList.serializer())
    ?.lists?.flatMap { it.entries }?.map { entry -> RatedEntry(entry.media.id, entry.status, entry.score.takeIf { it > 0 }?.let(format::decode)) }?.distinctBy { it.id }

/** `seeds` : séries aimées, sans celles pour adultes. `found` : ce que chacune fait recommander. */
internal data class RecoPage(val seeds: List<Seed>, val found: Map<Int, List<Candidate>>)

internal fun parseRecommendations(data: JsonObject, liked: List<Liked>): RecoPage? {
    val media = data.read("Page", SeedPage.serializer())?.media?.filterNot { it.isAdult }?.associateBy { it.id } ?: return null
    return RecoPage(
        liked.mapNotNull { series -> media[series.id]?.let { Seed(series, it.title.userPreferred ?: "#${it.id}", it.genres, it.tags.relevant()) } },
        media.mapValues { (_, seed) -> seed.recommendations.nodes.mapNotNull { node -> node.mediaRecommendation?.toCandidate(node.rating) } },
    )
}

internal fun parseSeason(data: JsonObject): List<Candidate>? = data.read("Page", SeasonPage.serializer())?.media?.map { it.toCandidate(0) }

/** Ce qui se regarde dès maintenant : ni à venir, ni suite d'un anime de cette même liste. Chacun a la même chance. */
internal fun parsePlanned(data: JsonObject): List<RecoItem>? {
    val found = data.read("MediaListCollection", PlannedList.serializer())?.lists?.flatMap { it.entries }?.distinctBy { it.media.id } ?: return null
    val ids = found.mapTo(HashSet()) { it.media.id }
    return found.filter { it.media.status != "NOT_YET_RELEASED" }.mapNotNull { entry ->
        entry.media.toCandidate(0).takeIf { !it.adult && it.prequels.none(ids::contains) }?.let { RecoItem(it.card, 1.0, since = entry.createdAt.takeIf { at -> at > 0 }?.times(1000)) }
    }
}

/** Une page de notes, par anime. */
class ScorePage(val scores: List<Pair<Int, Friend>>, val more: Boolean)

internal fun parseFriendScores(data: JsonObject): ScorePage? = data.read("Page", ScoresPage.serializer())?.let { page ->
    ScorePage(page.mediaList.mapNotNull { entry -> if (entry?.user == null || entry.status == null) null else entry.mediaId to Friend(entry.user.toLink(), entry.status, entry.progress ?: 0, entry.score) }, page.pageInfo.hasNextPage)
}

@Serializable private data class ScoresPage(val mediaList: List<ScoreNode?>, val pageInfo: RawNext = RawNext())
@Serializable private data class ScoreNode(val mediaId: Int, val status: ListStatus? = null, val progress: Int? = null, val score: Double? = null, val user: RawMember? = null)

private fun List<RecoTag>.relevant() = filter { isRelevantTag(it.rank, it.isMediaSpoiler) }.map { it.name }

@Serializable private data class RatedList(val lists: List<RatedGroup> = emptyList())
@Serializable private data class RatedGroup(val entries: List<RatedNode> = emptyList())
@Serializable private data class RatedNode(val status: ListStatus, val score: Double = 0.0, val media: RatedMedia)
@Serializable private data class PlannedList(val lists: List<PlannedGroup> = emptyList())
@Serializable private data class PlannedGroup(val entries: List<PlannedNode> = emptyList())
@Serializable private data class PlannedNode(val createdAt: Long = 0, val media: RecoMedia)
@Serializable private data class RatedMedia(val id: Int)
@Serializable private data class ParentPage(val media: List<ParentMedia>)
@Serializable private data class ParentMedia(val relations: RecoRelations = RecoRelations())
@Serializable private data class SeasonPage(val media: List<RecoMedia>)
@Serializable private data class SeedPage(val media: List<SeedMedia>)
@Serializable private data class RecoTitle(val userPreferred: String? = null)
@Serializable private data class RecoTag(val name: String, val rank: Int? = null, val isMediaSpoiler: Boolean = false)
@Serializable private data class RecoCover(val large: String? = null, val color: String? = null)
@Serializable private data class RecoDate(val year: Int? = null)
@Serializable private data class RecoLink(val url: String? = null)
@Serializable private data class RecoRelations(val edges: List<RecoEdge> = emptyList())
@Serializable private data class RecoEdge(val relationType: String? = null, val node: RatedMedia? = null)
@Serializable private data class RecoNodes(val nodes: List<RecoNode> = emptyList())
@Serializable private data class RecoNode(val rating: Int = 0, val mediaRecommendation: RecoMedia? = null)

@Serializable
private data class SeedMedia(
    val id: Int,
    val isAdult: Boolean = false,
    val title: RecoTitle = RecoTitle(),
    val genres: List<String> = emptyList(),
    val tags: List<RecoTag> = emptyList(),
    val recommendations: RecoNodes = RecoNodes(),
)

@Serializable
private data class RecoMedia(
    val id: Int,
    val isAdult: Boolean = false,
    val format: String? = null,
    val status: String? = null,
    val episodes: Int? = null,
    val averageScore: Int? = null,
    val genres: List<String> = emptyList(),
    val tags: List<RecoTag> = emptyList(),
    val title: RecoTitle = RecoTitle(),
    val coverImage: RecoCover = RecoCover(),
    val bannerImage: String? = null,
    val startDate: RecoDate = RecoDate(),
    val seasonYear: Int? = null,
    val externalLinks: List<RecoLink> = emptyList(),
    val relations: RecoRelations = RecoRelations(),
) {
    fun toCandidate(votes: Int) = Candidate(
        RecoCard(
            id, title.userPreferred ?: "#$id", format, startDate.year ?: seasonYear, episodes, averageScore, genres, tags.relevant(),
            coverImage.large?.takeIf { it.startsWith("https://") }, bannerImage?.takeIf { it.startsWith("https://") }, coverImage.color, externalLinks.map { it.url }.toPlatformLinks(),
        ),
        votes,
        isAdult,
        linked("PREQUEL"),
        linked("PARENT"),
    )

    private fun linked(type: String) = relations.edges.filter { it.relationType == type }.mapNotNull { it.node?.id }
}

package app.synckai.android.data

import app.synckai.android.core.profile.VoicedRole
import app.synckai.android.core.profile.AnimeCast
import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** AniList ne sait pas chercher par date dans une liste : elle est lue entière, à l'ouverture du bilan ou de la garde-robe. */
internal const val YEAR_LIST = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME){lists{entries{status score(format:POINT_10_DECIMAL)completedAt{year month day}" +
    "media{id isAdult episodes duration genres tags{name rank}title{userPreferred}coverImage{large}}}}}}"

/** Voix japonaises et studio des séries terminées. Dix personnages par anime : au-delà, ce sont des passages. */
internal const val YEAR_CAST = "query(\$ids:[Int]){Page(perPage:50){media(id_in:\$ids,type:ANIME){id isAdult studios(isMain:true){nodes{name isAnimationStudio}}" +
    "characters(sort:[ROLE,RELEVANCE,ID],perPage:10){edges{node{name{full}image{medium}}voiceActors(language:JAPANESE,sort:[RELEVANCE,ID]){id name{full}image{large}}}}}}}"

internal fun parseCast(data: JsonObject): List<AnimeCast>? = data.read("Page", CastPage.serializer())?.media?.map { media ->
    val roles = media.characters.edges.mapNotNull { edge ->
        val voice = edge.voiceActors.orEmpty().firstOrNull() ?: return@mapNotNull null
        VoicedRole(voice.id, voice.name.full ?: return@mapNotNull null, voice.image.large.image(), edge.node.name.full ?: return@mapNotNull null, edge.node.image.medium.image())
    }
    AnimeCast(media.id, roles, media.studios.nodes.let { all -> all.find { it.isAnimationStudio } ?: all.firstOrNull() }?.name)
}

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
@Serializable private data class CastPage(val media: List<CastMedia> = emptyList())
@Serializable private data class CastMedia(val id: Int, val studios: CastStudios = CastStudios(), val characters: CastCharacters = CastCharacters())
@Serializable private data class CastStudios(val nodes: List<CastStudio> = emptyList())
@Serializable private data class CastStudio(val name: String, val isAnimationStudio: Boolean = false)
@Serializable private data class CastCharacters(val edges: List<CastEdge> = emptyList())
@Serializable private data class CastEdge(val node: CastCharacter, val voiceActors: List<CastVoice>? = null)
@Serializable private data class CastCharacter(val name: CastName = CastName(), val image: CastImage = CastImage())
@Serializable private data class CastVoice(val id: Int, val name: CastName = CastName(), val image: CastImage = CastImage())
@Serializable private data class CastName(val full: String? = null)
@Serializable private data class CastImage(val medium: String? = null, val large: String? = null)

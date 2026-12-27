package app.synckai.android.data

import app.synckai.android.core.list.Person
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.profile.daysWatched
import app.synckai.android.core.profile.decades
import app.synckai.android.core.profile.orderedStatuses
import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.profile.scoreColumns
import app.synckai.android.core.profile.Tally
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.Serializable

/** Même requête que l'extension (`background/anilist/viewer.ts`). */
private const val STATS = "mediaListOptions{scoreFormat}statistics{anime{" +
    "count episodesWatched minutesWatched meanScore statuses{status count}scores(sort:MEAN_SCORE){score count}" +
    "genres(limit:6,sort:COUNT_DESC){genre count meanScore}formats{format count}" +
    "studios(limit:5,sort:COUNT_DESC){studio{name}count}releaseYears{releaseYear count}}}"
internal const val PROFILE = "{Viewer{id name siteUrl avatar{medium}$STATS}}"

/** Public. Le texte libre du membre n'est pas demandé. */
internal const val MEMBER = "query(\$id:Int){User(id:\$id){id name siteUrl avatar{medium large}$STATS" +
    "favourites{anime(perPage:25){nodes{id isAdult title{userPreferred}coverImage{medium}seasonYear}}characters(perPage:25){nodes{id name{full}image{medium}}}}}}"

/** Profil de la personne sur un service : privé, jamais noté dans le journal ni gardé sur le téléphone. */
data class Profile(val name: String, val picture: String?, val page: String, val stats: ProfileStats)

internal fun parseMember(data: JsonObject): Person? = data.read("User", RawProfile.serializer())?.toPerson()

internal fun parseProfile(data: JsonObject): Profile? = data.read("Viewer", RawProfile.serializer())?.toProfile()

@Serializable private data class RawPicture(val medium: String? = null, val large: String? = null)
@Serializable private data class RawFavourites(val anime: RoleMedias = RoleMedias(), val characters: RolePeople = RolePeople())
@Serializable private data class RawOptions(val scoreFormat: ScoreFormat? = null)
@Serializable private data class RawStatistics(val anime: RawAnime = RawAnime())
@Serializable private data class RawStatus(val status: ListStatus? = null, val count: Int = 0)
@Serializable private data class RawScore(val score: Double = 0.0, val count: Int = 0)
@Serializable private data class RawGenre(val genre: String? = null, val count: Int = 0, val meanScore: Double = 0.0)
@Serializable private data class RawFormat(val format: String? = null, val count: Int = 0)
@Serializable private data class RawStudioName(val name: String? = null)
@Serializable private data class RawStudio(val studio: RawStudioName = RawStudioName(), val count: Int = 0)
@Serializable private data class RawYear(val releaseYear: Int? = null, val count: Int = 0)

@Serializable
private data class RawAnime(
    val count: Int = 0,
    val episodesWatched: Int = 0,
    val minutesWatched: Int = 0,
    val meanScore: Double = 0.0,
    val statuses: List<RawStatus> = emptyList(),
    val scores: List<RawScore> = emptyList(),
    val genres: List<RawGenre> = emptyList(),
    val formats: List<RawFormat> = emptyList(),
    val studios: List<RawStudio> = emptyList(),
    val releaseYears: List<RawYear> = emptyList(),
) {
    fun toStats(format: ScoreFormat?) = ProfileStats(
        animes = count,
        episodes = episodesWatched,
        days = daysWatched(minutesWatched),
        format = format ?: ScoreFormat.POINT_10,
        mean = meanScore.takeIf { it > 0 },
        statuses = orderedStatuses(statuses.mapNotNull { row -> row.status?.let { it to row.count } }.toMap()),
        // Format inconnu : le sens des notes l'est aussi
        scores = if (format == null) emptyMap() else scoreColumns(scores.associate { it.score to it.count }, format),
        genres = genres.mapNotNull { row -> row.genre?.let { Tally(it, row.count, row.meanScore.takeIf { mean -> mean > 0 }) } },
        formats = formats.mapNotNull { row -> row.format?.let { Tally(it, row.count) } },
        studios = studios.mapNotNull { row -> row.studio.name?.let { Tally(it, row.count) } },
        decades = decades(releaseYears.mapNotNull { row -> row.releaseYear?.let { it to row.count } }.toMap()),
    )
}

@Serializable
private data class RawProfile(
    val id: Int,
    val name: String,
    val siteUrl: String? = null,
    val avatar: RawPicture = RawPicture(),
    val mediaListOptions: RawOptions = RawOptions(),
    val statistics: RawStatistics = RawStatistics(),
    val favourites: RawFavourites = RawFavourites(),
) {
    fun toPerson() = Person(
        PersonKind.MEMBER,
        id,
        name,
        toProfile().page,
        picture = (avatar.large ?: avatar.medium).image(),
        works = favourites.anime.nodes.mapNotNull { it.toRole() },
        characters = favourites.characters.nodes.mapNotNull { it.toLink(PersonKind.CHARACTER) },
        stats = statistics.anime.takeIf { it.count > 0 }?.toStats(mediaListOptions.scoreFormat),
    )

    fun toProfile() = Profile(
        name = name,
        picture = avatar.medium?.takeIf { it.startsWith("https://") },
        page = siteUrl?.takeIf { it.startsWith("https://anilist.co/") } ?: "https://anilist.co/user/$id",
        stats = statistics.anime.toStats(mediaListOptions.scoreFormat),
    )
}

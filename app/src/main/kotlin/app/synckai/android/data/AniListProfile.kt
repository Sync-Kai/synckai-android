package app.synckai.android.data

import app.synckai.android.core.list.Person
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.profile.daysWatched
import app.synckai.android.core.profile.decades
import app.synckai.android.core.profile.everyYear
import app.synckai.android.core.profile.orderedLengths
import app.synckai.android.core.profile.orderedStatuses
import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.profile.scoreColumns
import app.synckai.android.core.profile.Tally
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.Serializable

/** La requête de l'extension (`background/anilist/viewer.ts`), et ce qu'AniList compte de plus. */
private const val STATS = "mediaListOptions{scoreFormat}statistics{anime{" +
    "count episodesWatched minutesWatched meanScore standardDeviation statuses{status count}scores(sort:MEAN_SCORE){score count}" +
    "genres(limit:6,sort:COUNT_DESC){genre count meanScore}formats{format count}" +
    "studios(limit:5,sort:COUNT_DESC){studio{id name}count}releaseYears{releaseYear count}startYears{startYear count}lengths{length count}countries(sort:COUNT_DESC){country count}" +
    "tags(limit:6,sort:COUNT_DESC){tag{name}count meanScore}voiceActors(limit:5,sort:COUNT_DESC){voiceActor{id name{full}}count}staff(limit:5,sort:COUNT_DESC){staff{id name{full}}count}}}"
private val COUNTRY = Regex("[A-Z]{2}")
private const val FAVOURITES = "favourites{anime(perPage:25){nodes{id isAdult title{userPreferred}coverImage{medium}seasonYear}}characters(perPage:25){nodes{id name{full}image{medium}}}" +
    "staff(perPage:25){nodes{id name{full}image{medium}}}studios(perPage:25){nodes{id name}}}"
internal const val PROFILE = "{Viewer{id name siteUrl bannerImage avatar{medium large}$STATS$FAVOURITES}}"

/** Public. Le texte libre du membre n'est pas demandé. */
internal const val MEMBER = "query(\$id:Int){User(id:\$id){id name siteUrl bannerImage avatar{medium large}$STATS$FAVOURITES}}"

/** Profil de la personne sur un service, `favourites` chez AniList seulement : privé, jamais noté dans le journal ni gardé sur le téléphone. */
data class Profile(val name: String, val picture: String?, val page: String, val stats: ProfileStats, val favourites: Person? = null, val banner: String? = null)

internal fun parseMember(data: JsonObject): Person? = data.read("User", RawProfile.serializer())?.toPerson()

internal fun parseProfile(data: JsonObject): Profile? = data.read("Viewer", RawProfile.serializer())?.toProfile()

@Serializable private data class RawPicture(val medium: String? = null, val large: String? = null)
@Serializable private data class RawFavourites(val anime: RoleMedias = RoleMedias(), val characters: RolePeople = RolePeople(), val staff: RolePeople = RolePeople(), val studios: RawStudios = RawStudios())
@Serializable private data class RawStudios(val nodes: List<RawStudioName> = emptyList())
@Serializable private data class RawOptions(val scoreFormat: ScoreFormat? = null)
@Serializable private data class RawStatistics(val anime: RawAnime = RawAnime())
@Serializable private data class RawStatus(val status: ListStatus? = null, val count: Int = 0)
@Serializable private data class RawScore(val score: Double = 0.0, val count: Int = 0)
@Serializable private data class RawGenre(val genre: String? = null, val count: Int = 0, val meanScore: Double = 0.0)
@Serializable private data class RawFormat(val format: String? = null, val count: Int = 0)
@Serializable private data class RawStudioName(val id: Int? = null, val name: String? = null) {
    fun toLink() = if (id == null || name == null) null else PersonLink(PersonKind.STUDIO, id, name)
}
@Serializable private data class RawStudio(val studio: RawStudioName = RawStudioName(), val count: Int = 0)
@Serializable private data class RawYear(val releaseYear: Int? = null, val count: Int = 0)
@Serializable private data class RawStart(val startYear: Int? = null, val count: Int = 0)
@Serializable private data class RawLength(val length: String? = null, val count: Int = 0)
@Serializable private data class RawCountry(val country: String? = null, val count: Int = 0)
@Serializable private data class RawTagName(val name: String? = null)
@Serializable private data class RawTag(val tag: RawTagName = RawTagName(), val count: Int = 0, val meanScore: Double = 0.0)
@Serializable private data class RawVoice(val voiceActor: RolePerson? = null, val count: Int = 0)
@Serializable private data class RawStaff(val staff: RolePerson? = null, val count: Int = 0)

private fun RolePerson?.tally(count: Int): Tally? = this?.toLink(PersonKind.STAFF)?.let { Tally(it.name, count, link = it) }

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
    val standardDeviation: Double = 0.0,
    val startYears: List<RawStart> = emptyList(),
    val lengths: List<RawLength> = emptyList(),
    val countries: List<RawCountry> = emptyList(),
    val tags: List<RawTag> = emptyList(),
    val voiceActors: List<RawVoice> = emptyList(),
    val staff: List<RawStaff> = emptyList(),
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
        studios = studios.mapNotNull { row -> row.studio.name?.let { Tally(it, row.count, link = row.studio.toLink()) } },
        decades = decades(releaseYears.mapNotNull { row -> row.releaseYear?.let { it to row.count } }.toMap()),
        deviation = standardDeviation.takeIf { it > 0 && meanScore > 0 },
        tags = tags.mapNotNull { row -> row.tag.name?.let { Tally(it, row.count, row.meanScore.takeIf { mean -> mean > 0 }) } },
        countries = countries.mapNotNull { row -> row.country?.takeIf(COUNTRY::matches)?.let { Tally(it, row.count) } },
        lengths = orderedLengths(lengths.mapNotNull { row -> row.length?.let { Tally(it, row.count) } }),
        started = everyYear(startYears.mapNotNull { row -> row.startYear?.let { it to row.count } }.toMap()),
        voices = voiceActors.mapNotNull { it.voiceActor.tally(it.count) },
        staff = staff.mapNotNull { it.staff.tally(it.count) },
    )
}

@Serializable
private data class RawProfile(
    val id: Int,
    val name: String,
    val siteUrl: String? = null,
    val bannerImage: String? = null,
    val avatar: RawPicture = RawPicture(),
    val mediaListOptions: RawOptions = RawOptions(),
    val statistics: RawStatistics = RawStatistics(),
    val favourites: RawFavourites = RawFavourites(),
) {
    private val page get() = siteUrl?.takeIf { it.startsWith("https://anilist.co/") } ?: "https://anilist.co/user/$id"

    fun toPerson() = Person(
        PersonKind.MEMBER,
        id,
        name,
        page,
        picture = (avatar.large ?: avatar.medium).image(),
        banner = bannerImage.image(),
        works = favourites.anime.nodes.mapNotNull { it.toRole() },
        characters = favourites.characters.nodes.mapNotNull { it.toLink(PersonKind.CHARACTER) },
        people = favourites.staff.nodes.mapNotNull { it.toLink(PersonKind.STAFF) },
        studios = favourites.studios.nodes.mapNotNull { it.toLink() },
        stats = statistics.anime.takeIf { it.count > 0 }?.toStats(mediaListOptions.scoreFormat),
    )

    fun toProfile() = Profile(
        name = name,
        picture = (avatar.large ?: avatar.medium).image(),
        page = page,
        stats = statistics.anime.toStats(mediaListOptions.scoreFormat),
        favourites = toPerson(),
        banner = bannerImage.image(),
    )
}

package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable

@Serializable
enum class AnimeSeason { WINTER, SPRING, SUMMER, FALL }

/** Anime à venir ou en diffusion, avec la date de sortie à la précision qu'AniList connaît. */
@Serializable
data class Upcoming(
    val id: Int,
    val title: String,
    val cover: String? = null,
    val format: String,
    val airing: Boolean = false,
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null,
    val season: AnimeSeason? = null,
    val seasonYear: Int? = null,
    /** Pour une suite : la série de la liste qui la précède. */
    val sequelOf: String? = null,
    /** Numéro sur MyAnimeList, `null` si AniList ne le connaît pas. */
    val malId: Int? = null,
)

/** Ligne d'« Annoncées ». `status` : dans la liste de la personne ; `null` : suite qui n'y est pas encore. */
@Serializable
data class Announced(val anime: Upcoming, val status: ListStatus? = null)

/** Entrée de la liste entière. `upcoming` : seulement pour une fiche à venir ou en diffusion. */
data class ListedAnime(val id: Int, val status: ListStatus, val upcoming: Upcoming?)

private val FORMATS = setOf("TV", "TV_SHORT", "ONA", "MOVIE")

/** Statuts dont une suite est proposée : pas celles d'une série abandonnée, en pause ou pas commencée. */
private val SOURCES = setOf(ListStatus.COMPLETED, ListStatus.CURRENT, ListStatus.REPEATING)

/** Séries dont il faut chercher les suites. */
fun List<ListedAnime>.sequelSources(): List<Int> = filter { it.status in SOURCES }.map { it.id }.distinct()

/** Ce qui attend la personne : ses séries à venir, puis les suites absentes de sa liste (extension : `shared/sequels.ts`). */
fun announced(list: List<ListedAnime>, sequels: List<Upcoming>): List<Announced> {
    val ids = list.mapTo(HashSet()) { it.id }
    val listed = list.mapNotNull { entry -> entry.upcoming?.takeIf { entry.status == ListStatus.PLANNING || (entry.status == ListStatus.CURRENT && !it.airing) }?.let { Announced(it, entry.status) } }
    return (listed + sequels.filter { it.id !in ids }.map { Announced(it) }).filter { it.anime.format in FORMATS }.distinctBy { it.anime.id }
}

/** `season` absente : l'année seule ; `year` absente : aucune date. */
data class Period(val season: AnimeSeason?, val year: Int?)

private val Upcoming.period
    get() = when {
        year != null && month != null -> Period(AnimeSeason.entries[(month.coerceIn(1, 12) - 1) / 3], year)
        season != null && seasonYear != null -> Period(season, seasonYear)
        else -> Period(null, year)
    }

/** Dans l'ordre des sorties : une année sans saison après ses saisons, l'inconnu en dernier. */
fun List<Announced>.byPeriod(): List<Pair<Period, List<Announced>>> = groupBy { it.anime.period }.toList()
    .sortedWith(compareBy({ it.first.year ?: Int.MAX_VALUE }, { it.first.season?.ordinal ?: AnimeSeason.entries.size }))
    .map { (period, items) -> period to items.sortedWith(compareBy({ it.anime.month ?: 99 }, { it.anime.day ?: 99 }, { it.anime.title })) }

package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus

/** Dans l'ordre où une série les traverse. */
val STATUS_ORDER = listOf(ListStatus.CURRENT, ListStatus.PLANNING, ListStatus.COMPLETED, ListStatus.PAUSED, ListStatus.DROPPED, ListStatus.REPEATING)

/** Une liste de la personne sur AniList : celle d'un statut, ou une liste personnalisée (`name`). */
data class AnimeList(val status: ListStatus? = null, val name: String? = null, val animes: List<ListAnime> = emptyList()) {
    /** Reconnaît une liste d'une lecture à l'autre. */
    val key: String get() = name?.let { "custom/$it" } ?: "status/$status"
}

/** `score` : sur 10, 0 sans note ; `minutes` : par épisode ; `average` : note d'AniList, sur 100 ; `added` : en millisecondes, 0 si on ne le sait pas. */
data class ListAnime(
    val id: Int, val title: String, val cover: String? = null, val progress: Int = 0, val episodes: Int? = null, val score: Double = 0.0, val english: String? = null,
    val minutes: Int? = null, val format: String? = null, val genres: List<String> = emptyList(), val average: Int? = null, val added: Long = 0,
    /** Année de sortie, et si la personne a noté quand elle l'a fini : MyAnimeList ne le dit pas ici. */
    val year: Int? = null, val dated: Boolean = true,
) {
    /** Du premier au dernier épisode, `null` tant que leur nombre n'est pas connu. */
    val length: Int? get() = if (minutes == null || episodes == null) null else minutes * episodes
}

enum class ListSort { SCORE, ADDED, SHORTEST, AVERAGE, TITLE }

/** Les tris que ces animes permettent : MyAnimeList ne donne ici ni durée, ni date d'ajout, ni note moyenne. */
fun List<ListAnime>.sorts(): List<ListSort> = ListSort.entries.filter { sort ->
    when (sort) {
        ListSort.SCORE, ListSort.TITLE -> true
        ListSort.ADDED -> any { it.added > 0 }
        ListSort.SHORTEST -> any { it.length != null }
        ListSort.AVERAGE -> any { it.average != null }
    }
}

/** Dans une liste déjà rangée par note puis par titre, qui départage donc les égalités. Ce qui manque va à la fin ; `pinned` passe avant tout le reste. */
fun List<ListAnime>.sortedBy(sort: ListSort, pinned: Set<Int>, compareTitles: (String, String) -> Int): List<ListAnime> = when (sort) {
    ListSort.SCORE -> this
    ListSort.ADDED -> sortedByDescending { it.added }
    ListSort.SHORTEST -> sortedBy { it.length ?: Int.MAX_VALUE }
    ListSort.AVERAGE -> sortedByDescending { it.average ?: 0 }
    ListSort.TITLE -> sortedWith { a, b -> compareTitles(a.title, b.title) }
}.sortedBy { it.id !in pinned }

/** Genres d'une liste, et combien d'animes en ont. */
fun List<ListAnime>.genres(): Map<String, Int> = flatMap { it.genres }.groupingBy { it }.eachCount()

/**
 * Les listes à montrer : d'abord les personnalisées, vides comprises, dans l'ordre d'AniList (`names`), puis celles des statuts.
 * AniList peut couper « Terminé » en plusieurs groupes, par format. Dans une liste, les mieux notés d'abord.
 */
fun List<AnimeList>.arranged(names: List<String>, compareTitles: (String, String) -> Int): List<AnimeList> {
    val order = compareByDescending<ListAnime> { it.score }.thenComparing { a, b -> compareTitles(a.title, b.title) }
    fun gather(of: (AnimeList) -> Boolean) = filter(of).flatMap { it.animes }.distinctBy { it.id }.sortedWith(order)
    val custom = (names + mapNotNull { it.name }).distinct().map { name -> AnimeList(name = name, animes = gather { it.name == name }) }
    val statuses = STATUS_ORDER.map { status -> AnimeList(status, animes = gather { it.name == null && it.status == status }) }.filter { it.animes.isNotEmpty() }
    return custom + statuses
}

/** Listes personnalisées à enregistrer : celles de l'entrée relue (`there`), avec ce que la personne a coché ou décoché. AniList remplace toute la sélection. */
fun OwnEntry.listsFor(before: OwnEntry, there: Map<String, Boolean>): List<String> =
    there.keys.filter { name -> if ((name in lists) != (name in before.lists)) name in lists else there.getValue(name) }

/** Ce qui manque à une série terminée. */
enum class Gap { SCORE, DATE }

/** « À compléter » : les séries terminées où `gap` manque, sans celles que la personne a laissées de côté (`skipped`). */
fun List<AnimeList>.missing(gap: Gap, skipped: Set<Int>): List<ListAnime> = find { it.status == ListStatus.COMPLETED }?.animes.orEmpty().filter {
    it.id !in skipped && when (gap) {
        Gap.SCORE -> it.score <= 0
        Gap.DATE -> !it.dated
    }
}

/** Les mêmes listes, un anime changé dans chacune. */
fun List<AnimeList>.amended(id: Int, change: (ListAnime) -> ListAnime): List<AnimeList> = map { list -> list.copy(animes = list.animes.map { if (it.id == id) change(it) else it }) }

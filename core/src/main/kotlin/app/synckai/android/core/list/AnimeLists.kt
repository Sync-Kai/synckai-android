package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus

/** Dans l'ordre où une série les traverse. */
val STATUS_ORDER = listOf(ListStatus.CURRENT, ListStatus.PLANNING, ListStatus.COMPLETED, ListStatus.PAUSED, ListStatus.DROPPED, ListStatus.REPEATING)

/** Une liste de la personne sur AniList : celle d'un statut, ou une liste personnalisée (`name`). */
data class AnimeList(val status: ListStatus? = null, val name: String? = null, val animes: List<ListAnime> = emptyList()) {
    /** Reconnaît une liste d'une lecture à l'autre. */
    val key: String get() = name?.let { "custom/$it" } ?: "status/$status"
}

/** `score` : sur 10, 0 sans note. */
data class ListAnime(val id: Int, val title: String, val cover: String? = null, val progress: Int = 0, val episodes: Int? = null, val score: Double = 0.0, val english: String? = null)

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

package app.synckai.android.core.list

/** Genres d'AniList, sans celui des œuvres pour adultes. */
val GENRES = listOf("Action", "Adventure", "Comedy", "Drama", "Ecchi", "Fantasy", "Horror", "Mahou Shoujo", "Mecha", "Music", "Mystery", "Psychological", "Romance", "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller")

/** Formats d'AniList pour un anime. */
val SEARCH_FORMATS = listOf("TV", "TV_SHORT", "MOVIE", "SPECIAL", "OVA", "ONA", "MUSIC")

/** Première année d'un anime chez AniList. */
const val FIRST_YEAR = 1940

/** Ordre des résultats, au nom qu'AniList lui donne. */
enum class SearchSort(val api: String) { MATCH("SEARCH_MATCH"), POPULAR("POPULARITY_DESC"), SCORE("SCORE_DESC"), TRENDING("TRENDING_DESC"), NEWEST("START_DATE_DESC"), TITLE("TITLE_ROMAJI") }

/** Filtres de la recherche. `null` ou vide : tout. */
data class SearchFilters(
    val genres: Set<String> = emptySet(),
    val year: Int? = null,
    val season: AnimeSeason? = null,
    val format: String? = null,
    val status: AiringStatus? = null,
    val sort: SearchSort = SearchSort.MATCH,
    /** En anglais, comme AniList les écrit. */
    val tags: Set<String> = emptySet(),
) {
    /** La pertinence ne veut rien dire sans mots. */
    fun sortFor(words: String): SearchSort = if (sort == SearchSort.MATCH && words.isBlank()) SearchSort.POPULAR else sort
}

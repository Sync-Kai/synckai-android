package app.synckai.android.core.detection

import app.synckai.android.core.text.titleKey
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.text.parseEpisodeLabel
import app.synckai.android.core.text.parseListRow

private val CARD = Regex("""^Regarder (.+?)(?:, il reste .+)?$""")
private val INFO = Regex("""^Afficher les infos pour (.+)$""")

/** Premier bouton de la barre du bas, dans les langues de l'application, relevé le 2026-12-28. */
private val HOME = listOf("Accueil", "Home", "Startseite", "Inicio", "Início", "Strona główna", "ホーム").map(::titleKey).toSet()
/** shortcut: onglet connu en français et en anglais ; ailleurs, l'ouvrir fait oublier la page. À relever s'il manque des épisodes. */
private val SIMILAR = setOf("Titres similaires", "More Like This")

/** Titre nommé par une vignette : « Regarder Fool Night, il reste 23 minutes ». Une série sur l'accueil, un épisode sur la page d'une série. */
internal fun netflixCardTitle(description: String?): String? =
    description?.let { CARD.find(it) ?: INFO.find(it) }?.groupValues?.get(1)

/** Lignes d'une liste d'épisodes, titre de la série visible ou non. */
internal fun netflixRows(nodes: List<ScreenNode>): List<Episode> = nodes.mapNotNull { parseListRow(it.text) }

/**
 * Accueil ou recherche : la barre du bas et des vignettes, ni liste d'épisodes ni onglets d'une page de série.
 * Les vignettes n'ont que leur titre depuis la version 9.96. Sans la barre, c'est le lecteur : la page dont il vient reste valable au retour sur la liste.
 */
internal fun leavesNetflixPage(nodes: List<ScreenNode>): Boolean =
    netflixRows(nodes).isEmpty() && nodes.none { it.text in SIMILAR || it.description in SIMILAR } &&
        nodes.any { node -> node.text?.let(::titleKey) in HOME } && nodes.any { it.id == "BackgroundImage" || netflixCardTitle(it.description) != null }

/**
 * Page d'un film, relevée le 2026-12-28 : « Le Voyage de Chihiro », « 2001 », « 2 h 5 min ». Une série y écrit « 2 Saisons ».
 * Le genre n'y est pas : c'est AniList qui dit si le film est un anime.
 */
internal fun readNetflixFilm(nodes: List<ScreenNode>): FilmPage? {
    if (netflixRows(nodes).isNotEmpty()) return null
    val at = nodes.indices.firstOrNull { i -> nodes[i].text != null && nodes[i].text == nodes[i].description && nodes.getOrNull(i + 1)?.text?.matches(YEAR) == true } ?: return null
    val minutes = nodes.drop(at + 2).take(4).firstNotNullOfOrNull { node -> node.text?.let(::filmMinutes) } ?: return null
    return FilmPage(nodes[at].text.orEmpty(), minutes, nodes[at + 1].text?.toIntOrNull())
}

/**
 * Page d'une série. Les identifiants Netflix changent d'une version à l'autre : le titre est le texte, avec une
 * description égale, juste au-dessus de l'année. À défaut, celui que le bouton de saison répète à l'identique ;
 * plusieurs candidats : aucun n'est retenu.
 */
internal fun readNetflixPage(nodes: List<ScreenNode>): SeriesPage? {
    val episodes = nodes.mapNotNull { parseEpisodeLabel(it.text) ?: parseListRow(it.text) }
    if (episodes.isEmpty()) return null
    val aboveYear = nodes.zipWithNext().firstNotNullOfOrNull { (title, year) ->
        title.text?.takeIf { it == title.description && year.text?.matches(YEAR) == true }
    }
    if (aboveYear != null) return SeriesPage(aboveYear, episodes)
    val repeated = nodes.mapNotNull { node -> node.text?.takeIf { it == node.description && parseEpisodeLabel(it) == null } }
        .groupingBy { it }.eachCount().filterValues { it >= 2 }.keys
    return repeated.singleOrNull()?.let { SeriesPage(it, episodes) }
}

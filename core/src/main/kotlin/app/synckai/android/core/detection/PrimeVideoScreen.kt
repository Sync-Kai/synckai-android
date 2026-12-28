package app.synckai.android.core.detection

import app.synckai.android.core.text.sameText
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.text.parseEpisodeLabel
import app.synckai.android.core.text.parseListRow

private val EPISODE_COUNT = Regex("""^.*?\(?(\d+)\s+[ÉE]pisodes?\)?$""", RegexOption.IGNORE_CASE)
// Bouton d'une page : « Reprendre S. 1 Ép. 1 », « Lire S. 1 Ép. 6 », « Reprendre l'épisode 5 », « Resume Episode 2 »
// « Watch » n'a été vu que dans le menu d'une vignette (« Watch Episode 2 again ») : au pire, l'épisode reste à confirmer
private val BUTTON = Regex("""^(Reprendre|Regarder|Lire|Resume|Watch)\s+(?:(S\.?\s*\d.+)|(?:l['’]épisode|Episode) (\d+))$""")
private val XRAY = Regex("""^ Season (\d+) Episode (\d+)(?: (.+))?$""")
private val AMOUNT = Regex("""(?:(\d+) (?:heure|hour)s?)?\D*(?:(\d+) minutes?)?\D*(?:(\d+) seconde?s?)?""")
private val NEXT_CARD = Regex("""^(?:Épisode suivant|Next up)\s*:\s*(.+)$""")
private val CLOCK = Regex("""^(-?)\s*(?:(\d+):)?(\d+):(\d{2})$""")

private val ANIME_GENRE = setOf("Anime", "アニメ")
private val YEAR = Regex("""^(?:19|20)\d{2}$""")

/** Épisode affiché dans le lecteur, et secondes avant la fin si elles sont visibles. */
internal data class PrimePlayer(val series: String, val episode: Episode, val remaining: Int?)

/** Page d'une série et épisode de son bouton. `resumes` : le bouton dit « Reprendre » ou « Resume ». */
internal data class PrimePage(val series: String, val episode: Episode, val resumes: Boolean)

/** Le lecteur garde cet élément, commandes affichées ou non. */
internal fun isPrimePlayer(nodes: List<ScreenNode>): Boolean = nodes.any { it.description == "Lecteur vidéo" || it.description == "Video player" }

/** Pendant l'animation d'ouverture ou de fermeture, l'écran contient à la fois le lecteur et la page. */
internal fun isPrimeTransition(nodes: List<ScreenNode>): Boolean = isPrimePlayer(nodes) && nodes.any { it.description == "Back" }

/** Page d'une série, même quand son titre a défilé : bouton de retour, nombre d'épisodes ou lignes de la liste. */
internal fun isPrimePage(nodes: List<ScreenNode>): Boolean = nodes.any { node ->
    node.description == "Back" || node.text?.trim()?.let { EPISODE_COUNT.matches(it) || parseListRow(it) != null } == true
}

/**
 * Panneau X-Ray à la verticale : « Série Season 1 Episode 5 Titre », en anglais, sur le nom de la série.
 * Sinon, commandes affichées : « S. 1 Ép. 1 Titre » sous le nom de la série.
 */
internal fun readPrimePlayer(nodes: List<ScreenNode>): PrimePlayer? {
    val remaining = readRemaining(nodes)
    for (node in nodes) {
        val series = node.text ?: continue
        val suffix = node.description?.takeIf { it.startsWith(series) }?.removePrefix(series) ?: continue
        val (season, number, title) = XRAY.find(suffix)?.destructured ?: continue
        return PrimePlayer(series, Episode(season.toIntOrNull(), number.toIntOrNull(), title.ifEmpty { null }), remaining)
    }
    val texts = visibleTexts(nodes)
    val at = texts.indices.firstOrNull { parseEpisodeLabel(texts[it])?.title != null && !NEXT_CARD.matches(texts.getOrElse(it - 1) { "" }) } ?: return null
    if (at < 1 || texts[at - 1] == "X-Ray") return null
    // Ni lecteur ni position et temps restant : une vignette de l'accueil
    if (!isPrimePlayer(nodes) && texts.count { CLOCK.matches(it) } < 2) return null
    return parseEpisodeLabel(texts[at])?.let { PrimePlayer(texts[at - 1], it, remaining) }
}

/** Carton de fin du lecteur, pendant que l'épisode en cours est encore à l'écran : « Épisode suivant: Série » ou « Next up: Série », « S. 1 Ép. 8 Titre ». */
internal fun readPrimeNextCard(nodes: List<ScreenNode>): PrimePlayer? {
    val texts = visibleTexts(nodes)
    val at = texts.indexOfFirst { NEXT_CARD.matches(it) }
    if (at < 0) return null
    val series = NEXT_CARD.find(texts[at])?.groupValues?.get(1) ?: return null
    return parseEpisodeLabel(texts.getOrNull(at + 1))?.let { PrimePlayer(series, it, null) }
}

/**
 * Page d'une série : son titre, texte ou image, précède le logo « Prime Video », lui-même au-dessus du bouton.
 * Pendant l'ouverture, les éléments de l'accueil viennent encore avant : le premier texte ne suffit pas.
 */
internal fun readPrimePage(nodes: List<ScreenNode>): PrimePage? {
    if (nodes.none { it.description == "Back" }) return null
    val buttonAt = nodes.indexOfFirst { node -> node.text?.trim()?.matches(BUTTON) == true }
    if (buttonAt < 0) return null
    val logoAt = nodes.subList(0, buttonAt).indexOfLast { it.description == "Prime Video" }
    val title = nodes.getOrNull(logoAt - 1)?.let { it.text ?: it.description }?.trim()
    // Titre défilé hors de l'écran : le menu du bas de la page précédente peut prendre sa place
    if (title.isNullOrEmpty() || title == "Rechercher" || title == "Search") return null
    val (verb, label, number) = BUTTON.find(nodes[buttonAt].text.orEmpty().trim())?.destructured ?: return null
    val episode = if (label.isEmpty()) Episode(null, number.toIntOrNull(), null) else parseEpisodeLabel(label) ?: return null
    return PrimePage(title, episode, resumes = verb == "Reprendre" || verb == "Resume")
}

/** Page d'un film du genre « Anime », relevée le 2026-12-28 : « Lecture », puis le genre, « Sortie », « 2022 », « Durée », « 1 h 40 min ». */
internal fun readPrimeFilm(nodes: List<ScreenNode>): FilmPage? {
    val texts = visibleTexts(nodes)
    if (nodes.none { it.description == "Back" } || texts.any { it.matches(BUTTON) || it.matches(EPISODE_COUNT) || parseListRow(it) != null }) return null
    val genreAt = nodes.indexOfFirst { it.text?.trim() in ANIME_GENRE }
    if (genreAt < 0) return null
    val logoAt = nodes.subList(0, genreAt).indexOfLast { it.description == "Prime Video" }
    val title = nodes.getOrNull(logoAt - 1)?.let { it.text ?: it.description }?.trim()?.ifEmpty { null } ?: return null
    val details = visibleTexts(nodes.drop(genreAt))
    val minutes = details.firstNotNullOfOrNull(::filmMinutes) ?: return null
    return FilmPage(title, minutes, details.firstOrNull { it.matches(YEAR) }?.toInt())
}

/** Le lecteur d'un film n'a que son titre, sans « S. 1 Ép. 1 » : en haut des commandes, ou dans X-Ray à la verticale. */
internal fun readPrimeFilmPlayer(nodes: List<ScreenNode>, film: FilmPage): PrimePlayer? {
    if (!isPrimePlayer(nodes) || visibleTexts(nodes).any { parseEpisodeLabel(it) != null }) return null
    val title = nodes.find { sameText(it.text, film.title) && (it.description == null || it.description == it.text) }?.text ?: return null
    if (!film.isPlaying(title, readDuration(nodes)?.times(1000L))) return null
    return PrimePlayer(film.title, film.episode, readRemaining(nodes))
}

/**
 * Secondes avant la fin : « - 23:08 », ou « Il reste 23 minutes, 22 secondes » sur la barre, qui compte aussi les publicités.
 * shortcut: à la verticale le temps n'est pas affiché, la fin est jugée jusqu'à la durée des publicités trop tard ; à revoir si elle devient lisible
 */
internal fun readRemaining(nodes: List<ScreenNode>): Int? {
    val clock = nodes.firstNotNullOfOrNull { node -> node.text?.trim()?.let { CLOCK.find(it) }?.takeIf { it.groupValues[1] == "-" } }
    return if (clock != null) seconds(clock.groupValues.drop(2)) else readBar(nodes)?.let { (_, left) -> amount(left) }
}

/** Secondes de l'épisode entier, temps écoulé compris. */
internal fun readDuration(nodes: List<ScreenNode>): Int? {
    val left = readRemaining(nodes) ?: return null
    val (elapsed) = readBar(nodes) ?: return null
    return amount(elapsed)?.plus(left)
}

/**
 * Temps écoulé et restant de la barre : « … À 9 minutes, 54 secondes. Il reste 12 minutes, 43 secondes »,
 * « Player progress bar. At 1 minute, 6 seconds. 23 minutes, 22 seconds remaining ».
 */
private fun readBar(nodes: List<ScreenNode>): Pair<String, String>? = nodes.firstNotNullOfOrNull { node ->
    val bar = node.description ?: return@firstNotNullOfOrNull null
    val english = bar.removeSuffix(" remaining")
    when {
        "Il reste " in bar -> bar.substringBefore("Il reste ").substringAfterLast("À ", "") to bar.substringAfter("Il reste ")
        english != bar -> english.substringBeforeLast(". ").substringAfterLast("At ", "") to english.substringAfterLast(". ")
        else -> null
    }
}

private fun amount(text: String): Int? = AMOUNT.matchAt(text, 0)?.groupValues?.drop(1)?.let(::seconds)

private fun seconds(parts: List<String>): Int? =
    if (parts.all { it.isEmpty() }) null else parts.fold(0) { total, part -> total * 60 + (part.toIntOrNull() ?: 0) }

private fun visibleTexts(nodes: List<ScreenNode>): List<String> = nodes.mapNotNull { it.text?.trim()?.ifEmpty { null } }

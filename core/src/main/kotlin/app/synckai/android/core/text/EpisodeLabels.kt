package app.synckai.android.core.text

import app.synckai.android.core.model.Episode
import java.text.Normalizer

private const val TITLE = """(?:\s*[-,:]?\s+(.+))?"""

// Formes relevées le 2026-12-25, en français : « S1 : E1 - Titre », « S1:E1 Titre », « S. 1 Ép. 1 Titre »,
// « Saison 1, épisode 1, Titre », « E179 - Titre ». En anglais le 2026-12-27 : « S1 E2 Titre », « E3 - Titre »
private val SEASON_EPISODE = Regex("""^(?:S\.?|Saison|Season)\s*(\d+)\s*[:,]?\s*(?:E|É|Ép\.|Ep\.|Épisode|Episode)\s*(\d+)$TITLE$""", RegexOption.IGNORE_CASE)
private val EPISODE_ONLY = Regex("""^E\s*(\d+)$TITLE$""")
private val LIST_ROW = Regex("""^(\d+)\.\s+(.+)$""")

fun parseEpisodeLabel(raw: String?): Episode? {
    val text = raw?.trim() ?: return null
    SEASON_EPISODE.find(text)?.destructured?.let { (season, number, title) -> return Episode(season.toIntOrNull(), number.toIntOrNull(), cleanTitle(title)) }
    EPISODE_ONLY.find(text)?.destructured?.let { (number, title) -> return Episode(null, number.toIntOrNull(), cleanTitle(title)) }
    return null
}

/** Ligne d'une liste d'épisodes : « 1. Lycoris rouge ». La saison n'y figure pas. */
fun parseListRow(raw: String?): Episode? =
    LIST_ROW.find(raw?.trim().orEmpty())?.destructured?.let { (number, title) -> Episode(null, number.toIntOrNull(), cleanTitle(title)) }

private fun cleanTitle(raw: String): String? = raw.trim().trim('"', '«', '»', '“', '”', ' ', '\u00a0').ifEmpty { null }

/** En français, Android met une espace insécable entre un nombre et son unité : « 12\u00a0minutes ». */
fun String.plainSpaces(): String = replace('\u00a0', ' ').replace('\u202f', ' ')

/** Comparaison sans casse, accents ni ponctuation : « High School DXD » = « High School DxD ». */
fun sameText(a: String?, b: String?): Boolean = a != null && b != null && titleKey(a).let { it.isNotEmpty() && it == titleKey(b) }

/** Titre réduit à ses lettres et chiffres, pour comparer ou ranger. */
fun titleKey(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).lowercase().filter { it.isLetterOrDigit() }

private val NUMBER_ONLY = Regex("(episode|episodio|folge|odcinek|chapter|chapitre|capitulo|part|partie|${titleKey("エピソード")})?\\d+|第\\d+[話集]")

/** « Épisode 1 » : un titre que des centaines de séries partagent. */
fun isOnlyNumber(title: String?): Boolean = title != null && NUMBER_ONLY.matches(titleKey(title))

/** Titres égaux, et aucun numéro contradictoire. */
fun sameEpisode(a: Episode, b: Episode): Boolean =
    sameText(a.title, b.title) && compatible(a.season, b.season) && compatible(a.number, b.number)

private fun compatible(a: Int?, b: Int?): Boolean = a == null || b == null || a == b

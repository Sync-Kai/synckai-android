package app.synckai.android.core.list

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus

/** Fiche complète d'un anime. `listed` : entrée dans la liste AniList de la personne, `null` si absente ou sans compte. */
data class AnimePage(
    val id: Int,
    val title: String,
    /** Titre anglais, quand il diffère. */
    val english: String? = null,
    val cover: String? = null,
    val banner: String? = null,
    /** Couleur dominante de l'affiche (`#rrggbb`). */
    val color: String? = null,
    val format: String? = null,
    val season: AnimeSeason? = null,
    val year: Int? = null,
    val episodes: Int? = null,
    val minutes: Int? = null,
    /** Note moyenne d'AniList, sur 100. */
    val score: Int? = null,
    val studio: String? = null,
    val genres: List<String> = emptyList(),
    val synopsis: String? = null,
    val airing: AiringStatus? = null,
    val next: NextEpisode? = null,
    val links: List<PlatformLink> = emptyList(),
    val malId: Int? = null,
    val listed: ListEntry? = null,
    /** Commentaire de la personne. */
    val comment: String? = null,
    /** Note de la personne, sur 10, et ses dates. */
    val myScore: Double? = null,
    val startedOn: PartialDate? = null,
    val finishedOn: PartialDate? = null,
    val details: AnimeDetails = AnimeDetails(),
    /** `false` : on ne sait pas s'il est dans la liste, ou elle n'a pas de place pour lui. */
    val canList: Boolean = true,
    /** Listes personnalisées d'AniList, et si l'anime y est. */
    val customLists: Map<String, Boolean> = emptyMap(),
)

/** Ce qu'AniList sait de plus d'un anime. Une liste vide n'est pas affichée. */
data class AnimeDetails(
    /** Titre dans la langue d'origine. */
    val native: String? = null,
    val otherTitles: List<String> = emptyList(),
    /** Œuvre d'origine : `MANGA`, `LIGHT_NOVEL`… */
    val source: String? = null,
    val start: PartialDate? = null,
    val end: PartialDate? = null,
    /** Nombre de listes où il figure. */
    val popularity: Int? = null,
    val favourites: Int? = null,
    /** Dans les favoris de la personne ; `false` aussi sans compte. */
    val loved: Boolean = false,
    val rankings: List<Ranking> = emptyList(),
    /** Sans ceux qui révèlent l'histoire. */
    val tags: List<AnimeTag> = emptyList(),
    val characters: List<AnimeCharacter> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    /** Nombre de personnes par note, de 1 à 10. */
    val scores: Map<Int, Int> = emptyMap(),
    val trailer: String? = null,
    val related: List<RelatedAnime> = emptyList(),
    val studios: List<PersonLink> = emptyList(),
    /** Ceux qui l'ont financé ou diffusé. */
    val producers: List<PersonLink> = emptyList(),
    /** Moyenne sans la pondération d'AniList, sur 100. */
    val mean: Int? = null,
    /** Nombre de membres par statut. */
    val statuses: Map<ListStatus, Int> = emptyMap(),
    val reviews: List<MediaReview> = emptyList(),
    /** Les notes les plus basses. */
    val harsh: List<MediaReview> = emptyList(),
    val origin: Origin? = null,
)

/** Le manga ou le roman dont l'anime est tiré. `format` : comme AniList l'écrit ; `start`, `end` : années ; `listed` : où il en est dans la liste de la personne. */
data class Origin(val id: Int, val title: String, val cover: String?, val format: String?, val status: AiringStatus?, val chapters: Int?, val volumes: Int?, val start: Int?, val end: Int?, val listed: ListStatus?)

/** Critique d'un membre, en anglais le plus souvent. `score` : sur 100 ; `found` : combien l'ont trouvée utile, sur `votes`. */
data class MediaReview(val id: Int, val member: String, val summary: String, val score: Int?, val memberId: Int? = null, val found: Int = 0, val votes: Int = 0)

/** Par part de votes « utile », et non par leur nombre ; quelques votes ne suffisent pas à passer devant. */
fun List<MediaReview>.mostUseful(): List<MediaReview> = sortedByDescending { (it.found + 5.0) / (it.votes + 10) }

/** La même, en entier. `body` : comme AniList l'écrit, avec ses marques ; `at` : en millisecondes. */
data class Critique(val id: Int, val member: PersonLink, val summary: String, val body: String, val score: Int?, val found: Int, val votes: Int, val at: Long)

/** Sans les critiques des membres masqués. */
fun AnimePage.without(hidden: Set<Int>): AnimePage = if (hidden.isEmpty() || (details.reviews + details.harsh).none { it.memberId in hidden }) this
else copy(details = details.copy(reviews = details.reviews.filterNot { it.memberId in hidden }, harsh = details.harsh.filterNot { it.memberId in hidden }))

/** `month` et `day` manquent tant que la date n'est pas arrêtée. */
data class PartialDate(val year: Int, val month: Int? = null, val day: Int? = null)

/** `popular` : par popularité, sinon par note. `year` : `null` pour le classement de tous les temps. */
data class Ranking(val rank: Int, val popular: Boolean, val season: AnimeSeason? = null, val year: Int? = null)

data class AnimeTag(val name: String, val percent: Int)

/** `voice` : doublage japonais. */
data class AnimeCharacter(val name: String, val image: String?, val main: Boolean, val voice: String?, val id: Int? = null)

/** `role` : en anglais, comme AniList l'écrit. */
data class StaffMember(val name: String, val role: String, val id: Int? = null)

/** Dans l'ordre d'affichage. */
enum class Relation { PREQUEL, SEQUEL, PARENT, SIDE_STORY, SPIN_OFF, ALTERNATIVE, SUMMARY }

data class RelatedAnime(val id: Int, val title: String, val cover: String?, val relation: Relation)

private const val MAX_SYNOPSIS = 4000
private val ENTITY = Regex("&(#x[0-9a-fA-F]+|#\\d+|[a-zA-Z]+);")
private val ENTITIES = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "mdash" to "—", "ndash" to "–", "hellip" to "…",
    "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”", "eacute" to "é", "times" to "×",
)

/** Synopsis d'AniList en texte brut : balises et gras retirés, révélations (`~!…!~`) masquées. Mêmes règles que l'extension (`shared/panel-media.ts`). */
fun plainSynopsis(raw: String?): String? {
    val text = raw.orEmpty()
        .replace(Regex("\r\n?"), "\n")
        .replace(Regex("~![\\s\\S]*?!~"), "")
        // « Twitter | YouTube » : sans leurs liens, ces lignes ne disent rien
        .replace(Regex("(?m)^[ \t]*(?:\\[[^\\]\n]+]\\([^)\n]*\\)[ \t]*[|·,/-]?[ \t]*)+$"), "")
        .replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
        .replace(Regex("(?i)<br\\s*/?>"), "\n")
        .replace(Regex("(?i)</p\\s*>"), "\n\n")
        .replace(Regex("<[^>]*>"), "")
        .replace(Regex("(\\*\\*|__)(.+?)\\1"), "$2")
        .replace(Regex("(?<![\\w*_])([*_])(?=\\S)([^*_\n]+?)(?<=\\S)\\1(?![\\w*_])"), "$2")
        .replace(ENTITY) { decode(it.groupValues[1]) ?: it.value }
        .lines().joinToString("\n") { it.replace(Regex("[ \t\u00a0]+"), " ").trim() }
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
    return when {
        text.isEmpty() -> null
        text.length > MAX_SYNOPSIS -> text.take(MAX_SYNOPSIS - 1).trimEnd() + "…"
        else -> text
    }
}

private val SOURCE = Regex("^\\(Source:.*\\)$", RegexOption.IGNORE_CASE)
private val DASH = Regex("\\s*—\\s*|\\s+–\\s+")

/** Ligne du synopsis préparée pour le traducteur, `null` si elle reste telle quelle (vide, ou « (Source: …) »). Un tiret long lui fait coller deux mots. */
fun translatable(line: String): String? = line.takeUnless { it.isBlank() || SOURCE.matches(it.trim()) }?.replace(DASH, ", ")

private fun decode(entity: String): String? {
    if (!entity.startsWith("#")) return ENTITIES[entity.lowercase()]
    val code = if (entity.startsWith("#x")) entity.drop(2).toIntOrNull(16) else entity.drop(1).toIntOrNull()
    return code?.takeIf { it in 32..0x10FFFF && it !in 0xD800..0xDFFF }?.let { String(Character.toChars(it)) }.orEmpty()
}

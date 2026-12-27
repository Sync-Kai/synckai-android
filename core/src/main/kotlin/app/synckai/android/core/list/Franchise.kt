package app.synckai.android.core.list

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus

/** Ordre de visionnage d'une franchise : mêmes règles que l'extension (`shared/franchise.ts`). */

data class FranchiseEntry(
    val id: Int,
    val title: String,
    val cover: String? = null,
    val format: String? = null,
    val status: AiringStatus? = null,
    /** Durée d'un épisode, `null` si inconnue. */
    val minutes: Int? = null,
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null,
    val season: AnimeSeason? = null,
    val seasonYear: Int? = null,
    val links: List<PlatformLink> = emptyList(),
)

data class Related(val relation: String, val entry: FranchiseEntry)

/** Fiche lue avec ses relations directes (animes seulement). */
data class FranchisePage(val entry: FranchiseEntry, val related: List<Related>)

/** Fiche que `from` déclare récapitulatif. */
data class Recap(val id: Int, val from: Int)

const val MAX_MAIN = 50
const val MAX_EXTRAS = 40

/** Tours de lecture au plus : la saga Gundam en demande 9. */
const val MAX_ROUNDS = 12

/** Jusqu'à cette durée, une fiche est une bande-annonce et non une œuvre à regarder. */
private const val MAX_TRAILER_MINUTES = 5

private val CHAIN = setOf("PREQUEL", "SEQUEL")
private val EXTRA = setOf("SIDE_STORY", "SPIN_OFF", "ALTERNATIVE", "SUMMARY", "PARENT")
private val RECAP = setOf("SUMMARY", "COMPILATION")

private val FranchiseEntry.shown get() = format != "MUSIC" && (minutes == null || minutes > MAX_TRAILER_MINUTES)

/**
 * `main` : la chaîne des suites, dans l'ordre où elle est découverte ; `extras` : ce qui touche une fiche principale.
 * `read` : fiches dont les relations sont lues. `capped` : franchise trop longue, coupée.
 */
data class Franchise(
    val start: Int,
    val entries: Map<Int, FranchiseEntry> = emptyMap(),
    val main: List<Int> = listOf(start),
    val extras: List<Int> = emptyList(),
    val recaps: List<Recap> = emptyList(),
    val read: Set<Int> = emptySet(),
    val capped: Boolean = false,
) {
    /** Fiches à lire au tour suivant ; vide : la franchise est entière, ou coupée. */
    val pending get() = if (capped) emptyList() else main.filter { it !in read }

    /** Récapitulatif gardé parce qu'il est la racine : la franchise dépend alors de la fiche de départ. */
    val keepsRecapRoot get() = recaps.any { it.id == main.firstOrNull() && it.from in main }
}

/** Ajoute les fiches demandées. Une fiche demandée qu'AniList ne renvoie plus compte comme lue. */
fun Franchise.with(pages: List<FranchisePage>): Franchise {
    val entries = entries.toMutableMap()
    val main = main.toMutableList()
    val extras = extras.toMutableList()
    val recaps = recaps.toMutableList()
    val read = read.toMutableSet()
    var capped = capped

    fun addMain(entry: FranchiseEntry) {
        if (!entry.shown || entry.id in main) return
        if (main.size >= MAX_MAIN) {
            capped = true
            return
        }
        main += entry.id
        entries[entry.id] = entry
        extras -= entry.id
    }

    fun addExtra(entry: FranchiseEntry) {
        if ((!entry.shown && entry.id != start) || entry.id in main || entry.id in extras || extras.size >= MAX_EXTRAS) return
        extras += entry.id
        entries[entry.id] = entry
    }

    for ((entry, related) in pages) {
        if (!read.add(entry.id)) continue
        entries[entry.id] = entry
        // Départ sans suite, dérivé d'une autre série : la chaîne est celle de son parent
        if (entry.id == start && related.none { it.relation in CHAIN && it.entry.shown }) {
            val parent = related.find { it.relation == "PARENT" && it.entry.shown }
            if (parent != null) {
                main -= entry.id
                addMain(parent.entry)
                continue
            }
        }
        if (entry.id !in main) continue
        for ((relation, other) in related) {
            if (relation in RECAP && recaps.none { it.id == other.id }) recaps += Recap(other.id, entry.id)
            if (relation in CHAIN) addMain(other) else if (relation in EXTRA) addExtra(other)
        }
    }
    return Franchise(start, entries, main, extras, recaps, read + pending, capped)
}

/** Fin de la lecture : les films de montage quittent la chaîne, et la fiche de départ est toujours présente. */
fun Franchise.finished(): Franchise {
    val root = main.firstOrNull()
    val declared = recaps.filter { it.id != root && it.id in main && it.from in main }
    // Déclaré par une fiche elle-même déclarée récapitulatif : ne compte pas, sinon deux fiches s'élimineraient l'une l'autre
    val ids = declared.mapTo(HashSet()) { it.id }
    val demoted = declared.filter { it.from !in ids }.map { it.id }
    val rest = extras + demoted
    return copy(main = main - demoted.toSet(), extras = if (start in main || start in rest || start !in entries) rest else rest + start)
}

/** Dans l'ordre des sorties : une date incomplète après les dates complètes de son année, l'inconnue en dernier. */
fun Franchise.releaseOrder(all: Boolean = false): List<FranchiseEntry> =
    (if (all) main + extras else main).mapNotNull(entries::get).sortedBy { if (it.year == null) Int.MAX_VALUE else it.year * 10_000 + (it.month ?: 99) * 100 + (it.day ?: 99) }

val ListStatus.watched get() = this == ListStatus.COMPLETED || this == ListStatus.REPEATING

/** « 3 / 5 vus » et « Ensuite ». `next` : tout vu, la suite annoncée. */
data class FranchiseProgress(val watched: Int, val total: Int, val next: FranchiseEntry?) {
    val allWatched get() = total > 0 && watched == total
}

/** `this` : la chaîne principale dans l'ordre des sorties ; `list` : les entrées de la personne. */
fun List<FranchiseEntry>.progress(list: Map<Int, ListEntry>): FranchiseProgress {
    val released = filter { it.status != AiringStatus.NOT_YET_RELEASED && it.status != AiringStatus.CANCELLED }
    val watched = released.count { list[it.id]?.status?.watched == true }
    // Un trou derrière la fiche la plus avancée n'est jamais « Ensuite »
    val furthest = released.indexOfLast { entry -> list[entry.id]?.status.let { it != null && (it.watched || it == ListStatus.CURRENT) } }
    val done = released.isNotEmpty() && watched == released.size
    return FranchiseProgress(watched, released.size, if (done) find { it.status == AiringStatus.NOT_YET_RELEASED } else released.getOrNull(furthest + 1))
}

/** Au moins autant de fiches vues d'affilée se replient en une ligne. */
private const val MIN_RUN = 3

/** Un groupe par ligne ; plusieurs fiches dans un groupe : vues d'affilée, à replier. `current` reste toujours visible. */
fun List<FranchiseEntry>.foldWatched(list: Map<Int, ListEntry>, current: Int): List<List<FranchiseEntry>> {
    val groups = mutableListOf<MutableList<FranchiseEntry>>()
    var open = false
    for (entry in this) {
        val folds = entry.id != current && list[entry.id]?.status?.watched == true
        if (folds && open) groups.last() += entry else groups += mutableListOf(entry)
        open = folds
    }
    return groups.flatMap { group -> if (group.size >= MIN_RUN) listOf(group) else group.map(::listOf) }
}

private val STARTS_IN_WORD = Regex("^[\\p{L}\\p{N}]")
private val SEPARATORS = Regex("^[\\s:：\\-–—·]+")
private val STARTS_WITH_LETTER = Regex("^\\p{L}")
private val WORD_END = Regex("[\\s:：]")
private val NUMERAL = Regex("[IVX]+|\\p{L}")

/** « The Final Season » pour « Shingeki no Kyojin: The Final Season » ; entier quand le reste n'est qu'un numéro. */
fun shortTitle(root: String, title: String): String {
    val prefix = root.trim()
    if (prefix.isEmpty() || !title.startsWith(prefix, ignoreCase = true)) return title
    val rest = title.drop(prefix.length)
    if (STARTS_IN_WORD.containsMatchIn(rest)) return title
    val short = rest.replace(SEPARATORS, "").trim()
    return if (STARTS_WITH_LETTER.containsMatchIn(short) && !NUMERAL.matches(short.split(WORD_END).first())) short else title
}

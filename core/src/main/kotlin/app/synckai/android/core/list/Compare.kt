package app.synckai.android.core.list

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListUpdate

/** Série d'une des deux listes complètes. La note de `entry` est celle du service : format du profil AniList, ou entier de MyAnimeList. */
data class Listed(val malId: Int?, val title: String, val cover: String?, val entry: ListEntry)

enum class Difference { ONLY_ANILIST, ONLY_MAL, PROGRESS, STATUS, SCORE }

/** Série différente sur les deux services ; `null` : absente. Notes sur 10, 0 sans note. */
data class ListDiff(val malId: Int, val title: String, val cover: String?, val aniList: ListEntry?, val mal: ListEntry?, val differences: Set<Difference>)

/** `compared` : séries examinées ; `skipped` : fiches AniList sans numéro MyAnimeList, ou deux fiches pour le même. */
data class Comparison(val items: List<ListDiff>, val compared: Int, val skipped: Int)

/** Ce qui serait écrit sur MyAnimeList. `score` : sur 10. */
data class ListCopy(val update: ListUpdate.Write?, val score: Double?)

/**
 * Compare les deux listes complètes, appariées par le numéro MyAnimeList, avec les règles de l'extension (`shared/compare.ts`).
 * Une série rangée dans plusieurs listes personnalisées n'est comptée qu'une fois : `aniList` est déjà sans doublon de fiche.
 */
fun compareLists(aniList: List<Listed>, mal: List<Listed>, format: ScoreFormat): Comparison {
    val onAniList = aniList.filter { it.malId != null }.distinctBy { it.malId }.associateBy { it.malId!! }
    val onMal = mal.filter { it.malId != null }.associateBy { it.malId!! }
    val items = (onAniList.keys + onMal.keys).mapNotNull { id ->
        val left = onAniList[id]
        val right = onMal[id]
        val differences = when {
            right == null -> setOf(Difference.ONLY_ANILIST)
            left == null -> setOf(Difference.ONLY_MAL)
            else -> buildSet {
                if (left.entry.progress != right.entry.progress) add(Difference.PROGRESS)
                if (left.entry.status != right.entry.status) add(Difference.STATUS)
                if (!format.sameScore(left.entry.score, right.entry.score)) add(Difference.SCORE)
            }
        }
        if (differences.isEmpty()) return@mapNotNull null
        val shown = left ?: right!!
        ListDiff(id, shown.title, shown.cover ?: right?.cover, left?.entry?.let { it.copy(score = format.on10(it.score)) }, right?.entry, differences)
    }
    return Comparison(items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, ListDiff::title)), onAniList.size + (onMal.keys - onAniList.keys).size, aniList.size - onAniList.size)
}

/**
 * MyAnimeList n'a que des notes entières, arrondies en dessous : 8,5 et 8 ne sont pas un écart. Les formats grossiers
 * d'AniList sont aussi comparés dans leur propre format (7 sur 10 vaut 2 smileys).
 */
private fun ScoreFormat.sameScore(raw: Double, mal: Double): Boolean =
    if (raw == 0.0 || mal == 0.0) raw == mal else on10(raw).toInt().coerceIn(1, 10) == mal.toInt() || encode(mal) == raw

/**
 * Pour que MyAnimeList soit comme AniList ; `null` : rien à écrire. Jamais l'inverse, jamais de retrait, et une série sans
 * note sur AniList garde celle de MyAnimeList.
 */
fun ListDiff.toCopy(): ListCopy? {
    val from = aniList ?: return null
    val score = from.score.takeIf { it > 0 && (mal == null || Difference.SCORE in differences) }
    val moved = mal == null || Difference.PROGRESS in differences || Difference.STATUS in differences
    if (!moved && score == null) return null
    return ListCopy(if (moved) ListUpdate.Write(from.progress, from.status, from.repeat.takeIf { it != (mal?.repeat ?: 0) }) else null, score)
}

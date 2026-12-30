package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus

/** Un membre suivi qui a cet anime dans sa liste. `score` : sur 10, `null` sans note. */
data class Friend(val member: PersonLink, val status: ListStatus, val progress: Int = 0, val score: Double? = null) {
    /** Plus loin que la personne : ni son épisode ni sa note ne lui sont montrés. `seen` : `null` si l'anime n'est pas dans sa liste. */
    fun ahead(seen: Int?): Boolean = seen != null && progress > seen && (status == ListStatus.CURRENT || status == ListStatus.PAUSED || status == ListStatus.DROPPED)
}

private val ORDER = listOf(ListStatus.COMPLETED, ListStatus.REPEATING, ListStatus.CURRENT, ListStatus.PAUSED, ListStatus.DROPPED, ListStatus.PLANNING)

/** Ceux qui l'ont fini d'abord, puis ceux qui sont le plus loin. */
fun List<Friend>.inOrder(): List<Friend> = sortedWith(compareBy<Friend> { ORDER.indexOf(it.status) }.thenByDescending { if (it.status == ListStatus.COMPLETED) 0 else it.progress }.thenByDescending { it.score ?: 0.0 })

/** Épisodes déjà vus, d'après l'entrée de la personne ; `null` si l'anime n'est pas dans sa liste. Fini ou en train d'être revu, plus rien ne peut être gâché. */
fun seenOf(status: ListStatus?, progress: Int, episodes: Int?): Int? = when (status) {
    null -> null
    ListStatus.COMPLETED, ListStatus.REPEATING -> maxOf(progress, episodes ?: Int.MAX_VALUE)
    else -> progress
}

/** Un sujet du forum sur un anime. `repliedAt` : en millisecondes, 0 sans réponse. */
data class Topic(val id: Int, val title: String, val replies: Int = 0, val repliedAt: Long = 0) {
    /** Les épisodes dont il parle, `null` pour un autre sujet. */
    val episodes: IntRange? = if (!title.contains("discussion", ignoreCase = true)) null else EPISODES.find(title)?.let { found ->
        val first = found.groupValues[1].toIntOrNull() ?: return@let null
        first..(found.groupValues[2].toIntOrNull()?.takeIf { it > first } ?: first)
    }

    fun ahead(seen: Int?): Boolean = episodes?.let { it.last > (seen ?: 0) } == true
}

/** « Episode 5 », « Episodes 1-4 ». Un épisode 12.5 n'est pas le 12. */
private val EPISODES = Regex("\\bepisodes?\\s*(\\d+)(?![\\d.]*\\.\\d)(?:\\s*(?:-|–|—|~|&|and|to)\\s*(\\d+))?", RegexOption.IGNORE_CASE)

/** `episodes` : une discussion par épisode, la dernière d'abord ; `others` : le reste, le plus récent d'abord. */
data class Talks(val episodes: List<Topic>, val others: List<Topic>) {
    /** La discussion du dernier épisode vu, sinon la plus proche avant lui. */
    fun last(seen: Int?): Topic? = episodes.firstOrNull { !it.ahead(seen) }
}

/** `total` : nombre d'épisodes de l'anime ; un numéro plus grand vient d'une autre saison. */
fun List<Topic>.talks(total: Int?): Talks {
    val (numbered, others) = partition { topic -> topic.episodes?.let { it.first > 0 && it.last <= (total ?: Int.MAX_VALUE) } == true }
    // Deux sujets pour le même épisode : celui où l'on parle
    val best = numbered.groupBy { it.episodes }.values.map { same -> same.maxBy { it.replies } }
    return Talks(best.sortedByDescending { it.episodes?.last }, (others + (numbered - best.toSet())).sortedByDescending { it.repliedAt })
}

/** Une note qui vaut une recommandation, sur 10. */
private const val LOVED = 8.0

/** Notes d'animes par des membres suivis, les plus hautes d'abord : ceux qui ont aimé, par anime. */
fun List<Pair<Int, Friend>>.loved(hidden: Set<Int>): Map<Int, List<Friend>> =
    filter { (_, friend) -> (friend.score ?: 0.0) >= LOVED && friend.member.id !in hidden }.groupBy({ it.first }, { it.second })

/** La page suivante n'aurait que des notes plus basses. */
fun List<Pair<Int, Friend>>.reachesLower(): Boolean = any { (_, friend) -> (friend.score ?: 0.0) < LOVED }

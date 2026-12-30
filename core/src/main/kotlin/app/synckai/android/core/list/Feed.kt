package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus

/** Ce qu'un membre a fait d'un anime de sa liste, ou d'un manga (`READ`, `TO_READ`). `STATUS` : un texte libre, un message ou un sujet du forum, sans anime. */
enum class FeedAction { STATUS, READ, TO_READ, WATCHED, COMPLETED, PLANNED, DROPPED, PAUSED, REWATCHED_EPISODE, REWATCHED }

/** Une ligne du fil. `at` : en millisecondes ; `member` : `null` dans le fil de MyAnimeList, qui n'a que la personne, sans « J'aime » ni commentaires ; `episodes` : « 5 », ou « 5 - 7 » ; `mine` : la personne elle-même ; `locked` : commentaires fermés ; `ahead` : la personne n'en est pas encore là ; `text` : ce qui est écrit, pour un statut ; `private` : message que la personne est seule à voir ; `forum` : sujet du forum, et `comment` celui de ses commentaires à montrer ; `total` : épisodes de l'anime ; `seen` : où en est la personne, `null` s'il n'est pas dans sa liste. `at` à zéro : seul le numéro est connu, le reste est à lire. */
data class FeedItem(val id: Int, val at: Long, val member: PersonLink?, val action: FeedAction, val episodes: String?, val anime: Int, val title: String, val cover: String?, val mine: Boolean = false, val like: Like = Like(), val replies: Int = 0, val locked: Boolean = false, val ahead: Boolean = false, val text: String? = null, val private: Boolean = false, val forum: Boolean = false, val comment: Int? = null, val total: Int? = null, val seen: Int? = null, val followed: Boolean? = null) {
    val known get() = at > 0
}

/** Ce qui peut être aimé ; les noms d'AniList. */
enum class Likeable { ACTIVITY, ACTIVITY_REPLY, THREAD, THREAD_COMMENT }

private val LAST_EPISODE = Regex("\\d+(?=\\D*$)")
private fun lastEpisode(episodes: String?) = episodes?.let(LAST_EPISODE::find)?.value?.toIntOrNull()

/** L'activité parle-t-elle d'un épisode que la personne n'a pas vu ? Seulement pour un anime qu'elle suit ou compte regarder. `status` et `progress` : son entrée. */
fun isAhead(action: FeedAction, episodes: String?, status: ListStatus?, progress: Int): Boolean = when {
    status != ListStatus.CURRENT && status != ListStatus.PLANNING && status != ListStatus.PAUSED -> false
    action == FeedAction.WATCHED || action == FeedAction.REWATCHED_EPISODE -> (lastEpisode(episodes) ?: Int.MAX_VALUE) > progress
    else -> action == FeedAction.COMPLETED || action == FeedAction.REWATCHED || action == FeedAction.DROPPED
}

/** Réponse d'une requête. `oldest` : sa plus ancienne activité, même non montrée ; `full` : il y en a d'autres. */
data class FeedPart(val items: List<FeedItem>, val oldest: Long?, val full: Boolean)

/** `before` : demander la suite à partir de cette date, `null` à la fin du fil. */
data class FeedPage(val items: List<FeedItem>, val before: Long?)

/**
 * Réunit plusieurs fils en un seul, du plus récent au plus ancien. Une partie incomplète s'arrête à sa plus ancienne
 * activité : au-delà, des lignes manqueraient, elles viendront avec la page suivante.
 */
fun List<FeedPart>.merged(): FeedPage {
    val limit = filter { it.full }.mapNotNull { it.oldest }.maxOrNull()
    return FeedPage(flatMap { it.items }.filter { limit == null || it.at >= limit }.distinctBy { it.id }.sortedByDescending { it.at }, limit)
}

/** Où en est un membre d'un anime : sa dernière activité, le dernier épisode qu'il a vu, `null` si rien ne le dit, et ses activités d'avant. */
data class FeedStep(val item: FeedItem, val episode: Int?, val older: List<FeedItem> = emptyList())

/** Un anime du fil et ceux qui en parlent, le plus récent d'abord. */
data class FeedGroup(val steps: List<FeedStep>) {
    /** Sa dernière activité. */
    val last = steps.first().item
    val total = steps.firstNotNullOfOrNull { it.item.total }

    /** Sa liste, ou sa propre activité, quand l'une est en retard sur l'autre. */
    val seen = steps.mapNotNull { if (it.item.mine) maxOf(it.episode ?: 0, it.item.seen ?: 0) else it.item.seen }.maxOrNull()
    val others = steps.filterNot { it.item.mine }
    val ahead = others.filter { it.episode != null && it.episode > (seen ?: Int.MAX_VALUE) }
    val level = others.filter { it.episode != null && it.episode == seen }
}

/** Le fil rangé par anime. Une ligne sans anime (texte libre) ou sans membre n'y a pas sa place. */
fun List<FeedItem>.byAnime(): List<FeedGroup> = filter { it.anime != 0 && it.member != null }.groupBy { it.anime }.values.map { items ->
    FeedGroup(items.groupBy { it.member?.id }.values.map { own -> FeedStep(own.first(), own.firstNotNullOfOrNull(FeedItem::reached), own.drop(1)) })
}

private fun FeedItem.reached(): Int? = when (action) {
    FeedAction.WATCHED, FeedAction.REWATCHED_EPISODE -> lastEpisode(episodes)
    FeedAction.COMPLETED, FeedAction.REWATCHED -> total
    else -> null
}

/** Écarte des places croissantes, de 0 à `max`, pour qu'elles se distinguent ; trop nombreuses, elles se serrent. */
fun List<Float>.spread(gap: Float, max: Float): List<Float> {
    if (isEmpty()) return this
    val step = if (size > 1) minOf(gap, max / (size - 1)) else 0f
    val right = runningFold(-step) { last, place -> maxOf(place, last + step) }.drop(1)
    return right.mapIndexed { i, place -> minOf(place, max - step * (size - 1 - i)) }
}

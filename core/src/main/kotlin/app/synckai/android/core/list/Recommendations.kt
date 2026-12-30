package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable

/** « Pour toi » : mêmes règles que l'extension (`shared/recommendations.ts`). */

/** `score` : moyenne d'AniList sur 100. `color` : couleur dominante, « #rrggbb ». */
@Serializable
data class RecoCard(
    val id: Int,
    val title: String,
    val format: String? = null,
    val year: Int? = null,
    val episodes: Int? = null,
    val score: Int? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val cover: String? = null,
    val banner: String? = null,
    val color: String? = null,
    val links: List<PlatformLink> = emptyList(),
)

/** Série aimée d'où vient la suggestion. `score` : note de la personne sur 10, `null` si elle ne l'a pas notée. `matched` : genres puis étiquettes en commun. */
@Serializable
data class RecoReason(val title: String, val score: Double?, val matched: List<String>)

/** `since` : ajout à la liste de la personne, en ms, pour un tirage de « Ma liste ». */
@Serializable
data class RecoItem(val card: RecoCard, val score: Double, val reason: RecoReason? = null, val since: Long? = null)

/** Entrée de la liste. `score` : sur 10, `null` si non notée. */
data class RatedEntry(val id: Int, val status: ListStatus, val score: Double?)

/** Série aimée, avec le poids de ses recommandations. */
data class Liked(val id: Int, val weight: Double, val rated: Boolean)

/** `liked` relue sur AniList. */
data class Seed(val liked: Liked, val title: String, val genres: List<String>, val tags: List<String>)

/** `votes` : personnes qui recommandent la fiche. `prequels` : ce qu'il faut avoir vu avant. `parents` : œuvres dont elle dépend, un remontage comme une histoire parallèle. */
data class Candidate(val card: RecoCard, val votes: Int = 0, val adult: Boolean = false, val prequels: List<Int> = emptyList(), val parents: List<Int> = emptyList())

const val MAX_SEEDS = 50
const val BATCH_SIZE = 60

/** Suggestions gardées quand elles viennent de la saison, faute de séries notées. */
const val SEASON_SIZE = 10
private const val MIN_SEED_SCORE = 7
private const val MIN_SEEDS = 3
private const val UNRATED_WEIGHT = 6.0
private const val MAX_MATCHED = 4
private const val MIN_TAG_RANK = 60
private const val TAG_WEIGHT = 0.5

/** Une étiquette n'est gardée que si elle décrit bien la série, sans rien en dévoiler. */
fun isRelevantTag(rank: Int?, spoiler: Boolean): Boolean = (rank ?: 0) >= MIN_TAG_RANK && !spoiler

/** Séries terminées notées 7 ou plus, les meilleures d'abord, complétées par des terminées non notées. Vide : trop peu pour connaître les goûts. */
fun List<RatedEntry>.liked(): List<Liked> {
    val done = filter { it.status.watched }.distinctBy { it.id }
    if (done.size < MIN_SEEDS) return emptyList()
    val rated = done.filter { it.score != null && it.score >= MIN_SEED_SCORE }.sortedByDescending { it.score }.take(MAX_SEEDS).map { Liked(it.id, it.score ?: 0.0, rated = true) }
    return rated + done.filter { it.score == null }.take((MIN_SEEDS - rated.size).coerceAtLeast(0)).map { Liked(it.id, UNRATED_WEIGHT, rated = false) }
}

/** Ni adulte, ni dans la liste, ni écartée, ni suite d'une série pas encore vue. */
private fun Candidate.fits(list: List<RatedEntry>, dismissed: Set<Int>): Boolean {
    val started = list.filter { it.status.watched || it.status == ListStatus.CURRENT }.mapTo(HashSet()) { it.id }
    return !adult && card.id !in dismissed && list.none { it.id == card.id } && prequels.all { it in started }
}

private fun List<RecoItem>.best(size: Int) = sortedWith(compareByDescending(RecoItem::score).thenBy { it.card.id }).take(size)

/** `found` : fiches recommandées par chaque série aimée. */
fun recommend(seeds: List<Seed>, found: Map<Int, List<Candidate>>, list: List<RatedEntry>, dismissed: Set<Int>): List<RecoItem> {
    val total = seeds.sumOf { it.liked.weight }.coerceAtLeast(1.0)
    // Part des goûts qui porte chaque genre ou étiquette
    fun share(labels: (Seed) -> List<String>) = seeds.flatMap { seed -> labels(seed).distinct().map { it to seed.liked.weight / total } }.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
    val genres = share(Seed::genres)
    val tags = share(Seed::tags)
    val votes = seeds.flatMap { seed -> found[seed.liked.id].orEmpty().map { Triple(it, seed, seed.liked.weight * it.votes.coerceAtLeast(1)) } }
    return votes.groupBy { it.first.card.id }.values.filter { it.first().first.fits(list, dismissed) }.map { given ->
        val card = given.first().first.card
        val seed = given.maxBy { it.third }.second
        val weights = card.genres.size + TAG_WEIGHT * card.tags.size
        val affinity = if (weights == 0.0) 0.0 else (card.genres.sumOf { genres[it] ?: 0.0 } + TAG_WEIGHT * card.tags.sumOf { tags[it] ?: 0.0 }) / weights
        val matched = (card.genres.filter { it in seed.genres } + card.tags.filter { it in seed.tags }).take(MAX_MATCHED)
        RecoItem(card, given.sumOf { it.third } * (1 + affinity), RecoReason(seed.title, seed.liked.weight.takeIf { seed.liked.rated }, matched))
    }.best(BATCH_SIZE)
}

/** Sans série aimée : les mieux notées de la saison. */
fun List<Candidate>.bestOfSeason(list: List<RatedEntry>, dismissed: Set<Int>): List<RecoItem> =
    filter { it.fits(list, dismissed) }.map { RecoItem(it.card, (it.card.score ?: 0).toDouble()) }.best(SEASON_SIZE)

private const val MAX_SIMILAR = 5

/** « Dans le même esprit » : recommandations d'une fiche, les plus votées d'abord, avec les mêmes exclusions. */
fun List<Candidate>.similar(list: List<RatedEntry>, dismissed: Set<Int>): List<RecoCard> = filter { it.fits(list, dismissed) }.take(MAX_SIMILAR).map { it.card }

enum class RecoFormat { ALL, SERIES, MOVIES }

/** `genre` : `null` pour tous. */
data class RecoFilter(val genre: String? = null, val format: RecoFormat = RecoFormat.ALL) {
    fun accepts(card: RecoCard) = (genre == null || genre in card.genres) && when (format) {
        RecoFormat.ALL -> true
        RecoFormat.SERIES -> card.format in SERIES_FORMATS
        RecoFormat.MOVIES -> card.format == "MOVIE"
    }
}

private val SERIES_FORMATS = setOf("TV", "TV_SHORT", "ONA", "OVA", "SPECIAL")

/** Genres proposés au filtre, du plus fréquent au moins fréquent. */
fun List<RecoItem>.genres(): List<String> = flatMap { it.card.genres.distinct() }.groupingBy { it }.eachCount().toList().sortedWith(compareBy({ -it.second }, { it.first })).map { it.first }

/** Tirage : une fiche mieux notée sort plus souvent. `random` : de 0 à 1 exclu. */
fun List<RecoItem>.draw(random: Double): RecoItem? {
    var target = random * sumOf { it.score }
    return firstOrNull { item ->
        target -= item.score
        target < 0
    } ?: lastOrNull()
}

package app.synckai.android.core.profile

import app.synckai.android.core.kai.Costume
import app.synckai.android.core.kai.costumesOf
import app.synckai.android.core.list.watched

/** Handicap, violences, identité… : un sujet grave habille Kai sur la fiche d'une série, il n'est pas un trophée. */
private val GRAVE = setOf(
    Costume.DRUGS, Costume.AGENDER, Costume.AROMANTIC, Costume.ASEXUAL, Costume.BISEXUAL, Costume.BODYHORROR, Costume.CANNIBALISM, Costume.BLACKMAIL, Costume.AGEGAP,
    Costume.EROGURO, Costume.SLAVERY, Costume.EXILED, Costume.HUMANEXPERIMENT, Costume.ESTRANGEDFAMILY, Costume.INSEKI, Costume.GENDERBENDING, Costume.GORE,
    Costume.DISABILITY, Costume.BULLYING, Costume.HETEROSEXUAL, Costume.SUICIDE, Costume.DISSOCIATIVE, Costume.BODYIMAGE, Costume.CHEATING, Costume.BRAINWASHING,
    Costume.INCEST, Costume.NUDITY, Costume.ORPHAN, Costume.HOMELESS, Costume.PSYCHOSEXUAL, Costume.RECOVERY, Costume.AGEREGRESSION, Costume.TEENSLOVE,
    Costume.TERRORISM, Costume.TORTURE, Costume.TRANSGENDER, Costume.CROSSDRESSING,
)

/** Les costumes à gagner. */
val COLLECTION: List<Costume> = Costume.entries - GRAVE

private val YearEntry.day get() = finished?.let { it.year * 10_000 + (it.month ?: 0) * 100 + (it.day ?: 0) }

/** Costumes gagnés, les plus récents d'abord, chacun avec la première série terminée qui le donne. Une série sans date passe après les autres. */
fun List<YearEntry>.wardrobe(): Map<Costume, YearEntry> {
    val won = HashMap<Costume, YearEntry>()
    filter { it.status.watched }.sortedBy { it.day ?: Int.MAX_VALUE }.forEach { entry -> costumesOf(entry.genres, entry.tags).forEach { won.putIfAbsent(it, entry) } }
    return COLLECTION.filter { it in won }.sortedByDescending { won.getValue(it).day ?: 0 }.associateWith { won.getValue(it) }
}

/** Succès : `goal` à atteindre, compté sur les séries terminées. */
enum class Achievement(val goal: Int, private val count: (List<YearEntry>) -> Int) {
    SERIES_1(1, { it.size }), SERIES_10(10, { it.size }), SERIES_50(50, { it.size }), SERIES_200(200, { it.size }),
    EPISODES_100(100, ::episodes), EPISODES_1000(1000, ::episodes), EPISODES_5000(5000, ::episodes),
    LONG(1, { all -> all.count { it.episodes >= LONG_SERIES } }),
    HORROR_5(5, { all -> all.count { "Horror" in it.genres } }),
    COMEDY_20(20, { all -> all.count { "Comedy" in it.genres } }),
    RATED(50, { all -> all.count { it.score > 0 } }),
    HARSH(1, { all -> all.count { it.score > 0 && it.score <= HARSH_SCORE } });

    /** Où en est la personne, sans dépasser `goal`. */
    fun progress(list: List<YearEntry>): Int = count(list.filter { it.status.watched }).coerceAtMost(goal)
}

private const val LONG_SERIES = 100
private const val HARSH_SCORE = 3.0

private fun episodes(all: List<YearEntry>) = all.sumOf { it.episodes }

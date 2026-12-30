package app.synckai.android.core.list

/** Épisodes d'une même série, de `first` à `last`. `minutes` : durée du tout. */
data class EveningPart(val series: Series, val first: Int, val last: Int) {
    val minutes get() = (last - first + 1) * (series.minutes ?: 0)
}

/** « J'ai du temps » : des programmes qui tiennent dans `budget` minutes, le premier avec la dernière série regardée. Seuls comptent les épisodes déjà sortis. */
fun List<Series>.evenings(budget: Int, now: Long): List<List<EveningPart>> {
    val ready = filter { (it.minutes ?: 0) > 0 && (it.toCatchUp(now) ?: 0) > 0 }.sortedByDescending { it.updatedAt }
    return ready.map { start ->
        var left = budget
        // Le temps qui reste après la première série va aux autres
        (listOf(start) + (ready - start)).mapNotNull { series ->
            val count = minOf(series.toCatchUp(now) ?: 0, left / (series.minutes ?: 1))
            EveningPart(series, series.progress + 1, series.progress + count).takeIf { count > 0 }?.also { left -= it.minutes }
        }
    }.filter { it.isNotEmpty() }.distinctBy { it.toSet() }
}

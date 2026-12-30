package app.synckai.android.core.list

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** Format de note du profil AniList. SyncKai note toujours sur 10, par demi-points, et convertit (extension : `shared/score.ts`). */
@Serializable
enum class ScoreFormat { POINT_100, POINT_10_DECIMAL, POINT_10, POINT_5, POINT_3 }

/** Note sur 10 vers la valeur à écrire. Formats entiers : arrondi à l'inférieur, une note n'est jamais gonflée. */
fun ScoreFormat.encode(score: Double): Double {
    val whole = score.toInt().coerceIn(1, 10)
    return when (this) {
        ScoreFormat.POINT_100 -> (score * 10).roundToInt().toDouble()
        ScoreFormat.POINT_10_DECIMAL -> score
        ScoreFormat.POINT_10 -> whole.toDouble()
        ScoreFormat.POINT_5 -> (whole / 2.0).roundToInt().coerceAtLeast(1).toDouble()
        ScoreFormat.POINT_3 -> if (whole <= 4) 1.0 else if (whole <= 7) 2.0 else 3.0
    }
}

/** Valeur lue vers la note sur 10, sans arrondi. */
fun ScoreFormat.on10(raw: Double): Double = when (this) {
    ScoreFormat.POINT_100 -> raw / 10
    ScoreFormat.POINT_10_DECIMAL, ScoreFormat.POINT_10 -> raw
    ScoreFormat.POINT_5 -> raw * 2
    ScoreFormat.POINT_3 -> raw / 3 * 10
}

/** Valeur lue vers la note sur 10, au demi-point le plus proche. */
fun ScoreFormat.decode(raw: Double): Double = ((on10(raw) * 2).roundToInt() / 2.0).coerceIn(0.5, 10.0)

/** Notes sur 10 que ce format sait garder, de la plus basse à 10. Seules celles-là se proposent : une autre changerait en s'enregistrant. */
val ScoreFormat.choices: List<Double> get() = (1..20).map { decode(encode(it / 2.0)) }.distinct()

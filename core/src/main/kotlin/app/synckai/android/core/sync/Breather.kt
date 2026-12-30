package app.synckai.android.core.sync

private const val DEFAULT_WAIT_S = 60L
private const val MAX_WAIT_S = 120L

/** Attente demandée par `Retry-After`, en secondes. */
fun waitSeconds(retryAfter: String?): Long = (retryAfter?.trim()?.toLongOrNull() ?: DEFAULT_WAIT_S).coerceIn(1, MAX_WAIT_S)

/** Secondes avant la fin de la pause, 0 quand elle est passée. */
fun secondsLeft(until: Long, now: Long): Int {
    val left = until - now
    // Plus que le maximum : l'heure du téléphone a reculé entre-temps
    return if (left in 1..MAX_WAIT_S * 1000) ((left + 999) / 1000).toInt() else 0
}

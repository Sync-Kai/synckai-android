package app.synckai.android.core.backup

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val WEEK_MS = 7 * 86_400_000L
private const val KEPT = 4

private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT)

/** Pas `\d` : sur Android, il accepte les chiffres de toutes les écritures. */
private val NAME = Regex("synckai-auto-[0-9]{4}-[0-9]{2}-[0-9]{2}-[0-9]{6}\\.json")

/** À la seconde : Android ajouterait « (1) » à un nom déjà pris. Le même dans toutes les langues, pour être reconnu. */
fun copyName(now: Long, zone: ZoneId): String = "synckai-auto-${STAMP.format(Instant.ofEpochMilli(now).atZone(zone))}.json"

/** `last` : date de la dernière copie, 0 si aucune. Une date à venir vient d'une horloge qui a reculé. */
fun copyDue(last: Long, now: Long): Boolean = now - last !in 0 until WEEK_MS

/**
 * Copies à effacer pour garder les quatre dernières. `written` : celles que ce téléphone a écrites, la plus ancienne d'abord ;
 * `folder` : nom de chaque fichier du dossier. Un fichier absent de l'une, ou qui a changé de nom, n'est jamais effacé.
 */
fun copiesToDelete(written: List<String>, folder: Map<String, String>): List<String> =
    written.filter { id -> folder[id]?.let(NAME::matches) == true }.dropLast(KEPT)

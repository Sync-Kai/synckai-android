package app.synckai.android.data

import app.synckai.android.core.list.DELAYS
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.chosen
import app.synckai.android.core.matching.with
import app.synckai.android.core.tracking.Watched
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Différent de celui de l'extension, dont les correspondances ne sont pas rangées de la même façon. */
private const val FORMAT = "synckai-android-backup"
private const val VERSION = 1
const val BACKUP_TYPE = "application/json"
const val BACKUP_MAX_BYTES = 5 * 1024 * 1024
private const val MAX_HISTORY = 200

/** Ce que la personne a réglé et choisi. Jamais les connexions, les caches ni le journal. */
@Serializable
data class Backup(
    val format: String,
    val version: Int,
    val exportedAt: Long,
    @SerialName("appVersion") val app: String,
    val settings: Settings,
    val animes: AnimeAnswers,
    val entries: EntryAnswers,
    val history: List<Watched>,
)

enum class BackupError { TOO_LARGE, INVALID, OTHER_FILE, VERSION, CORRUPTED }

sealed interface BackupReading {
    data class Found(val backup: Backup) : BackupReading
    data class Failed(val error: BackupError) : BackupReading
}

fun backupOf(settings: Settings, animes: AnimeAnswers, entries: EntryAnswers, history: List<Watched>, app: String, now: Long): String = apiJson.encodeToString(
    Backup(FORMAT, VERSION, now, app, settings, animes.filterValues { it.byUser }, entries.filterValues { it.byUser && it.entry != null }, history),
)

/** Le contenu du fichier n'est pas sûr : tout ce qui n'a pas la forme attendue est refusé. */
fun readBackup(text: String): BackupReading {
    if (text.encodeToByteArray().size > BACKUP_MAX_BYTES) return BackupReading.Failed(BackupError.TOO_LARGE)
    val json = try {
        apiJson.parseToJsonElement(text)
    } catch (_: IllegalArgumentException) {
        return BackupReading.Failed(BackupError.INVALID)
    }
    if ((json as? JsonObject)?.get("format") != JsonPrimitive(FORMAT)) return BackupReading.Failed(BackupError.OTHER_FILE)
    if ((json["version"] as? JsonPrimitive)?.intOrNull != VERSION) return BackupReading.Failed(BackupError.VERSION)
    return try {
        BackupReading.Found(apiJson.decodeFromJsonElement<Backup>(json))
    } catch (_: IllegalArgumentException) {
        BackupReading.Failed(BackupError.CORRUPTED)
    }
}

/** Réglages du fichier. Séries exclues et heures ajustées s'ajoutent à celles d'ici, et une synchro en pause d'un côté le reste. */
fun Settings.restoredFrom(file: Settings): Settings = file.copy(
    welcomed = welcomed,
    diagnostic = diagnostic,
    thresholdPercent = file.thresholdPercent.coerceIn(70, 95),
    delays = file.delays.mapValues { it.value.coerceIn(DELAYS) } + delays,
    platformDelays = file.platformDelays.mapValues { it.value.coerceIn(DELAYS) },
    dormantDays = file.dormantDays.coerceAtLeast(0),
    excluded = file.excluded + excluded,
    pinned = file.pinned + pinned,
    unknownScores = file.unknownScores + unknownScores,
    unknownDates = file.unknownDates + unknownDates,
    askBefore = maxOf(askBefore, file.askBefore),
)

/** Choix du fichier, sans remplacer ceux d'ici. Rangés de nouveau : les clés du fichier ne comptent pas. */
fun AnimeAnswers.restoredFrom(file: AnimeAnswers): AnimeAnswers =
    file.values.filter { it.byUser }.fold(emptyMap<String, AnimeAnswer>()) { all, answer -> all.with(answer) } + this

fun EntryAnswers.withChoicesOf(file: EntryAnswers): EntryAnswers {
    val valid = file.values.filter { answer -> answer.byUser && answer.number > 0 && answer.entry?.let { it.id > 0 && (it.progress ?: 0) > 0 } == true }
    // Sans saison, chaque épisode a sa réponse : toutes sont reprises, sauf pour une saison déjà choisie ici
    val here = chosen().map { Triple(it.platform, it.series.lowercase(), it.season) }.toSet()
    return valid.filter { Triple(it.platform, it.series.lowercase(), it.season) !in here }
        .fold(this) { all, answer -> all.with(answer.copy(choices = answer.choices.filter { choice -> choice.cover?.startsWith("https://") != false })) }
}

/** Épisodes du fichier, pour mémoire : `ignored`, ils ne partent jamais vers une liste. */
fun List<Watched>.restoredFrom(file: List<Watched>): List<Watched> =
    (this + file.map { it.copy(ignored = true, confirmedAt = null) }).distinctBy { listOf(it.platform, it.series, it.episode, it.at) }.sortedByDescending { it.at }.take(MAX_HISTORY)

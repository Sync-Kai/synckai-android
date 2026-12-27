package app.synckai.android.data

import app.synckai.android.BuildConfig
import app.synckai.android.core.list.SeriesSort
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.DEFAULT_THRESHOLD_PERCENT
import kotlinx.serialization.Serializable

/** `ignored` plutôt que « suivies » : une plateforme ajoutée plus tard est suivie d'office. */
@Serializable
data class Settings(
    val welcomed: Boolean = false,
    val ignored: Set<Platform> = emptySet(),
    val thresholdPercent: Int = DEFAULT_THRESHOLD_PERCENT,
    val notification: Boolean = true,
    /** Notifications d'un épisode ajouté à AniList ou à vérifier. */
    val syncNotification: Boolean = true,
    /** Notification d'un épisode sorti d'une série en cours. */
    val episodeNotification: Boolean = true,
    /** Notification d'une nouvelle suite annoncée. */
    val sequelNotification: Boolean = true,
    val seriesSort: SeriesSort = SeriesSort.NEXT_EPISODE,
    /** Délais « Ajuster l'heure » de l'Agenda, en minutes, par fiche AniList. */
    val delays: Map<Int, Int> = emptyMap(),
    /** Séries exclues depuis « Mes séries » : titre par fiche AniList. */
    val excluded: Map<Int, String> = emptyMap(),
    val diagnostic: Boolean = BuildConfig.DEBUG,
    /** « Fiche ouverte par défaut » : MyAnimeList plutôt qu'AniList, quand les deux comptes sont connectés. */
    val malFirst: Boolean = false,
)

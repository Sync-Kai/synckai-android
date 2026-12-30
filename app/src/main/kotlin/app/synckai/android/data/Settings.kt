package app.synckai.android.data

import app.synckai.android.core.list.ListSort
import app.synckai.android.BuildConfig
import app.synckai.android.core.list.Delays
import app.synckai.android.core.list.DORMANT_DAYS
import app.synckai.android.core.list.SeriesSort
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.DEFAULT_THRESHOLD_PERCENT
import kotlinx.serialization.Serializable

/** « Mes listes » : une ligne par anime, ses affiches en grille, ou une mosaïque serrée. */
enum class ListFormat { ROWS, COVERS, MOSAIC }

/** `PHONE` : comme les réglages d'Android. */
enum class ThemeChoice { DARK, LIGHT, PHONE }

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
    /** Synchro automatique en pause pour les épisodes vus avant cette date : `Long.MAX_VALUE` tant qu'elle est coupée. */
    val askBefore: Long = 0,
    /** « À noter » quand une série se termine. */
    val ratingPrompt: Boolean = true,
    /** Ouverte en premier quand un anime est sur plusieurs plateformes. */
    val preferred: Platform? = null,
    /** Minutes entre la diffusion japonaise et la sortie, par plateforme. */
    val platformDelays: Map<Platform, Int> = emptyMap(),
    /** Jours sans épisode vu avant « En sommeil », 0 pour jamais. */
    val dormantDays: Int = DORMANT_DAYS,
    /** Agenda : la semaine en planche de manga plutôt qu'en liste. */
    val manga: Boolean = false,
    /** Section montrée à l'ouverture (`Section`), `null` pour « En cours ». */
    val opening: String? = null,
    /** Membres d'AniList que la personne ne veut plus voir : nom par numéro. */
    val hidden: Map<Int, String> = emptyMap(),
    /** Tenue que Kai porte au démarrage : nom d'un costume ou d'un succès. */
    val outfit: String? = null,
    /** Tenues déjà montrées dans la garde-robe, `null` avant la première visite. */
    val seenOutfits: Set<String>? = null,
    /** Dernière version dont la page « Nouveautés » a été ouverte : 63 pour la 0.63. */
    val seenNews: Int = 0,
    /** Version de SyncKai (`versionNumber`) que la personne n'a pas voulue : elle n'est plus proposée à l'ouverture. */
    val refusedUpdate: Int = 0,
    /** L'épisode en lecture suit la personne d'un onglet à l'autre, au lieu de rester dans « En cours ». */
    val playingEverywhere: Boolean = true,
    /** Commentaires d'un épisode pas encore vu : cachés jusqu'à ce qu'on les touche. */
    val spoilerShield: Boolean = true,
    val listFormat: ListFormat = ListFormat.ROWS,
    /** « À compléter », dans Activité : les anciennes séries sans note ou sans date de fin. */
    val fillPrompt: Boolean = true,
    /** Séries terminées dont la personne ne sait plus la note, ou la date. */
    val unknownScores: Set<Int> = emptySet(),
    val unknownDates: Set<Int> = emptySet(),
    /** Langue des titres, `null` : celle du compte AniList. */
    val titles: TitleLanguage? = null,
    val listSort: ListSort = ListSort.SCORE,
    /** « À voir en premier » : animes gardés en haut de « À regarder », par numéro AniList, ou MyAnimeList en négatif. Rien n'en est écrit sur leurs sites. */
    val pinned: Set<Int> = emptySet(),
    val theme: ThemeChoice = ThemeChoice.DARK,
    /** Fil d'AniList rangé par anime plutôt que dans l'ordre. */
    val feedByAnime: Boolean = true,
    /** Écran de veille : le jour se lève avant le réveil. */
    val dawn: Boolean = true,
) {
    val autoSync get() = askBefore != Long.MAX_VALUE
    val allDelays get() = Delays(delays, platformDelays)

    /** Les épisodes vus pendant la pause attendent toujours un accord. */
    fun withAutoSync(on: Boolean, now: Long) = copy(askBefore = if (on) now else Long.MAX_VALUE)
}

package app.synckai.android.service

import app.synckai.android.core.list.Release
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.parseReleases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Un calendrier plus récent n'est pas relu à l'ouverture de l'écran. */
private const val FRESH_MS = 90_000L

/** 50 sorties par page : une seule suffit presque toujours (extension : `AGENDA_SCHEDULE_PAGES`). */
private const val MAX_PAGES = 8

/** `releases` : `null` tant que la semaine n'a pas été lue. */
data class ScheduleState(val releases: List<Release>? = null, val failed: Boolean = false)

/** « Agenda » : sorties de la semaine pour les séries en cours, gardées en mémoire seulement. */
class ReleaseSchedule(private val scope: CoroutineScope, private val list: AniListList, private val journal: Journal) {
    private data class Week(val seriesIds: Set<Int>, val from: Long, val to: Long)

    private val shown = MutableStateFlow(ScheduleState())
    val state: StateFlow<ScheduleState> = shown.asStateFlow()

    private var asked: Week? = null
    private var readAt = 0L
    private var reading: Job? = null

    fun refresh(seriesIds: Set<Int>, from: Long, to: Long) {
        if (seriesIds.isEmpty()) return
        // Une série retirée de la liste ne demande pas de relire
        val covered = asked?.let { it.from == from && it.to == to && it.seriesIds.containsAll(seriesIds) } == true
        if (covered && (reading?.isActive == true || System.currentTimeMillis() - readAt in 0 until FRESH_MS)) return
        reading?.cancel()
        readAt = 0
        val week = Week(seriesIds, from, to).also { asked = it }
        shown.update { ScheduleState(it.releases.takeIf { covered }) }
        reading = scope.launch {
            val releases = read(week)
            if (releases != null) readAt = System.currentTimeMillis()
            shown.update { if (releases == null) it.copy(failed = true) else ScheduleState(releases) }
            journal.log("liste", "Agenda : ${releases?.size ?: "échec"}, ${week.seriesIds.size} série(s)")
        }
    }

    /** `null` en cas d'échec. */
    private suspend fun read(week: Week): List<Release>? {
        val releases = mutableListOf<Release>()
        for (page in 1..MAX_PAGES) {
            val reply = list.releases(week.seriesIds, week.from, week.to, page) as? ApiReply.Data ?: return null
            val read = parseReleases(reply.data) ?: return null
            releases += read.releases
            if (!read.more) break
        }
        return releases
    }
}

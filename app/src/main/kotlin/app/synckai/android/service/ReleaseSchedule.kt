package app.synckai.android.service

import app.synckai.android.core.list.Release
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.KeptAnswers
import app.synckai.android.data.parseReleases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Un calendrier plus récent n'est pas relu à l'ouverture de l'écran : ses heures changent rarement. Tirer la page le relit. */
private const val FRESH_MS = 15 * 60_000L

/** Plusieurs appuis de suite sur ‹ ou › ne font qu'une demande, comme dans l'extension. */
private const val STEP_MS = 300L

/** 50 sorties par page : une seule suffit presque toujours (extension : `AGENDA_SCHEDULE_PAGES`). */
private const val MAX_PAGES = 8

/** Une semaine lue pour `seriesIds`. `releases` : `null` tant qu'elle ne l'a pas été. */
@Serializable
data class ReleaseWeek(val seriesIds: Set<Int> = emptySet(), val releases: List<Release>? = null, val at: Long = 0, val loading: Boolean = false, val failed: Boolean = false)

/** « Agenda » : sorties des séries en cours, semaine par semaine. Celles des derniers jours s'affichent aussitôt. */
class ReleaseSchedule(private val scope: CoroutineScope, private val kept: KeptAnswers, private val journal: Journal, private val ask: suspend (Set<Int>, Long, Long, Int) -> ApiReply) {
    private val shown = MutableStateFlow(emptyMap<Long, ReleaseWeek>())

    /** Par date de début. */
    val weeks: StateFlow<Map<Long, ReleaseWeek>> = shown.asStateFlow()
    private var reading: Job? = null

    fun refresh(seriesIds: Set<Int>, from: Long, to: Long, force: Boolean = false) {
        // La semaine quittée avant sa réponse n'intéresse plus
        val stepping = reading?.isActive == true
        reading?.cancel()
        shown.update { weeks -> weeks.mapValues { it.value.copy(loading = false) } }
        // Une série retirée de la liste ne demande pas de relire
        val known = shown.value[from]?.takeIf { it.seriesIds.containsAll(seriesIds) }
        if (seriesIds.isEmpty() || (!force && known?.isFresh() == true)) return
        var asked = ReleaseWeek(seriesIds, known?.releases, loading = true)
        shown.update { it + (from to asked) }
        reading = scope.launch {
            if (known == null) kept.read("week-$from", ReleaseWeek.serializer())?.takeIf { it.seriesIds.containsAll(seriesIds) }?.let { week ->
                if (!force && week.isFresh()) return@launch shown.update { it + (from to week) }
                asked = asked.copy(releases = week.releases)
                shown.update { it + (from to asked) }
            }
            if (stepping) delay(STEP_MS)
            val releases = read(seriesIds, from, to)
            val read = if (releases == null) asked.copy(loading = false, failed = true) else ReleaseWeek(seriesIds, releases, System.currentTimeMillis())
            shown.update { it + (from to read) }
            if (releases != null) kept.write("week-$from", ReleaseWeek.serializer(), read)
            journal.log("liste", "Agenda : ${releases?.size ?: "échec"}, ${seriesIds.size} série(s)")
        }
    }

    private fun ReleaseWeek.isFresh() = System.currentTimeMillis() - at in 0 until FRESH_MS

    /** `null` en cas d'échec. */
    suspend fun read(seriesIds: Set<Int>, from: Long, to: Long): List<Release>? {
        val releases = mutableListOf<Release>()
        for (page in 1..MAX_PAGES) {
            val reply = ask(seriesIds, from, to, page) as? ApiReply.Data ?: return null
            val read = parseReleases(reply.data) ?: return null
            releases += read.releases
            if (!read.more) break
        }
        return releases
    }
}

package app.synckai.android.service

import app.synckai.android.core.list.Liked
import app.synckai.android.core.list.RatedEntry
import app.synckai.android.core.list.RecoCard
import app.synckai.android.core.list.similar
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.parseRatedList
import app.synckai.android.data.parseRecommendations
import app.synckai.android.data.parseViewer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** `cards` : `null` pendant la lecture. `added` : statut dans la liste après « + À regarder ». */
data class SimilarState(
    val id: Int,
    val title: String,
    val cards: List<RecoCard>? = null,
    val failed: Boolean = false,
    val busy: Set<Int> = emptySet(),
    val added: Map<Int, ListStatus> = emptyMap(),
    val notAdded: Set<Int> = emptySet(),
)

/** « Dans le même esprit » : ce que la communauté d'AniList recommande pour une série, sans ce que la personne a déjà. */
class SimilarReader(private val scope: CoroutineScope, private val account: AniListAccount, private val list: AniListList, private val journal: Journal) {
    private val shown = MutableStateFlow<SimilarState?>(null)
    private var reading: Job? = null

    /** `null` : fermé. */
    val state = shown.asStateFlow()

    /** `dismissed` : « Pas intéressé » de « Pour toi ». */
    fun open(id: Int, title: String, dismissed: Set<Int>) {
        reading?.cancel()
        shown.value = SimilarState(id, title)
        reading = scope.launch {
            val cards = read(id, dismissed)
            shown.value = SimilarState(id, title, cards, failed = cards == null)
            journal.log("liste", "Dans le même esprit · fiche $id : ${cards?.size ?: "échec"}")
        }
    }

    fun close() {
        reading?.cancel()
        shown.value = null
    }

    fun add(card: RecoCard, plan: suspend (Int) -> ListStatus?) {
        val open = shown.value ?: return
        if (card.id in open.busy) return
        shown.update { it?.copy(busy = it.busy + card.id, notAdded = it.notAdded - card.id) }
        scope.launch {
            val status = plan(card.id)
            shown.update {
                it?.copy(busy = it.busy - card.id, added = if (status == null) it.added else it.added + (card.id to status), notAdded = if (status == null) it.notAdded + card.id else it.notAdded)
            }
        }
    }

    private suspend fun read(id: Int, dismissed: Set<Int>): List<RecoCard>? {
        val entries = entries() ?: return null
        val page = (list.recommendations(listOf(id)) as? ApiReply.Data)?.data?.let { parseRecommendations(it, listOf(Liked(id, 1.0, rated = false))) } ?: return null
        return page.found[id].orEmpty().similar(entries, dismissed)
    }

    private suspend fun entries(): List<RatedEntry>? {
        val session = account.account.value?.takeIf { it.connected } ?: return null
        val token = account.open(session) ?: return null
        suspend fun ApiReply.data(): JsonObject? {
            if (this == ApiReply.InvalidToken) account.reject(session)
            return (this as? ApiReply.Data)?.data
        }
        val viewer = list.viewer(token).data()?.let(::parseViewer) ?: return null
        return list.rated(token, viewer.id).data()?.let { parseRatedList(it, viewer.mediaListOptions.scoreFormat) }
    }
}

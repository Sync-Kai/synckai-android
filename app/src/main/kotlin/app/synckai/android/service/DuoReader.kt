package app.synckai.android.service

import app.synckai.android.core.list.Duo
import app.synckai.android.core.list.LikerPage
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.RecoItem
import app.synckai.android.core.list.closeness
import app.synckai.android.core.list.plannedByBoth
import app.synckai.android.core.list.watchableBy
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.parseBothLists
import app.synckai.android.data.parseCards
import app.synckai.android.data.parseFollowed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Une page d'AniList. */
private const val PAGE = 50

/** `null` : la lecture a échoué. */
interface DuoSource {
    /** Change avec le compte. */
    val session: Long?
    suspend fun followed(page: Int): LikerPage?
    suspend fun with(member: Int): Duo?
}

class AniListDuo(private val account: AniListAccount, private val api: AniListList, private val me: suspend () -> Int?) : DuoSource {
    override val session get() = account.account.value?.since

    override suspend fun followed(page: Int): LikerPage? = me()?.let { me -> account.readSigned { api.followed(it, me, page) } }?.let(::parseFollowed)

    override suspend fun with(member: Int): Duo? {
        val me = me() ?: return null
        val (mine, theirs) = account.readSigned { api.both(it, me, member) }?.let(::parseBothLists) ?: return null
        // shortcut: 50 animes en commun au plus, une deuxième page si quelqu'un en a davantage
        val ids = plannedByBoth(mine, theirs).take(PAGE)
        val cards = if (ids.isEmpty()) emptyList() else (api.cards(ids) as? ApiReply.Data)?.data?.let(::parseCards) ?: return null
        return Duo(cards.watchableBy(mine, theirs), closeness(mine, theirs))
    }
}

/** `members` : personnes suivies ; `next` : page suivante. `member` : avec qui ; `duo` : `null` pendant la lecture. `pick` : choisi par Kai. */
data class DuoState(
    val members: List<PersonLink>? = null,
    val next: Int? = null,
    val member: PersonLink? = null,
    val duo: Duo? = null,
    val pick: RecoItem? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
)

/** « À deux » : ce que la personne et quelqu'un qu'elle suit ont prévu tous les deux. En mémoire seulement. */
class DuoReader(private val scope: CoroutineScope, private val source: DuoSource) {
    private val shown = MutableStateFlow(DuoState())
    private var reading: Job? = null
    private var session: Long? = null
    val state = shown.asStateFlow()

    /** À l'ouverture : les personnes suivies ne sont lues qu'une fois. */
    fun open() {
        if (session != source.session) {
            reading?.cancel()
            shown.value = DuoState()
            session = source.session
        }
        if (shown.value.members == null && !shown.value.loading) read(1)
    }

    /** Suivre quelqu'un, ou ne plus le suivre : la liste sera relue. */
    fun forget() {
        session = null
    }

    /** La suite des personnes suivies, ou une nouvelle lecture après un échec. */
    fun more() {
        val now = shown.value
        if (!now.loading) if (now.member != null) choose(now.member) else read(now.next ?: 1)
    }

    private fun read(page: Int) {
        shown.update { it.copy(loading = true, failed = false) }
        reading = scope.launch {
            val found = source.followed(page)
            shown.update {
                if (found == null) it.copy(loading = false, failed = true)
                else it.copy(members = (it.members.orEmpty() + found.items).distinctBy { member -> member.id }, next = (page + 1).takeIf { _ -> found.more }, loading = false)
            }
        }
    }

    fun choose(member: PersonLink) {
        reading?.cancel()
        shown.update { it.copy(member = member, duo = null, pick = null, loading = true, failed = false) }
        reading = scope.launch {
            val duo = source.with(member.id)
            shown.update { it.copy(duo = duo, loading = false, failed = duo == null) }
        }
    }

    /** Retour aux personnes suivies. */
    fun leave() {
        reading?.cancel()
        shown.update { it.copy(member = null, duo = null, pick = null, loading = false, failed = false) }
    }

    /** « Laisser Kai choisir » : jamais deux fois de suite le même. */
    fun pick() = shown.update { now ->
        val items = now.duo?.items.orEmpty()
        now.copy(pick = items.filter { it != now.pick }.randomOrNull() ?: items.firstOrNull())
    }
}

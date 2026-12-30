package app.synckai.android.service

import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.OwnEntry
import androidx.datastore.core.DataStore
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.ListUpdate
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.Journal
import app.synckai.android.data.ListMedia
import app.synckai.android.data.ListOptions
import app.synckai.android.data.Reading
import app.synckai.android.data.Settings
import app.synckai.android.data.Viewer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

internal class MemoryStore<T>(value: T) : DataStore<T> {
    override val data = MutableStateFlow(value)
    override suspend fun updateData(transform: suspend (t: T) -> T): T = transform(data.value).also { data.value = it }
}

/** Un service en mémoire. `listed` : ses entrées, par numéro d'AniList (négatif : inconnue d'AniList). */
private class FakeService(override val name: String, var format: ScoreFormat, val listed: MutableMap<Int, ListEntry>, connected: Boolean = true) : ListService {
    override val account = MutableStateFlow<Account?>(if (connected) Account(token = "x", expiresAt = Long.MAX_VALUE, since = 1) else Account())
    override val writing = Mutex()
    val rated = mutableMapOf<Int, Double>()
    val comments = mutableMapOf<Int, String>()
    val finished = mutableMapOf<Int, PartialDate>()
    val formats = mutableListOf<ScoreFormat>()
    var down = false
    var refuses = false

    override fun view(watched: Watched) = watched
    override fun withResult(watched: Watched, sync: ListSync) = watched
    override fun key(session: Account) = session.since
    override suspend fun read(session: Account, mediaId: Int) = if (down) Reading.Failed else Reading.Found(ListMedia(12, listed[mediaId]))
    override suspend fun save(session: Account, mediaId: Int, update: ListUpdate.Write): Boolean {
        listed[mediaId] = listed.getValue(mediaId).copy(status = update.status, progress = update.progress)
        return true
    }
    override suspend fun viewer(session: Account) = Viewer(1, ListOptions(format))
    override suspend fun watching(session: Account, viewer: Viewer) = listed.filter { it.value.status == ListStatus.CURRENT }.map { (id, entry) -> Series(id, "$name $id", progress = entry.progress) }
    override suspend fun rate(session: Account, mediaId: Int, score: Double, format: ScoreFormat): Boolean {
        rated[mediaId] = score
        formats += format
        return true
    }
    override suspend fun edit(session: Account, mediaId: Int, update: ListUpdate.Write?, before: OwnEntry, after: OwnEntry, format: ScoreFormat): Boolean {
        if (refuses) return false
        update?.let { listed[mediaId] = listed.getValue(mediaId).copy(status = it.status, progress = it.progress, repeat = it.repeat ?: listed.getValue(mediaId).repeat) }
        if (after.score != before.score) rated[mediaId] = after.score ?: 0.0
        after.finished?.let { finished[mediaId] = it }
        return true
    }
    override suspend fun notes(session: Account, mediaId: Int) = comments[mediaId].orEmpty()
    override suspend fun comment(session: Account, mediaId: Int, notes: String) = !refuses.also { if (!it) comments[mediaId] = notes }
    override suspend fun remove(session: Account, mediaId: Int): Boolean {
        listed.remove(mediaId)
        return true
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SeriesListTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val settings = MutableStateFlow<Settings?>(Settings(malFirst = true))
    private val aniList = FakeService("AniList", ScoreFormat.POINT_100, mutableMapOf(1 to ListEntry(ListStatus.CURRENT, 5)))
    private val mal = FakeService("MyAnimeList", ScoreFormat.POINT_10, mutableMapOf(1 to ListEntry(ListStatus.CURRENT, 3), -9 to ListEntry(ListStatus.CURRENT, 1)))

    @After fun stop() = scope.cancel()

    private val online = MutableStateFlow(true)

    private fun open(first: FakeService = aniList, hold: Long = 4_000, kept: SeriesCache = SeriesCache(), shownFor: Long = 10_000) = SeriesList(scope, MemoryStore(SeriesCache()), MemoryStore(kept), settings, first, mal, Journal(ApplicationProvider.getApplicationContext()) { false }, online, hold, shownFor).also { it.refresh() }

    private fun SeriesList.wait(condition: (SeriesState) -> Boolean): SeriesState = runBlocking { withTimeout(5_000) { state.first(condition) } }
    private fun SeriesList.read() = wait { it.series != null }.series.orEmpty()

    @Test fun showsTheListOfTheDefaultAccount() {
        val list = open()
        assertEquals(listOf("MyAnimeList 1", "MyAnimeList -9"), list.read().map { it.title })
        assertEquals(ScoreFormat.POINT_10, list.state.value.format)
        settings.update { it?.copy(malFirst = false) }
        list.refresh()
        assertEquals(listOf("AniList 1"), list.wait { state -> state.series?.size == 1 }.series.orEmpty().map { it.title })
    }

    @Test fun showsTheOnlyConnectedAccount() {
        settings.value = Settings()
        assertEquals(2, open(FakeService("AniList", ScoreFormat.POINT_100, mutableMapOf(), connected = false)).read().size)
    }

    @Test fun eachAccountMovesFromItsOwnProgress() {
        val list = open()
        list.edit(list.read().first(), ListEdit.Step(1))
        assertEquals(4, list.wait { it.series?.first()?.progress == 4 }.series?.first()?.progress)
        assertEquals(4, mal.listed.getValue(1).progress)
        assertEquals(6, aniList.listed.getValue(1).progress)
    }

    @Test fun nothingIsWrittenFromAnOutdatedScreen() {
        val list = open()
        val seen = list.read().first()
        mal.listed[1] = ListEntry(ListStatus.CURRENT, 7)
        list.edit(seen, ListEdit.Step(1))
        assertEquals(SeriesNotice.Result.UNCHANGED, list.wait { it.notice != null }.notice?.result)
        assertEquals(listOf(7, 5), listOf(mal, aniList).map { it.listed.getValue(1).progress })
        assertEquals("l'écran montre la vraie progression", 7, list.wait { it.series?.first()?.progress == 7 }.series?.first()?.progress)
    }

    @Test fun stepsWithoutNetworkAreSentTogetherAfterwards() {
        val list = open()
        list.read()
        online.value = false
        repeat(3) { list.edit(list.state.value.series!!.first(), ListEdit.Step(1)) }
        list.edit(list.state.value.series!!.first(), ListEdit.Step(-1))
        assertEquals("visible tout de suite", 5, list.wait { it.waiting == mapOf(1 to 2) }.series?.first()?.progress)
        list.refresh()
        assertEquals("rien n'est parti", listOf(3, 5), listOf(mal, aniList).map { it.listed.getValue(1).progress })
        online.value = true
        list.refresh(force = true)
        list.wait { it.waiting.isEmpty() && !it.loading }
        assertEquals(listOf(5, 7), listOf(mal, aniList).map { it.listed.getValue(1).progress })
        assertEquals(5, list.state.value.series?.first()?.progress)
    }

    private fun progress() = listOf(mal, aniList).map { it.listed.getValue(1).progress }

    @Test fun aSwipedEpisodeLeavesAfterAMoment() {
        val list = open(hold = 1_500)
        list.addOne(list.read().first())
        val state = list.wait { it.undo != null }
        assertEquals("visible tout de suite", listOf(4, 4), listOf(state.series?.first()?.progress, state.undo?.episode))
        list.refresh(force = true)
        list.wait { !it.loading }
        assertEquals("une lecture ne le fait pas partir", listOf(3, 5), progress())
        list.wait { it.waiting.isEmpty() && it.undo == null }
        assertEquals("chaque compte avance de sa propre progression", listOf(4, 6), progress())
    }

    @Test fun undoWritesNothing() {
        val list = open()
        list.addOne(list.read().first())
        list.wait { it.undo != null }
        list.undo()
        val state = list.wait { it.waiting.isEmpty() }
        assertEquals(3, state.series?.first()?.progress)
        assertNull(state.undo)
        assertEquals(listOf(3, 5), progress())
    }

    @Test fun undoIsForTheAccountOfTheEpisode() {
        val list = open(hold = 300)
        list.addOne(list.read().first())
        list.wait { it.undo != null }
        settings.update { it?.copy(malFirst = false) }
        list.undo()
        runBlocking { delay(600) }
        assertEquals(listOf(3, 5), progress())
    }

    @Test fun aRemovedEpisodeCanComeBack() {
        val list = open()
        list.edit(list.read().first(), ListEdit.Step(-1))
        val state = list.wait { it.undo != null }
        assertEquals("visible tout de suite", listOf(2, 2, true), listOf(state.series?.first()?.progress, state.undo?.episode, state.undo?.removed))
        list.undo()
        assertEquals(3, list.wait { it.waiting.isEmpty() }.series?.first()?.progress)
        assertEquals("rien n'est écrit", listOf(3, 5), progress())
    }

    @Test fun undoOnlyTakesBackTheLastSwipe() {
        val list = open()
        repeat(2) { list.addOne(list.wait { state -> state.series != null }.series!!.first()) }
        assertEquals(5, list.wait { it.waiting == mapOf(1 to 2) }.undo?.episode)
        list.undo()
        list.wait { it.waiting.isEmpty() && it.busy.isEmpty() }
        assertEquals(listOf(4, 6), progress())
    }

    @Test fun aStatusChangeSendsTheSwipedEpisodeFirst() {
        val list = open()
        list.addOne(list.read().first())
        val shown = list.wait { it.held == setOf(1) }.series!!.first()
        list.edit(shown, ListEdit.Status(ListStatus.PAUSED))
        assertEquals(SeriesNotice.Result.PAUSED, list.wait { it.notice != null && it.busy.isEmpty() }.notice?.result)
        assertEquals(listOf(4, 6), progress())
        assertEquals(ListStatus.PAUSED, mal.listed.getValue(1).status)
    }

    @Test fun aSwipeLeftByAClosedAppIsSentAtTheNextReading() {
        val series = Series(1, "MyAnimeList 1", progress = 3)
        val list = open(kept = SeriesCache(1, series = listOf(series), at = 1, waiting = listOf(WaitingStep(series, 1, 1, held = 5_001))))
        list.refresh()
        list.wait { it.waiting.isEmpty() && !it.loading }
        assertEquals(listOf(4, 6), progress())
    }

    @Test fun nothingAfterTheLastEpisode() {
        val list = open()
        list.addOne(list.read().first().copy(progress = 12, episodes = 12))
        assertNull(list.state.value.undo)
        assertEquals(emptyMap<Int, Int>(), list.state.value.waiting)
    }

    @Test fun aStepThatFailsStaysWaiting() {
        val list = open()
        list.read()
        online.value = false
        list.edit(list.state.value.series!!.first(), ListEdit.Step(1))
        online.value = true
        mal.down = true
        list.refresh()
        assertEquals(mapOf(1 to 1), list.wait { !it.loading }.waiting)
        mal.down = false
        // Un appui de plus rejoint celui qui attend
        list.edit(list.state.value.series!!.first(), ListEdit.Step(1))
        list.wait { it.waiting.isEmpty() }
        assertEquals(5, mal.listed.getValue(1).progress)
    }

    @Test fun aListChangedElsewhereWinsOverWaitingSteps() {
        val list = open()
        list.read()
        online.value = false
        list.edit(list.state.value.series!!.first(), ListEdit.Step(1))
        mal.listed[1] = ListEntry(ListStatus.CURRENT, 8)
        online.value = true
        list.refresh(force = true)
        assertEquals(SeriesNotice.Result.UNCHANGED, list.wait { it.waiting.isEmpty() && !it.loading }.notice?.result)
        assertEquals(8, mal.listed.getValue(1).progress)
        assertEquals(8, list.state.value.series?.first()?.progress)
    }

    @Test fun stepsUndoneWithoutNetworkLeaveNothing() {
        val list = open()
        list.read()
        online.value = false
        list.edit(list.state.value.series!!.first(), ListEdit.Step(1))
        list.edit(list.state.value.series!!.first(), ListEdit.Step(-1))
        list.wait { it.waiting.isEmpty() }
    }

    @Test fun aSeriesRemovedElsewhereNoLongerWaits() {
        val list = open()
        list.read()
        online.value = false
        list.edit(list.state.value.series!!.first(), ListEdit.Step(1))
        mal.listed.remove(1)
        online.value = true
        list.refresh(force = true)
        list.wait { it.waiting.isEmpty() && !it.loading }
        assertEquals("rien n'y est remis", setOf(-9), mal.listed.keys)
    }

    @Test fun aSeriesUnknownToAniListStaysOnMyAnimeList() {
        val list = open()
        aniList.down = true
        list.edit(list.read().last(), ListEdit.Step(1))
        assertEquals(2, list.wait { it.series?.last()?.progress == 2 }.series?.last()?.progress)
        assertNull("AniList n'est pas appelé", list.wait { it.busy.isEmpty() }.notice)
    }

    @Test fun theOtherAccountMissingTheChangeIsSaid() {
        val list = open()
        aniList.down = true
        list.edit(list.read().first(), ListEdit.Step(1))
        assertEquals(SeriesNotice("MyAnimeList 1", SeriesNotice.Result.OTHER_FAILED, "MyAnimeList", "AniList"), list.wait { it.notice != null }.notice)
    }

    @Test fun aFinishedSeriesIsRatedFromAniList() {
        mal.listed.remove(1)
        settings.value = Settings()
        val list = open()
        list.edit(list.read().first(), ListEdit.Status(ListStatus.COMPLETED))
        val toRate = list.wait { it.toRate.isNotEmpty() }.toRate.single()
        assertEquals(1, toRate.id)
        list.wait { it.busy.isEmpty() }
        settings.value = Settings(malFirst = true)
        list.rate(toRate, 8.0)
        list.wait { it.toRate.isEmpty() }
        assertEquals(mapOf(1 to 8.0), aniList.rated)
        assertEquals("absente de MyAnimeList : jamais ajoutée", emptyMap<Int, Double>(), mal.rated)
    }

    @Test fun removesFromBothAccounts() {
        val list = open()
        list.remove(list.read().first())
        assertEquals(1, list.wait { it.series?.size == 1 }.series?.size)
        list.wait { it.busy.isEmpty() }
        assertEquals(emptyMap<Int, ListEntry>(), aniList.listed)
    }

    /** Audit du 2026-12-27 : revue sur un compte, terminée sur l'autre. */
    @Test fun aSeriesCompletedElsewhereStaysCompleted() {
        val done = ListEntry(ListStatus.COMPLETED, 12)
        aniList.listed[1] = done
        val list = open()
        list.edit(list.read().first(), ListEdit.Step(-1))
        assertEquals(2, list.wait { it.busy.isEmpty() && it.series?.first()?.progress == 2 }.series?.first()?.progress)
        list.edit(list.read().first(), ListEdit.Status(ListStatus.DROPPED))
        list.wait { it.notice?.result == SeriesNotice.Result.DROPPED }
        assertEquals(done, aniList.listed.getValue(1))
    }

    private fun SeriesList.comment(text: String): SeriesNotice? {
        val series = read().first()
        openNotes(series)
        wait { it.notes?.text != null }
        saveNotes(series, text)
        return wait { it.busy.isEmpty() && it.notice != null }.notice
    }

    @Test fun commentsOfTheTwoAccountsAreNotMixed() {
        mal.comments[1] = "de MyAnimeList"
        settings.value = Settings()
        val list = open()
        list.openNotes(list.read().first())
        assertEquals("celui de l'autre compte n'est pas proposé", "", list.wait { it.notes?.text != null }.notes?.text)
        assertEquals(SeriesNotice.Result.OTHER_KEPT, list.comment("nouveau")?.result)
        assertEquals("nouveau" to "de MyAnimeList", aniList.comments[1] to mal.comments[1])
        mal.comments[1] = "nouveau"
        assertEquals("le même des deux côtés", SeriesNotice.Result.NOTED, list.comment("suite")?.result)
        assertEquals("suite" to "suite", aniList.comments[1] to mal.comments[1])
    }

    @Test fun thePageOpensTheAniListComment() {
        aniList.comments[1] = "d'AniList"
        mal.comments[1] = "de MyAnimeList"
        val list = open()
        val series = list.read().first()
        list.openNotes(series, onAniList = true)
        assertEquals("d'AniList", list.wait { it.notes?.text != null }.notes?.text)
        list.saveNotes(series, "relu")
        assertEquals(SeriesNotice.Result.OTHER_KEPT, list.wait { it.busy.isEmpty() && it.notice != null }.notice?.result)
        assertEquals("relu" to "de MyAnimeList", aniList.comments[1] to mal.comments[1])
    }

    @Test fun aCommentNotSentIsGivenBack() {
        mal.refuses = true
        val list = open()
        assertEquals(SeriesNotice.Result.FAILED, list.comment("long texte")?.result)
        assertEquals("long texte", list.state.value.notes?.draft)
    }

    /** Formulaire de la fiche d'AniList, envoyé après `change`. */
    private fun SeriesList.fill(change: OwnEntry.() -> OwnEntry): SeriesNotice.Result? {
        val before = aniList.listed.getValue(1).let { OwnEntry(it.status, it.progress, it.repeat) }
        openForm(SeriesForm(Series(1, "X"), before, 12, onAniList = true))
        changeForm(before.change())
        saveForm()
        return wait { it.busy.isEmpty() && it.notice != null }.notice?.result
    }

    @Test fun theFormChangesBothAccountsFromTheirOwnEntry() {
        val list = open()
        assertEquals(SeriesNotice.Result.EDITED, list.fill { copy(status = ListStatus.PAUSED, score = 8.5) })
        assertEquals(listOf(ListEntry(ListStatus.PAUSED, 5), ListEntry(ListStatus.PAUSED, 3)), listOf(aniList, mal).map { it.listed.getValue(1) })
        assertEquals(listOf(8.5, 8.5), listOf(aniList, mal).map { it.rated[1] })
        assertNull("elle n'est plus en cours", list.wait { state -> state.series?.none { it.id == 1 } == true }.form)
        assertEquals(SeriesNotice.Result.EDITED, list.fill { copy(status = ListStatus.CURRENT) })
        list.refresh()
        assertEquals("elle y revient", 2, list.wait { it.series?.size == 2 }.series?.size)
    }

    @Test fun theFormWritesNothingOnAListThatChanged() {
        val list = open()
        val seen = OwnEntry(ListStatus.CURRENT, 4)
        list.openForm(SeriesForm(list.read().first(), seen, 12, onAniList = true))
        list.changeForm(seen.copy(progress = 9))
        list.saveForm()
        assertEquals(SeriesNotice.Result.UNCHANGED, list.wait { it.notice != null }.notice?.result)
        assertEquals(listOf(5, 3), listOf(aniList, mal).map { it.listed.getValue(1).progress })
    }

    @Test fun theFormComesBackWhenItIsNotSaved() {
        aniList.refuses = true
        val list = open()
        assertEquals(SeriesNotice.Result.FAILED, list.fill { copy(progress = 9) })
        assertEquals(9, list.state.value.form?.after?.progress)
        assertEquals("rien sur l'autre compte", 3, mal.listed.getValue(1).progress)
        list.closeForm()
        aniList.refuses = false
        mal.refuses = true
        assertEquals(SeriesNotice.Result.OTHER_FAILED, list.fill { copy(progress = 9) })
        assertEquals(9, aniList.listed.getValue(1).progress)
    }

    @Test fun fillsOnlyWhatIsMissing() = runBlocking {
        settings.value = Settings()
        val list = open()
        list.read()
        mal.listed[1] = ListEntry(ListStatus.COMPLETED, 12, score = 7.0)
        assertEquals(true, list.fillScore(ToRate(1, "Un"), 8.0))
        assertEquals("la note de l'autre compte est gardée", listOf(8.0, null), listOf(aniList, mal).map { it.rated[1] })
        assertEquals(true, list.fillYear(ToRate(1, "Un"), 2021))
        assertEquals(listOf(PartialDate(2021), null), listOf(aniList, mal).map { it.finished[1] })
        aniList.listed[1] = ListEntry(ListStatus.COMPLETED, 12, score = 80.0)
        list.fillScore(ToRate(1, "Un"), 5.0)
        assertEquals("notée ailleurs entre-temps", 8.0, aniList.rated[1])
        aniList.down = true
        assertEquals(false, list.fillScore(ToRate(1, "Un"), 5.0))
    }

    @Test fun whatWasSavedIsSaidForAMomentOnly() {
        val list = open(shownFor = 1_000)
        list.edit(list.read().last(), ListEdit.Status(ListStatus.PAUSED))
        assertEquals(SeriesNotice.Result.PAUSED, list.wait { it.notice != null }.notice?.result)
        list.wait { it.notice == null }
    }

    @Test fun aFailureStaysUntilTheNextAction() {
        val list = open(shownFor = 0)
        aniList.down = true
        list.edit(list.read().first(), ListEdit.Step(1))
        list.wait { it.notice != null }
        Thread.sleep(200)
        assertEquals(SeriesNotice.Result.OTHER_FAILED, list.state.value.notice?.result)
    }

    @Test fun ratesInTheCurrentFormatOfTheProfile() {
        settings.value = Settings()
        aniList.format = ScoreFormat.POINT_10_DECIMAL
        val list = open()
        val series = list.read().first()
        aniList.format = ScoreFormat.POINT_100
        list.rate(series, 8.5)
        list.wait { it.notice?.result == SeriesNotice.Result.RATED }
        assertEquals(listOf(ScoreFormat.POINT_100), aniList.formats)
    }
}

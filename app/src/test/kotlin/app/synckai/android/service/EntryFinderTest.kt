package app.synckai.android.service

import androidx.test.core.app.ApplicationProvider
import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Journal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class EntryFinderTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    @After fun stop() = scope.cancel()

    /** Audit du 2026-12-27 : terminé hors ligne, « Réessayer » ne relançait que l'envoi, jamais la recherche. */
    @Test fun aSearchThatFailedIsMadeAgain() {
        val watched = Watched(Platform.CRUNCHYROLL, "Frieren", Episode(null, 1, "T"), Confidence.SURE, System.currentTimeMillis())
        val anime = mapOf(animeKey(watched.platform, "Frieren") to AnimeAnswer(watched.platform, "Frieren", anime = true, byUser = false))
        var searches = 0
        val finder = EntryFinder(scope, MemoryStore(emptyMap()), Journal(ApplicationProvider.getApplicationContext()) { false }, { null }) { searches++; null }
        finder.start(flowOf(null), flowOf(anime), flowOf(listOf(watched)), flowOf(Account(token = "x", expiresAt = Long.MAX_VALUE, since = 1)))
        assertEquals(1, searches)
        finder.retry()
        assertEquals(2, searches)
    }
}

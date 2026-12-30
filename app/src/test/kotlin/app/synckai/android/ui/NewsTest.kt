package app.synckai.android.ui

import app.synckai.android.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class NewsTest {
    /** Une version sort avec ses nouveautés : « 0.63.2-debug » cherche la 63. */
    @Test fun thisVersionHasItsNews() = assertEquals(BuildConfig.VERSION_NAME.split('.')[1].toInt(), NEWS.first().version)

    @Test fun mostRecentFirst() = assertEquals(NEWS.map { it.version }.distinct().sortedDescending(), NEWS.map { it.version })
}

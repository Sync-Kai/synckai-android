package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import org.junit.Assert.*
import org.junit.Test

class DisneyDetectorTest {
    @Test fun disney() {
        val v = DisneyDetector().onPlayback(Playback("Undead Unluck", "S1:E1 Undead et Unluck", true), 0)
        assertEquals(Verdict.Sure("Undead Unluck", Episode(1, 1, "Undead et Unluck"), Reason.SESSION), v)
    }
}

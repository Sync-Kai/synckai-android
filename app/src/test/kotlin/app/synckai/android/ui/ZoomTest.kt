package app.synckai.android.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomTest {
    private val room = Size(1000f, 2000f)
    private val cover = Size(500f, 750f)
    private val banner = Size(2000f, 400f)

    @Test fun keepsTheTouchedPointInPlace() = assertEquals(Zoom(3f, Offset(-200f, -400f)), Zoom().by(3f, Offset(100f, 200f), Offset.Zero, cover, room))

    @Test fun stopsAtTheEdgeOfTheImage() {
        // 1000 × 200 à l'écran, 3000 × 600 grossie : rien à faire glisser en hauteur
        assertEquals(Zoom(3f, Offset(1000f, 0f)), Zoom(3f).by(1f, Offset.Zero, Offset(5000f, 300f), banner, room))
    }

    @Test fun neverSmallerThanTheScreen() = assertEquals(Zoom(), Zoom(2f, Offset(300f, 0f)).by(0.1f, Offset.Zero, Offset.Zero, cover, room))

    @Test fun waitsForTheImage() = assertEquals(Zoom(), Zoom().by(3f, Offset.Zero, Offset.Zero, Size.Zero, room))
}

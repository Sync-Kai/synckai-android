package app.synckai.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.R
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.Delays
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.Release
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.widgetPlan
import app.synckai.android.core.model.Platform
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

/** Vérifie chaque taille du widget et enregistre son image dans `build/outputs/roborazzi`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi", application = android.app.Application::class)
class WidgetTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zone = ZoneId.of("Europe/Brussels")
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val crunchyroll = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/series/x"))
    private val frieren = Series(154587, "Frieren", "#5a7fb5", progress = 10, episodes = 12, next = NextEpisode(11, at(30, 17)), links = crunchyroll)
    private val slime = Series(2, "Moi, quand je me réincarne en Slime", "#7a5ab5", progress = 3, next = NextEpisode(4, at(31, 16)), links = crunchyroll)
    private val rail = Series(3, "Railgun", "#b55a7f", progress = 7, episodes = 12, airing = AiringStatus.FINISHED, updatedAt = 9)
    private val releases = listOf(Release(10, 154587, 11, at(30, 17)), Release(20, 2, 4, at(31, 16)))

    private val small = WidgetSize(171, 171)
    private val medium = WidgetSize(358, 160)
    private val large = WidgetSize(358, 340)

    private fun plan(now: Long, series: List<Series> = listOf(frieren, slime, rail)) = WidgetContent.Ready(releases.widgetPlan(series, Delays(), now, zone))

    private fun show(name: String, size: WidgetSize, now: Long, content: WidgetContent = plan(now), index: Int = 0): View {
        val views = runBlocking {
            widgetViews(context, size, index, content, now, zone) { color, width, height, _ -> Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.parseColor(color)) } }
        }
        val density = context.resources.displayMetrics.density
        fun exactly(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * density).toInt(), View.MeasureSpec.EXACTLY)
        val view = views.apply(context, FrameLayout(context))
        // Redessiné sur les mêmes vues, comme par l'écran d'accueil
        views.reapply(context, view)
        view.measure(exactly(size.width), exactly(size.height))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(image).apply { drawColor(Color.parseColor("#5c3f93")) })
        image.captureRoboImage("build/outputs/roborazzi/widget-$name.png")
        return view
    }

    private fun View.texts(): List<String> = when {
        visibility != View.VISIBLE -> emptyList()
        this is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).texts() }
        this is TextView -> listOf(text.toString()).filter { it.isNotEmpty() }
        else -> emptyList()
    }

    private fun View.isWhole(): Boolean = visibility != View.VISIBLE || (bottom <= (parent as? View)?.height.let { it ?: bottom } && (this !is ViewGroup || (0 until childCount).all { getChildAt(it).isWhole() }))

    @Test fun beforeTheEpisode() {
        val view = show("medium-tonight", medium, at(30, 14, 40))
        assertEquals(listOf("Ce soir à 18:00", "Frieren", "Épisode 11"), view.texts())
        assertEquals(true, view.isWhole())
    }

    @Test fun inTheHourBefore() {
        val view = show("medium-soon", medium, at(30, 17, 12))
        assertEquals("Dans 48:00", view.texts().first())
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.widget_kai).visibility)
        assertEquals("Dans 48:00", show("small-soon", small, at(30, 17, 12)).texts().first())
    }

    @Test fun onceAvailable() {
        val view = show("medium-available", medium, at(30, 19))
        assertEquals(listOf("Disponible", "Frieren", "Épisode 11", "Regarder"), view.texts())
        assertEquals(true, view.isWhole())
        // Trop bas pour le bouton : l'appui sur la carte ouvre toujours la fiche
        assertEquals(listOf("Disponible", "Frieren", "Épisode 11"), show("medium-low", medium.copy(height = 118), at(30, 19)).texts())
    }

    @Test fun quietDays() {
        assertEquals(listOf("Rien aujourd'hui", "Prochaine sortie : Frieren, épisode 11 · mercredi à 18:00"), show("medium-quiet", medium, at(28, 10)).texts())
        assertEquals(listOf("Rien aujourd'hui", "Aucune sortie dans les sept prochains jours."), show("medium-empty", medium, at(28, 10), plan(at(28, 10), emptyList())).texts())
    }

    /** Chaque petit widget montre une autre série. */
    @Test fun smallOnes() {
        val now = at(30, 14)
        assertEquals(listOf("Ce soir à 18:00", "Frieren"), show("small-tonight", small, now).texts())
        assertEquals(listOf("5 épisodes à voir", "Railgun"), show("small-to-see", small, now, index = 1).texts())
        assertEquals(listOf("Demain à 17:00", slime.title), show("small-tomorrow", small, now, index = 2).texts())
        assertEquals("Frieren", show("small-again", small, now, index = 3).texts().last())
        assertEquals("Rien aujourd'hui", show("small-empty", small, now, plan(now, emptyList())).texts().first())
    }

    @Test fun theWholeWeek() {
        val view = show("large", large, at(30, 19))
        assertEquals(listOf("Cette semaine", "2 sorties", "Mer. 30", "Frieren", "Épisode 11", "Disponible", "Jeu. 31", slime.title, "Épisode 4", "17:00"), view.texts())
    }

    /** Sans sortie de la semaine, le grand montre ce qui reste à voir. */
    @Test fun aWeekWithoutRelease() {
        assertEquals(listOf("Rien aujourd'hui", "Railgun", "Épisode 8", "5 ép."), show("large-quiet", large, at(20, 10)).texts())
        assertEquals(listOf("Rien aujourd'hui", "Aucune sortie dans les sept prochains jours."), show("large-empty", large, at(20, 10), plan(at(20, 10), emptyList())).texts())
    }

    /** Couché, le grand widget est plus large et plus bas : moins de rangées, jamais coupées. */
    @Test fun bothWays() {
        val (portrait, landscape) = widgetSizes(minWidth = 480, maxWidth = 760, minHeight = 233, maxHeight = 340)
        assertEquals(WidgetSize(480, 340, large = true) to WidgetSize(760, 233, large = true), portrait to landscape)
        val late = listOf(rail, rail.copy(id = 4, title = "Ranma 1/2 (2024)", progress = 5, updatedAt = 8), rail.copy(id = 5, title = "Sakamoto Days", progress = 3, updatedAt = 7))
        val rows = listOf("Railgun", "Épisode 8", "5 ép.", "Ranma 1/2 (2024)", "Épisode 6", "7 ép.", "Sakamoto Days", "Épisode 4", "9 ép.")
        val upright = show("large-portrait", portrait, at(20, 10), plan(at(20, 10), late))
        assertEquals(listOf("Rien aujourd'hui") + rows, upright.texts())
        assertEquals(true, upright.isWhole())
        val lying = show("large-landscape", landscape, at(20, 10), plan(at(20, 10), late))
        assertEquals(listOf("Rien aujourd'hui") + rows.take(6), lying.texts())
        assertEquals(true, lying.isWhole())
        // Un lecteur d'écran dit le texte complet
        assertEquals("5 épisodes à voir", lying.findViewById<View>(R.id.widget_when).contentDescription)
    }

    @Test fun sizesOfTheOthers() {
        // Couché sur un téléphone, une seule rangée tiendrait : le moyen dit mieux
        assertEquals(WidgetSize(640, 180, large = false), widgetSizes(358, 640, 180, 340).second)
        assertEquals(medium to WidgetSize(640, 110), widgetSizes(358, 640, 110, 160))
        assertEquals(WidgetSize(320, 160) to WidgetSize(320, 160), widgetSizes(0, 0, 0, 0))
    }

    @Test fun withoutAnAccount() {
        assertEquals(listOf("SyncKai", "Connecte un compte pour voir tes prochains épisodes."), show("medium-signed-out", medium, 0, WidgetContent.SignedOut).texts())
        assertEquals("Chargement de la semaine…", show("small-loading", small, 0, WidgetContent.Loading).texts().last())
    }

    /** La carte ouvre la fiche dans SyncKai, le bouton ouvre la plateforme. */
    @Test fun whereItLeads() {
        val view = show("medium-links", medium, at(30, 19))
        view.findViewById<View>(android.R.id.background).performClick()
        val started = shadowOf(context as android.app.Application)
        val page = started.nextStartedActivity
        assertNotNull(page)
        assertEquals(154587, page.getIntExtra(MainActivity.ANIME, 0))
        view.findViewById<View>(R.id.widget_watch).performClick()
        assertEquals("https://www.crunchyroll.com/series/x", started.nextStartedActivity.dataString)
    }
}

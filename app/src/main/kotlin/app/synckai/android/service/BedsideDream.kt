package app.synckai.android.service

import android.app.AlarmManager
import android.service.dreams.DreamService
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.synckai.android.container
import app.synckai.android.core.list.SkyTime
import app.synckai.android.core.list.sky
import app.synckai.android.data.inLanguage
import app.synckai.android.ui.Bedside
import app.synckai.android.ui.BedsideScene
import app.synckai.android.ui.WidgetContent
import app.synckai.android.ui.bedside
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import java.time.ZoneId

private const val MINUTE_MS = 60_000L

/** Entre deux lectures de la liste : elles ne coûtent rien tant que la dernière est fraîche. */
private const val READ_MINUTES = 15L

/** Positions prises tour à tour, en dp : une heure immobile toute la nuit marquerait l'écran. */
private val SHIFTS = listOf(0 to 0, 6 to 3, -4 to 5, 3 to -5, -6 to -3, 5 to 1, -2 to -4, 2 to 4).map { (x, y) -> Offset(x.toFloat(), y.toFloat()) }

/** Le dernier réveil annoncé par Android, et le dernier passé. Gardés entre deux mises en veille : un réveil qui sonne la termine. */
private var announced: Long? = null
private var rang: Long? = null

/** « Kai de chevet » : l'écran de veille d'Android, choisi par la personne dans ses réglages. Un toucher le ferme. */
class BedsideDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = saved.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        // Compose cherche ces deux-là autour de sa vue ; une activité les donne d'elle-même
        window.decorView.setViewTreeLifecycleOwner(this)
        window.decorView.setViewTreeSavedStateRegistryOwner(this)
        registry.currentState = Lifecycle.State.RESUMED
        val context = inLanguage()
        setContentView(ComposeView(context).apply {
            setContent {
                var shown by remember { mutableStateOf<Bedside?>(null) }
                var minute by remember { mutableStateOf(0L) }
                val zone = remember { ZoneId.systemDefault() }
                LaunchedEffect(Unit) {
                    val widgets = this@BedsideDream.container.widgets
                    var readAt: Long? = null
                    while (true) {
                        val now = System.currentTimeMillis()
                        minute = now / MINUTE_MS
                        val alarm = nextAlarm(now)
                        val sky = sky(now, alarm, rang, this@BedsideDream.container.settings.filterNotNull().first().dawn, zone)
                        isScreenBright = sky.time != SkyTime.NIGHT
                        // L'écran s'éclaire avec le ciel, au lieu de s'allumer d'un coup vingt minutes avant le réveil
                        window.attributes = window.attributes.apply {
                            screenBrightness = if (sky.time == SkyTime.DAWN) sky.light.coerceAtLeast(0.01f) else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        }
                        suspend fun show() {
                            val content = widgets.content(now, zone)
                            shown = context.bedside(sky, (content as? WidgetContent.Ready)?.plan, content != WidgetContent.SignedOut, alarm, now, zone)
                        }
                        show()
                        if (sky.time != SkyTime.NIGHT && readAt.let { it == null || minute - it >= READ_MINUTES }) {
                            readAt = minute
                            widgets.read()
                            show()
                        }
                        delay(MINUTE_MS - System.currentTimeMillis() % MINUTE_MS)
                    }
                }
                shown?.let { BedsideScene(it, zone, Modifier.fillMaxSize(), SHIFTS[(minute % SHIFTS.size).toInt()]) }
            }
        })
    }

    override fun onDetachedFromWindow() {
        registry.currentState = Lifecycle.State.DESTROYED
        super.onDetachedFromWindow()
    }

    private fun nextAlarm(now: Long): Long? {
        announced?.let { if (it <= now) rang = it }
        return getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime.also { announced = it }
    }
}

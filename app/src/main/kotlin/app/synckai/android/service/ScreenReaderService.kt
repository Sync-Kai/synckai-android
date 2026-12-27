package app.synckai.android.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.synckai.android.container
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.detection.POLLED
import app.synckai.android.core.detection.needsPolling

private const val READ_DELAY_MS = 400L
private const val POLL_DELAY_MS = 1_000L
private const val PRIME_SCREEN = "écran Prime"
private const val MAX_NODES = 800
private const val MAX_DEPTH = 60

/** Lit le texte des seules applications déclarées dans `res/xml/screen_reader_service.xml`. N'agit jamais sur l'écran. */
class ScreenReaderService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val reading = Runnable { read() }
    private var scheduled = false

    override fun onServiceConnected() = container.journal.log("écran", "Lecture de l'écran active")

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val platform = Platform.of(event.packageName) ?: return
        if (!container.tracking.isFollowed(platform)) return
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            container.tracking.onTap(platform, (event.contentDescription ?: event.source?.contentDescription)?.toString())
            return
        }
        // Une lecture au plus toutes les 400 ms, la dernière image comprise
        if (!scheduled) {
            scheduled = true
            handler.removeCallbacks(reading)
            handler.postDelayed(reading, READ_DELAY_MS)
        }
    }

    private fun read() {
        scheduled = false
        handler.removeCallbacks(reading)
        // Android peut sinon resservir des éléments périmés
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) clearCache()
        // Sans préchargement : d'une autre application passée devant, seul le nom de paquet est demandé
        val active = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) getRootInActiveWindow(0) else rootInActiveWindow
        val root = active ?: adnWindow()
        val platform = Platform.of(root?.packageName)?.takeIf(container.tracking::isFollowed)
        val nodes = if (root != null && platform != null) read(root, platform) else emptyList()
        if (platform == null && container.tracking.isOpen(Platform.PRIME)) container.journal.log(PRIME_SCREEN, "Prime Video · écran illisible")
        // Le volet de notifications ou une fenêtre vide ne doit pas arrêter la relecture : Prime Video ne signale pas tous ses changements
        val open = POLLED.any { (platform == null || platform == it) && container.tracking.isOpen(it) }
        if (open || platform != null && needsPolling(platform, nodes)) handler.postDelayed(reading, POLL_DELAY_MS)
    }

    /** Android ne donne pas toujours la fenêtre active du lecteur d'ADN (vu avec uiautomator) : elle est cherchée parmi les fenêtres visibles. */
    private fun adnWindow(): AccessibilityNodeInfo? =
        if (container.tracking.isFollowed(Platform.ADN)) windows.firstNotNullOfOrNull { window -> window.root?.takeIf { Platform.of(it.packageName) == Platform.ADN } } else null

    private fun read(root: AccessibilityNodeInfo, platform: Platform): List<ScreenNode> {
        val nodes = ArrayList<ScreenNode>()
        collect(root, nodes, 0)
        if (nodes.isNotEmpty()) container.tracking.onScreen(platform, nodes)
        if (platform == Platform.PRIME) {
            val bar = nodes.any { "Il reste" in it.description.orEmpty() }
            val clock = nodes.any { it.text?.trim()?.startsWith("- ") == true }
            val controls = nodes.any { it.description == "Lecture/Pause" }
            container.journal.log(PRIME_SCREEN, "Prime Video · écran : commandes ${if (controls) "lues" else "absentes"}, barre ${if (bar) "lue" else "absente"}, temps ${if (clock) "lu" else "absent"}")
        }
        return nodes
    }

    private fun collect(node: AccessibilityNodeInfo, into: MutableList<ScreenNode>, depth: Int) {
        if (into.size >= MAX_NODES || depth > MAX_DEPTH) return
        // Jamais un champ de saisie
        if (node.isVisibleToUser && !node.isPassword && !node.isEditable) {
            val text = node.text?.toString()
            val description = node.contentDescription?.toString()
            if (text != null || description != null) into.add(ScreenNode(text, description, node.viewIdResourceName?.substringAfter(":id/")))
        }
        for (i in 0 until node.childCount) node.getChild(i)?.let { collect(it, into, depth + 1) }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(reading)
        super.onDestroy()
    }
}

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
import app.synckai.android.core.detection.needsPolling

private const val READ_DELAY_MS = 400L
private const val POLL_DELAY_MS = 5_000L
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
        // Android ressert sinon des éléments périmés : la barre de Prime Video, ajoutée après le titre, restait absente
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) clearCache()
        val root = rootInActiveWindow ?: return
        val platform = Platform.of(root.packageName)?.takeIf(container.tracking::isFollowed) ?: return
        val nodes = ArrayList<ScreenNode>()
        collect(root, nodes, 0)
        if (nodes.isNotEmpty()) container.tracking.onScreen(platform, nodes)
        handler.removeCallbacks(reading)
        if (needsPolling(platform, nodes)) handler.postDelayed(reading, POLL_DELAY_MS)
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

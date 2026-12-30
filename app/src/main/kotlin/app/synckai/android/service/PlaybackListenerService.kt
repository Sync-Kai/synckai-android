package app.synckai.android.service

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import app.synckai.android.container
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import kotlinx.coroutines.launch

private val ACTIVE = setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_PAUSED, PlaybackState.STATE_BUFFERING)

/** Suit les sessions de lecture des plateformes. Ne lit aucune notification : Android lie l'accès aux sessions à cette autorisation. */
class PlaybackListenerService : NotificationListenerService() {
    private val callbacks = HashMap<MediaController, MediaController.Callback>()
    private val active = HashSet<Platform>()
    private var manager: MediaSessionManager? = null
    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { follow(it.orEmpty()) }

    override fun onListenerConnected() {
        val self = ComponentName(this, PlaybackListenerService::class.java)
        val sessions = getSystemService(MediaSessionManager::class.java) ?: return
        manager?.removeOnActiveSessionsChangedListener(sessionsChanged)
        manager = sessions
        sessions.addOnActiveSessionsChangedListener(sessionsChanged, self)
        container.journal.log("lecture", "Suivi de la lecture actif")
        // Une lecture signalée avant que les réglages soient lus serait ignorée
        container.scope.launch {
            container.tracking.ready()
            if (manager === sessions) follow(sessions.getActiveSessions(self))
        }
    }

    override fun onListenerDisconnected() {
        stop()
        // Android peut couper le lien sans retirer l'autorisation
        if (Permissions.read(this).playback) requestRebind(ComponentName(this, PlaybackListenerService::class.java))
    }

    override fun onDestroy() {
        stop()
        super.onDestroy()
    }

    private fun stop() {
        manager?.removeOnActiveSessionsChangedListener(sessionsChanged)
        manager = null
        follow(emptyList())
    }

    private fun follow(controllers: List<MediaController>) {
        callbacks.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
        callbacks.clear()
        for (controller in controllers) {
            val platform = Platform.of(controller.packageName) ?: continue
            val callback = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) = report(platform)
                override fun onQueueChanged(queue: List<MediaSession.QueueItem>?) = report(platform)
                override fun onPlaybackStateChanged(state: PlaybackState?) = report(platform)
            }
            controller.registerCallback(callback)
            callbacks[controller] = callback
        }
        Platform.entries.forEach(::report)
    }

    private fun report(platform: Platform) {
        // Netflix et Prime Video gardent des sessions vides à côté de la vraie
        val playback = callbacks.keys.filter { it.packageName == platform.packageName }.mapNotNull(::read)
            .let { all -> all.firstOrNull { it.playing && it.title != null } ?: all.firstOrNull { it.title != null } ?: all.firstOrNull { it.playing } ?: all.firstOrNull() }
        if (playback != null) {
            active.add(platform)
            container.tracking.onPlayback(platform, playback)
        } else if (active.remove(platform)) {
            container.tracking.onStopped(platform)
        }
    }

    private fun read(controller: MediaController): Playback? {
        val state = controller.playbackState?.takeIf { it.state in ACTIVE } ?: return null
        val metadata = controller.metadata
        // Épisode téléchargé de Crunchyroll : le nom des champs seulement, jamais leur contenu
        if (metadata != null && metadata.getText(MediaMetadata.METADATA_KEY_TITLE) == null) {
            container.journal.log("${controller.packageName} sans titre", "Session sans titre · champs : ${metadata.keySet().sorted().joinToString(", ")}")
        }
        return Playback(
            title = metadata?.getText(MediaMetadata.METADATA_KEY_TITLE)?.toString(),
            subtitle = metadata?.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.toString(),
            playing = state.state == PlaybackState.STATE_PLAYING,
            nextTitle = nextInQueue(controller, metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)),
            positionMs = state.position.takeIf { it >= 0 && state.lastPositionUpdateTime > 0 },
            positionAt = state.lastPositionUpdateTime,
            speed = state.playbackSpeed.takeIf { it > 0 } ?: 1f,
            durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 },
        )
    }

    /** Titre qui suit l'épisode en cours dans la file, repéré par son identifiant d'épisode. */
    private fun nextInQueue(controller: MediaController, mediaId: String?): String? {
        val items = controller.queue?.map { it.description } ?: return null
        val at = items.indexOfFirst { mediaId != null && it.mediaId == mediaId }
        return if (at < 0) null else items.getOrNull(at + 1)?.title?.toString()
    }
}

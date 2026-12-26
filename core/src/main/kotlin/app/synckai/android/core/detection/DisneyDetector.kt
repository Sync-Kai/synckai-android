package app.synckai.android.core.detection

import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.parseEpisodeLabel

/** Disney+ : la session dit tout, l'écran n'est pas lu. */
class DisneyDetector : PlatformDetector {
    override fun onScreen(nodes: List<ScreenNode>, now: Long) = Unit

    override fun onPlayback(playback: Playback, now: Long): Verdict {
        val episode = parseEpisodeLabel(playback.subtitle)
        val series = playback.title
        return if (series != null && episode != null) Verdict.Sure(series, episode, Reason.SESSION)
        else Verdict.Unknown(episode, if (series == null) Reason.EMPTY_SESSION else Reason.NO_SERIES)
    }
}

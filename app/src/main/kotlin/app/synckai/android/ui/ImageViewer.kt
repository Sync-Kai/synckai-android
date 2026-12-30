package app.synckai.android.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.synckai.android.R
import app.synckai.android.data.HIDDEN_IMAGE
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

private const val DOUBLE_TAP = 3f
private const val MAX_ZOOM = 6f

/** Image qui s'ouvre en grand quand on la touche. Sans adresse, `content` reste décoratif. */
@Composable
fun Enlargeable(address: String?, @StringRes label: Int, title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val url = address.takeIf { it != HIDDEN_IMAGE }
    var open by rememberSaveable { mutableStateOf(false) }
    val spoken = stringResource(label, title)
    Box(if (url == null) modifier else modifier.clickable(role = Role.Button) { open = true }.semantics { contentDescription = spoken }) { content() }
    if (open && url != null) ImageViewer(url, title) { open = false }
}

/** Image entière sur tout l'écran : deux doigts ou un double appui la grossissent, un appui la ferme. */
@Composable
private fun ImageViewer(url: String, title: String, onClose: () -> Unit) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    PageBars()
    var zoom by remember { mutableStateOf(Zoom()) }
    var image by remember { mutableStateOf(Size.Zero) }
    var failed by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { zoom = if (zoom.scale > 1f) Zoom() else zoom.by(DOUBLE_TAP, it - size.toSize().center, Offset.Zero, image, size.toSize()) },
                    // Grossie, l'image ne se ferme pas sur un appui égaré
                    onTap = { if (zoom.scale == 1f) onClose() },
                )
            }
            .pointerInput(Unit) { detectTransformGestures { at, pan, factor, _ -> zoom = zoom.by(factor, at - size.toSize().center, pan, image, size.toSize()) } },
        Alignment.Center,
    ) {
        AsyncImage(
            // À sa taille d'origine, pour rester nette une fois grossie
            ImageRequest.Builder(LocalContext.current).data(url).size(coil3.size.Size.ORIGINAL).build(),
            title,
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom.scale
                scaleY = zoom.scale
                translationX = zoom.offset.x
                translationY = zoom.offset.y
            },
            onSuccess = { image = it.painter.intrinsicSize },
            onError = { failed = true },
            contentScale = ContentScale.Fit,
        )
        if (failed) Hint(stringResource(R.string.image_failed)) else if (image == Size.Zero) BlinkingKai(KaiFace.BUSY, Modifier.size(96.dp))
        Box(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)) {
            RowButton(R.drawable.ic_close, stringResource(R.string.page_close), true, 48.dp, onClick = onClose)
        }
    }
}

/** Grossissement d'une image, et son décalage depuis le centre de l'écran. */
internal data class Zoom(val scale: Float = 1f, val offset: Offset = Offset.Zero) {
    /** Grossit de `factor` autour du point `at`, mesuré depuis le centre, et glisse de `pan`, sans que le bord de `image` entre dans l'écran `room`. */
    fun by(factor: Float, at: Offset, pan: Offset, image: Size, room: Size): Zoom {
        if (image.isEmpty()) return this
        val next = (scale * factor).coerceIn(1f, MAX_ZOOM)
        val moved = at + pan - (at - offset) * (next / scale)
        val shown = image * (minOf(room.width / image.width, room.height / image.height) * next)
        val x = ((shown.width - room.width) / 2).coerceAtLeast(0f)
        val y = ((shown.height - room.height) / 2).coerceAtLeast(0f)
        return Zoom(next, Offset(moved.x.coerceIn(-x, x), moved.y.coerceIn(-y, y)))
    }
}

package ing.fuyaoskyrocket.photoinfo.ui.components

import android.graphics.Bitmap
import ing.fuyaoskyrocket.ui.FuyaoNavigationBackdrop
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.photoinfo.domain.render.BoxBlur
import kotlin.math.max
import kotlin.math.roundToInt

// Only the editor-owned original survives a tab change. The sample is never
// saved, passed to export, or shared across sessions. Only its SDR copy is drawn.
internal class EditorAmbient(val source: Bitmap, val sample: State<Bitmap?>)
internal val LocalEditorAmbient = compositionLocalOf<EditorAmbient?> { null }

@Composable
internal fun rememberEditorAmbient(source: Bitmap?): EditorAmbient? {
    if (source == null) return null
    return key(source) {
        val sample = produceState<Bitmap?>(null) {
            value = withContext(Dispatchers.Default) { ambientCopy(source) }
        }
        remember(source, sample) { EditorAmbient(source, sample) }
    }
}

private fun ambientCopy(bitmap: Bitmap): Bitmap? {
    if (bitmap.isRecycled || bitmap.config == Bitmap.Config.HARDWARE) return null
    val largest = max(bitmap.width, bitmap.height)
    val limit = if (Build.VERSION.SDK_INT >= 31) 700f else 320f
    val factor = minOf(1f, limit / largest)
    val width = (bitmap.width * factor).roundToInt().coerceAtLeast(1)
    val height = (bitmap.height * factor).roundToInt().coerceAtLeast(1)
    // Keep HDR and gain maps on the photo; the ambient copy is a small SDR surface.
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { target ->
        Canvas(target).drawBitmap(bitmap, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        // Compose's blur modifier needs API 31; older devices use the existing CPU blur.
        if (Build.VERSION.SDK_INT < 31) {
            val pixels = IntArray(width * height)
            target.getPixels(pixels, 0, width, 0, 0, width, height)
            val blurred = BoxBlur.blur(pixels, width, height, (max(width, height) * .05f).roundToInt().coerceAtLeast(1))
            target.setPixels(blurred, 0, width, 0, 0, width, height)
        }
    }
}

@Composable
internal fun PhotoAmbientBackdrop(bitmap: Bitmap?, featherEdges: Boolean = true, modifier: Modifier = Modifier) {
    if (bitmap == null) return
    val source = LocalEditorAmbient.current
    val scaled = if (source?.source === bitmap) source.sample.value else remember(bitmap) { ambientCopy(bitmap) }
    if (scaled == null) {
        Box(modifier.FuyaoNavigationBackdrop(priority = 0))
        return
    }
    val surface = MaterialTheme.colorScheme.surface
    Box(modifier.FuyaoNavigationBackdrop(priority = 0).clipToBounds()
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val horizontal = if (featherEdges) Brush.horizontalGradient(
                0f to Color.Transparent, .18f to Color.White, .82f to Color.White, 1f to Color.Transparent) else null
            val vertical = Brush.verticalGradient(
                0f to (if (featherEdges) Color.Transparent else Color.White),
                .16f to Color.White, .4f to Color.White, 1f to Color.Transparent)
            onDrawWithContent {
                drawContent()
                if (horizontal != null) drawRect(horizontal, blendMode = BlendMode.DstIn)
                drawRect(vertical, blendMode = BlendMode.DstIn)
            }
        }) {
        Image(scaled.asImageBitmap(), null, Modifier.fillMaxSize().blur(44.dp),
            contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(surface.copy(alpha = if (surface.luminance() < .5f) .80f else .88f)))
    }
}

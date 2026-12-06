package ing.fuyaoskyrocket.photoinfo.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class ExportSheetAnchor(val button: Rect, val window: Rect)

private fun LayoutCoordinates.screenRect(): Rect? {
    if (!isAttached || size.width <= 0 || size.height <= 0) return null
    val position = positionOnScreen()
    if (!position.x.isFinite() || !position.y.isFinite()) return null
    return Rect(position, Size(size.width.toFloat(), size.height.toFloat()))
}

internal fun LayoutCoordinates.exportSheetAnchor(): ExportSheetAnchor? {
    val button = screenRect() ?: return null
    val visible = boundsInWindow()
    if (visible.width < button.width - 1f || visible.height < button.height - 1f) return null
    return ExportSheetAnchor(button, findRootCoordinates().screenRect() ?: return null)
}

private data class SheetPlacement(val bounds: Rect, val window: Rect)

private data class ExportSheetFrame(
    val offset: Offset,
    val scale: Size,
    val nativeTop: Float,
    val progress: Float,
)

@OptIn(ExperimentalMaterial3Api::class)
internal class ExportSheetMotion(source: ExportSheetAnchor?, state: SheetState) {
    private var placement by mutableStateOf<SheetPlacement?>(null)
    private var acceptAnchor by mutableStateOf<Boolean?>(null)
    private val frame by derivedStateOf {
        val anchor = source ?: return@derivedStateOf null
        val layout = placement ?: return@derivedStateOf null
        if (acceptAnchor != true || layout.window != anchor.window) return@derivedStateOf null
        val offset = runCatching { state.requireOffset() }.getOrNull() ?: return@derivedStateOf null
        val hidden = layout.window.height
        val open = if (state.hasPartiallyExpandedState) hidden / 2f else (hidden - layout.bounds.height).coerceAtLeast(0f)
        if (hidden <= open || !offset.isFinite() || offset <= open) return@derivedStateOf null

        // A modifier can observe the sheet's parent slot or its offset placement.
        val mobileTop = layout.window.top + offset.roundToInt()
        val nativeTop = when {
            abs(layout.bounds.top - layout.window.top) <= 1f -> mobileTop - layout.bounds.top
            abs(layout.bounds.top - mobileTop) <= 1f -> 0f
            else -> return@derivedStateOf null
        }
        val progress = ((hidden - offset) / (hidden - open)).coerceIn(0f, 1f)
        val button = anchor.button
        val bounds = layout.bounds
        fun interpolate(start: Float, end: Float) = start + (end - start) * progress
        ExportSheetFrame(
            offset = Offset(
                interpolate(button.left, bounds.left) - bounds.left,
                interpolate(button.top, layout.window.top + open) - bounds.top,
            ),
            scale = Size(
                interpolate(button.width, bounds.width) / bounds.width,
                interpolate(button.height, bounds.height) / bounds.height,
            ),
            nativeTop = nativeTop,
            progress = progress,
        )
    }

    val contentAlpha: Float get() = frame?.let { ((it.progress - .5f) * 2f).coerceIn(0f, 1f) } ?: 1f

    val surface: Modifier = if (source == null) Modifier else Modifier
        .onGloballyPositioned { coordinates ->
            val bounds = coordinates.screenRect() ?: return@onGloballyPositioned
            val window = coordinates.findRootCoordinates().screenRect() ?: return@onGloballyPositioned
            placement = SheetPlacement(bounds, window)
            if (acceptAnchor == null) {
                val offset = runCatching { state.requireOffset() }.getOrNull()
                // A late or mismatched anchor must not pull an already visible sheet back to the button.
                acceptAnchor = window == source.window && offset != null &&
                    offset >= window.height - minOf(bounds.height, window.height / 2f) * .15f
            }
        }
        .drawWithContent {
            val drawing = frame
            if (drawing == null) {
                drawContent()
            } else if (drawing.progress > 0f) {
                withTransform({
                    translate(drawing.offset.x, drawing.offset.y)
                    scale(drawing.scale.width, drawing.scale.height, Offset.Zero)
                    translate(top = -drawing.nativeTop)
                }) { this@drawWithContent.drawContent() }
            }
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberExportSheetMotion(anchor: ExportSheetAnchor?, state: SheetState): ExportSheetMotion =
    remember(anchor, state) { ExportSheetMotion(anchor, state) }

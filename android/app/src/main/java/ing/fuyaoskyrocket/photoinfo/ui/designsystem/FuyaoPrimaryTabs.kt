package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.photoinfo.domain.motion.PhotoMotionTokens
import ing.fuyaoskyrocket.photoinfo.ui.theme.LocalPhotoMotionEnabled
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

internal val TabTravelEasing = CubicBezierEasing(.42f, 0f, .58f, 1f)

@Composable
fun FuyaoPrimaryTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier) {
    val motion = LocalPhotoMotionEnabled.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val transition = updateTransition(selected, label = "tab indicator")
    val start by transition.animateFloat(transitionSpec = {
        if (!motion) snap()
        else tween(PhotoMotionTokens.tabMillis - 64, if (targetState > initialState) 64 else 0, TabTravelEasing)
    }, label = "tab indicator start") { it.toFloat() }
    val end by transition.animateFloat(transitionSpec = {
        if (!motion) snap()
        else tween(PhotoMotionTokens.tabMillis - 64, if (targetState < initialState) 64 else 0, TabTravelEasing)
    }, label = "tab indicator end") { it.toFloat() }
    PrimaryTabRow(selectedTabIndex = selected, modifier = modifier,
        containerColor = Color.Transparent, divider = {}, indicator = {
            TabRowDefaults.PrimaryIndicator(
                modifier = Modifier.tabIndicatorLayout { measurable, constraints, positions ->
                    fun edge(index: Int, trailing: Boolean): Int {
                        val tab = positions[index]
                        val width = tab.contentWidth.roundToPx()
                        return tab.left.roundToPx() + (tab.width.roundToPx() - width) / 2 + if (trailing) width else 0
                    }
                    fun edgeAt(value: Float, trailing: Boolean): Float {
                        val bounded = value.coerceIn(0f, positions.lastIndex.toFloat())
                        val first = floor(bounded).toInt()
                        val last = (first + 1).coerceAtMost(positions.lastIndex)
                        return edge(first, trailing) + (edge(last, trailing) - edge(first, trailing)) * (bounded - first)
                    }
                    val width = (edge(selected, true) - edge(selected, false)).coerceAtLeast(1)
                    val indicator = measurable.measure(Constraints.fixedWidth(width))
                    layout(constraints.maxWidth, indicator.height) {
                        val leading = if (motion) start else selected.toFloat()
                        val trailing = if (motion) end else selected.toFloat()
                        val left = edgeAt(leading, false)
                        val right = edgeAt(trailing, true)
                        val x = left.roundToInt()
                        indicator.placeRelativeWithLayer(x, 0) {
                            transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 1f)
                            translationX = (left - x) * if (rtl) -1f else 1f
                            scaleX = (right - left).coerceAtLeast(1f) / width
                            scaleY = 1f - .15f * (abs(leading - trailing) * 4f).coerceAtMost(1f)
                        }
                    }
                },
                width = Dp.Unspecified,
            )
        }) {
        labels.forEachIndexed { index, label ->
            Tab(selected = selected == index, onClick = { onSelect(index) },
                text = { Text(label, textAlign = TextAlign.Center) })
        }
    }
}

@Composable
internal fun FuyaoTabPanel(selected: Int, modifier: Modifier = Modifier, content: @Composable (Int, Boolean) -> Unit) {
    val motion = LocalPhotoMotionEnabled.current
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val maxOffset = with(LocalDensity.current) { 56.dp.roundToPx() }
    AnimatedContent(selected, modifier.clipToBounds(), transitionSpec = {
        val incoming = if (motion) {
            val side = if (targetState > initialState) direction else -direction
            slideInHorizontally(tween(PhotoMotionTokens.tabMillis, easing = TabTravelEasing)) {
                side * (it / 9).coerceAtMost(maxOffset)
            } + fadeIn(tween(PhotoMotionTokens.tabMillis / 2, PhotoMotionTokens.tabMillis / 2))
        } else fadeIn(tween(PhotoMotionTokens.reducedFadeMillis))
        val outgoing = if (motion) fadeOut(tween(PhotoMotionTokens.tabMillis * 3 / 10))
            else fadeOut(tween(PhotoMotionTokens.reducedFadeMillis))
        (incoming togetherWith outgoing).using(null).apply { targetContentZIndex = 1f }
    }, label = "tab panel") { tab ->
        val active = tab == selected
        Box(Modifier.fillMaxSize().then(if (active) Modifier else Modifier.inactiveTransitionContent())) {
            content(tab, active)
        }
    }
}

internal fun Modifier.inactiveTransitionContent(): Modifier = this
    .semantics { hideFromAccessibility() }
    .focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()
    .onPreviewKeyEvent { true }
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

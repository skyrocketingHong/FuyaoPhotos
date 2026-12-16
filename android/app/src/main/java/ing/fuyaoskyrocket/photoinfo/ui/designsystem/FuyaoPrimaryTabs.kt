package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.photoinfo.domain.motion.PhotoMotionTokens
import ing.fuyaoskyrocket.photoinfo.ui.theme.LocalPhotoMotionEnabled

internal val TabTravelEasing = CubicBezierEasing(.42f, 0f, .58f, 1f)

@Composable
fun FuyaoPrimaryTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier) {
    ing.fuyaoskyrocket.ui.FuyaoTabs(labels, selected, onSelect, modifier)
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

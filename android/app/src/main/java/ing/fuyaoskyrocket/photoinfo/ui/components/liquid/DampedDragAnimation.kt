// SPDX-License-Identifier: Apache-2.0
// Adapted from Kyant0/AndroidLiquidGlass 1.0.6; see assets/licenses.
package ing.fuyaoskyrocket.photoinfo.ui.components.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalDragOrCancellation
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal class DampedDragAnimation(
    private val scope: CoroutineScope,
    initialIndex: Int,
    private val lastIndex: Int,
    private val tabWidth: Float,
    private val inset: Float,
    private val isLtr: Boolean,
    private val animationsEnabled: Boolean,
    private val selection: () -> Int,
    private val onSelect: (Int) -> Unit,
) {
    private val effectProgress = Animatable(0f)
    private val effectScaleX = Animatable(1f)
    private val effectScaleY = Animatable(1f)
    private var settleJob: Job? = null
    private var effectJob: Job? = null
    private var targetIndex = initialIndex
    private var dragging = false
    private var dragPosition = initialIndex.toFloat()
    private val direction = if (isLtr) 1f else -1f
    private val lastPosition = lastIndex.toFloat()

    var value by mutableFloatStateOf(initialIndex.toFloat())
        private set
    var velocity by mutableFloatStateOf(0f)
        private set
    val pressProgress: Float get() = effectProgress.value
    val scaleX: Float get() = effectScaleX.value
    val scaleY: Float get() = effectScaleY.value

    val modifier: Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val logicalX = if (isLtr) down.position.x else size.width - down.position.x
            val capsuleStart = inset + value * tabWidth
            if (tabWidth <= 0f || logicalX !in capsuleStart..(capsuleStart + tabWidth) ||
                down.position.y !in inset..(size.height - inset)
            ) {
                return@awaitEachGesture
            }

            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var overSlop = 0f
            val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, delta ->
                overSlop = delta
                change.consume()
            } ?: return@awaitEachGesture
            tracker.addPosition(start.uptimeMillis, start.position)

            beginDrag()
            try {
                dragBy(overSlop)
                var pointer = start.id
                while (dragging) {
                    val change = awaitHorizontalDragOrCancellation(pointer) ?: break
                    if (!dragging) break
                    if (change.id != pointer) tracker.resetTracking()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    if (change.changedToUpIgnoreConsumed()) {
                        finishDrag(tracker.calculateVelocity().x * direction / tabWidth)
                        break
                    }
                    dragBy(change.positionChange().x)
                    change.consume()
                    pointer = change.id
                }
            } finally {
                if (dragging) {
                    dragging = false
                    settleTo(selection(), 0f)
                }
            }
        }
    }

    fun select(index: Int) {
        if (index == targetIndex) return
        dragging = false
        settleTo(index, velocity, pressOnStart = true)
    }

    fun dispose() {
        dragging = false
        settleJob?.cancel()
        effectJob?.cancel()
    }

    private fun beginDrag() {
        settleJob?.cancel()
        dragging = true
        velocity = 0f
        val edge = value.coerceIn(0f, lastPosition)
        val resisted = value - edge
        // Recover the uncompressed position so a grab during rebound stays at the current frame.
        dragPosition = edge + resisted / (1f - abs(resisted) / EdgeTravel)
        animateEffects(1f, .82f)
    }

    private fun dragBy(delta: Float) {
        dragPosition += delta * direction / tabWidth
        if (animationsEnabled) {
            val edge = dragPosition.coerceIn(0f, lastPosition)
            val overshoot = dragPosition - edge
            value = edge + overshoot / (1f + abs(overshoot) / EdgeTravel)
        }
    }

    private fun finishDrag(releaseVelocity: Float) {
        dragging = false
        val limitedVelocity = if (releaseVelocity.isFinite()) {
            releaseVelocity.coerceIn(-MaxSettleVelocity, MaxSettleVelocity)
        } else 0f
        val travel = (limitedVelocity * ProjectionSeconds).coerceIn(-.5f, .5f)
        val index = (dragPosition + travel).roundToInt().coerceIn(0, lastIndex)
        settleTo(index, limitedVelocity)
        if (index != selection()) onSelect(index)
    }

    private fun settleTo(index: Int, releaseVelocity: Float, pressOnStart: Boolean = false) {
        targetIndex = index
        settleJob?.cancel()
        if (!animationsEnabled) {
            value = index.toFloat()
            return
        }
        if (pressOnStart) animateEffects(1f, 78f / 56f) else animateEffects(0f, 1f)
        settleJob = scope.launch {
            animate(
                initialValue = value,
                targetValue = index.toFloat(),
                initialVelocity = releaseVelocity,
                animationSpec = spring(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = .001f),
            ) { frame, speed ->
                value = frame.coerceIn(-MaxDisplayedOvershoot, lastPosition + MaxDisplayedOvershoot)
                velocity = speed
            }
            value = index.toFloat()
            velocity = 0f
            if (pressOnStart) animateEffects(0f, 1f)
        }
    }

    private fun animateEffects(progress: Float, scale: Float) {
        if (!animationsEnabled) return
        effectJob?.cancel()
        effectJob = scope.launch {
            launch { effectProgress.animateTo(progress, spring(1f, 1000f)) }
            launch { effectScaleX.animateTo(scale, spring(.6f, 250f)) }
            launch { effectScaleY.animateTo(scale, spring(.7f, 250f)) }
        }
    }

    private companion object {
        const val EdgeTravel = .24f
        const val MaxDisplayedOvershoot = EdgeTravel * .95f
        const val MaxSettleVelocity = 12f
        const val ProjectionSeconds = .15f
    }
}

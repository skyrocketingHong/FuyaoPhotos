package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import ing.fuyaoskyrocket.photoinfo.ui.theme.LocalPhotoMotionEnabled
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private class RowPlacement {
    var key: Any? = null
    var top = Float.NaN
    var width = 0
    var placementDeadline = 0L
    var job: Job? = null
}

internal fun Modifier.animateRowPosition(structure: Any, durationMillis: Int): Modifier = composed {
    val motion = LocalPhotoMotionEnabled.current
    val scope = rememberCoroutineScope()
    val placement = remember { RowPlacement() }
    val shift = remember { Animatable(0f) }
    onPlaced { coordinates ->
        val top = coordinates.positionInParent().y
        val width = coordinates.size.width
        val previous = placement.top
        val now = SystemClock.uptimeMillis()
        val canMove = motion && width == placement.width && top.isFinite() && previous.isFinite()
        if (!canMove) placement.placementDeadline = 0L
        else if (placement.key != structure) placement.placementDeadline = now + durationMillis
        if (canMove && now < placement.placementDeadline && previous != top) {
            placement.job?.cancel()
            placement.job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                shift.snapTo(shift.value + previous - top)
                shift.animateTo(0f, tween(durationMillis, easing = TabTravelEasing))
            }
        } else if ((!motion || width != placement.width) && shift.value != 0f) {
            placement.job?.cancel()
            placement.job = scope.launch(start = CoroutineStart.UNDISPATCHED) { shift.snapTo(0f) }
        }
        placement.key = structure
        placement.top = top
        placement.width = width
    }.graphicsLayer { translationY = if (motion) shift.value else 0f }
}

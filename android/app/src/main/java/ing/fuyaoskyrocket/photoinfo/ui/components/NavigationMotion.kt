package ing.fuyaoskyrocket.photoinfo.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.unit.IntOffset
import ing.fuyaoskyrocket.photoinfo.domain.model.PredictiveBackStyle
import ing.fuyaoskyrocket.photoinfo.domain.motion.PhotoMotionTokens
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.TabTravelEasing

/** NavHost seeks these transitions with the framework back gesture and restores them on cancellation. */
internal fun navigationEnter(style: PredictiveBackStyle, motion: Boolean, pop: Boolean = false): EnterTransition {
    if (!motion || style == PredictiveBackStyle.NONE) return EnterTransition.None
    val spec = tween<Float>(PhotoMotionTokens.containerMillis)
    return when (style) {
        PredictiveBackStyle.SYSTEM -> fadeIn(tween(PhotoMotionTokens.controlMillis))
        PredictiveBackStyle.SLIDE -> slideInHorizontally(tween(PhotoMotionTokens.containerMillis)) { if (pop) -it / 4 else it } + fadeIn(spec)
        PredictiveBackStyle.SCALE -> scaleIn(spec, initialScale = if (pop) .94f else .88f) + fadeIn(spec)
        PredictiveBackStyle.NONE -> EnterTransition.None
    }
}

internal fun navigationExit(style: PredictiveBackStyle, motion: Boolean, pop: Boolean = false): ExitTransition {
    if (!motion || style == PredictiveBackStyle.NONE) return ExitTransition.None
    val spec = tween<Float>(PhotoMotionTokens.containerMillis)
    return when (style) {
        PredictiveBackStyle.SYSTEM -> fadeOut(tween(PhotoMotionTokens.controlMillis))
        PredictiveBackStyle.SLIDE -> slideOutHorizontally(tween(PhotoMotionTokens.containerMillis)) { if (pop) it else -it / 4 } + fadeOut(spec)
        PredictiveBackStyle.SCALE -> scaleOut(spec, targetScale = if (pop) .88f else 1.04f) + fadeOut(spec)
        PredictiveBackStyle.NONE -> ExitTransition.None
    }
}

internal fun rootPageEnter(direction: Int, vertical: Boolean, motion: Boolean): EnterTransition {
    if (!motion) return fadeIn(tween(PhotoMotionTokens.reducedFadeMillis))
    return slideIn(tween(PhotoMotionTokens.tabMillis, easing = TabTravelEasing)) { size ->
        if (vertical) IntOffset(0, size.height / 12 * direction)
        else IntOffset(size.width / 12 * direction, 0)
    } + fadeIn(tween(PhotoMotionTokens.tabMillis / 2, PhotoMotionTokens.tabMillis / 2))
}

internal fun rootPageExit(motion: Boolean): ExitTransition =
    fadeOut(tween(if (motion) PhotoMotionTokens.tabMillis * 3 / 10 else PhotoMotionTokens.reducedFadeMillis))

internal val FullscreenPhotoBounds = BoundsTransform { _, _ ->
    tween(PhotoMotionTokens.fullscreenMillis, easing = CubicBezierEasing(.32f, .72f, 0f, 1f))
}

internal fun fullscreenPageEnter(sharedPhoto: Boolean): EnterTransition =
    if (sharedPhoto) {
        val duration = PhotoMotionTokens.fullscreenMillis
        fadeIn(tween(durationMillis = duration / 2, delayMillis = duration / 2))
    } else fadeIn(tween(PhotoMotionTokens.reducedFadeMillis))

internal fun fullscreenPageExit(sharedPhoto: Boolean): ExitTransition =
    fadeOut(tween(if (sharedPhoto) PhotoMotionTokens.fullscreenMillis * 3 / 10 else PhotoMotionTokens.reducedFadeMillis))

internal val LensNameBounds = BoundsTransform { _, _ ->
    tween(PhotoMotionTokens.lensNameMillis, easing = CubicBezierEasing(.32f, .72f, 0f, 1f))
}

internal fun lensNamePageEnter(): EnterTransition {
    val duration = PhotoMotionTokens.lensNameMillis
    return fadeIn(tween(durationMillis = duration / 2, delayMillis = duration / 2))
}

internal fun lensNamePageExit(): ExitTransition =
    fadeOut(tween(PhotoMotionTokens.lensNameMillis * 3 / 10))

internal fun LayoutCoordinates.isVisibleLensName(): Boolean {
    if (!isAttached || size.width == 0 || size.height == 0) return false
    val visible = boundsInWindow()
    return visible.width >= size.width - 1f && visible.height >= size.height - 1f
}

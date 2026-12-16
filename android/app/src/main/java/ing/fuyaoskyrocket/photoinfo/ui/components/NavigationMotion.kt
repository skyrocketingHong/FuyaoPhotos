package ing.fuyaoskyrocket.photoinfo.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import ing.fuyaoskyrocket.photoinfo.domain.motion.PhotoMotionTokens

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

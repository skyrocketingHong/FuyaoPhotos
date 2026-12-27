package ing.fuyaoskyrocket.photoinfo.ui.components

import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow

internal fun LayoutCoordinates.isVisibleLensName(): Boolean {
    if (!isAttached || size.width == 0 || size.height == 0) return false
    val visible = boundsInWindow()
    return visible.width >= size.width - 1f && visible.height >= size.height - 1f
}

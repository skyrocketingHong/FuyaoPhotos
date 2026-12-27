package ing.fuyaoskyrocket.photoinfo.ui.components

import ing.fuyaoskyrocket.ui.motion.motionValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.ui.LocalAppMotionEnabled

@Composable
internal fun PendingPhotoEffect(
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val motionEnabled = LocalAppMotionEnabled.current
    val light = motionValue(if (active) 1f else 0f)
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier) {
        Box(Modifier.fillMaxSize().blur(if (motionEnabled) 7.dp * light.value else 0.dp), content = content)
        if (light.value > 0f) {
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = light.value }
                    .background(Brush.radialGradient(listOf(
                        accent.copy(alpha = .12f),
                        MaterialTheme.colorScheme.surface.copy(alpha = .10f),
                        Color.Transparent,
                    ))),
            )
        }
    }
}

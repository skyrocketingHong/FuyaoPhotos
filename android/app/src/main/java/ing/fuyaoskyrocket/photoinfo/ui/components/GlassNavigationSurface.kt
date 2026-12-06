package ing.fuyaoskyrocket.photoinfo.ui.components

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import ing.fuyaoskyrocket.photoinfo.domain.model.WorkspaceSettings
import ing.fuyaoskyrocket.photoinfo.domain.motion.PhotoMotionTokens
import ing.fuyaoskyrocket.photoinfo.ui.components.liquid.LiquidBottomTab
import ing.fuyaoskyrocket.photoinfo.ui.components.liquid.LiquidBottomTabs
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.TabTravelEasing
import ing.fuyaoskyrocket.photoinfo.ui.theme.LocalPhotoMotionEnabled
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.PI

internal data class NavigationDestination(@StringRes val label: Int, @DrawableRes val icon: Int)

@Composable
internal fun FuyaoBottomNavigation(
    backdrop: Backdrop,
    settings: WorkspaceSettings,
    selectedIndex: Int,
    items: List<NavigationDestination>,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit,
) {
    val glass = settings.glassNavigation && Build.VERSION.SDK_INT >= 33 && LocalDensity.current.fontScale <= 1.4f
    if (glass) {
        Box(Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)))
            .padding(horizontal = 20.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            LiquidBottomTabs(selectedIndex, onSelect, backdrop, items.size,
                Modifier.widthIn(max = 600.dp).fillMaxWidth().selectableGroup(), settings.blurNavigation, enabled) {
                items.forEachIndexed { index, item ->
                    LiquidBottomTab(onClick = { onSelect(index) }, selected = selectedIndex == index, enabled = enabled) {
                        Icon(painterResource(item.icon), null, Modifier.size(24.dp))
                        Text(stringResource(item.label), style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center)
                    }
                }
            }
        }
    } else {
        val surface = MaterialTheme.colorScheme.surfaceContainerLow
        val blurActive = settings.blurNavigation && Build.VERSION.SDK_INT >= 31
        val material = if (blurActive) Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { RectangleShape },
            effects = { blur(24.dp.toPx()) },
            highlight = null,
            shadow = null,
            onDrawSurface = { drawRect(surface.copy(alpha = .72f)) },
        ) else Modifier.background(surface)
        FuyaoNavigationIndicator(selectedIndex, MaterialTheme.colorScheme.secondaryContainer, material) { track ->
            NavigationBar(containerColor = Color.Transparent, contentColor = contentColorFor(surface), tonalElevation = 0.dp) {
                items.forEachIndexed { index, item ->
                    NavigationBarItem(selectedIndex == index, onClick = { onSelect(index) }, enabled = enabled,
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                        icon = { Icon(painterResource(item.icon), null, Modifier.size(24.dp).then(track(index))) },
                        label = { Text(stringResource(item.label), textAlign = TextAlign.Center) })
                }
            }
        }
    }
}

@Composable
internal fun FuyaoNavigationIndicator(
    selectedIndex: Int,
    color: Color,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    content: @Composable ((Int) -> Modifier) -> Unit,
) {
    val motion = LocalPhotoMotionEnabled.current
    val centers = remember { mutableStateMapOf<Int, Offset>() }
    var origin by remember { mutableStateOf(Offset.Unspecified) }
    val position by animateFloatAsState(selectedIndex.toFloat(),
        if (motion) tween(PhotoMotionTokens.tabMillis, easing = TabTravelEasing) else snap(), label = "navigation indicator")
    Box(modifier.onGloballyPositioned { origin = it.positionInRoot() }.drawBehind {
        if (origin == Offset.Unspecified) return@drawBehind
        val current = if (motion) position else selectedIndex.toFloat()
        val first = floor(current).toInt()
        val fraction = current - first
        val target = centers[selectedIndex] ?: return@drawBehind
        val center = lerp(centers[first] ?: target, centers[first + 1] ?: target, fraction) - origin
        val stretch = sin(PI * fraction).toFloat()
        val width = 56.dp.toPx() * (1f + if (vertical) -.15f * stretch else .25f * stretch)
        val height = 32.dp.toPx() * (1f + if (vertical) .25f * stretch else -.15f * stretch)
        drawRoundRect(color, center - Offset(width / 2, height / 2), Size(width, height),
            CornerRadius(minOf(width, height) / 2))
    }) {
        content { index ->
            Modifier.onGloballyPositioned { coordinates ->
                centers[index] = coordinates.positionInRoot() + Offset(coordinates.size.width / 2f, coordinates.size.height / 2f)
            }
        }
    }
}

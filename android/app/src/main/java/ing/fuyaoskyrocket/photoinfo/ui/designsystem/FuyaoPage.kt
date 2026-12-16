package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import androidx.annotation.DrawableRes
import ing.fuyaoskyrocket.ui.AppUiTheme
import ing.fuyaoskyrocket.ui.component.FuyaoCard
import ing.fuyaoskyrocket.ui.component.FuyaoPage
import ing.fuyaoskyrocket.ui.component.FuyaoLazyPage
import ing.fuyaoskyrocket.ui.component.FuyaoText
import ing.fuyaoskyrocket.ui.FuyaoNavigationBackdrop
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun FuyaoPageIntro(description: String, @DrawableRes icon: Int,
    actionsInSeparateColumn: Boolean = false,
    actions: (@Composable ColumnScope.() -> Unit)? = null) {
    FuyaoCard(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.padding(FuyaoSpacing.cardInset)) {
            if (actions != null && actionsInSeparateColumn && maxWidth >= 640.dp && LocalDensity.current.fontScale <= 1.3f) {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.Top) {
                    PageIntroHeading(description, icon, Modifier.weight(1f))
                    Column(Modifier.width(280.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = actions)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    PageIntroHeading(description, icon)
                    if (actions != null) Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = actions)
                }
            }
        }
    }
}

@Composable
private fun PageIntroHeading(description: String, @DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        ViewfinderMark(painterResource(icon))
        FuyaoText(description, Modifier.weight(1f), style = AppUiTheme.textStyles.body, color = AppUiTheme.palette.muted)
    }
}

/** Camera-viewfinder framing for page intros: bracket corners around the page symbol. */
@Composable
private fun ViewfinderMark(icon: Painter, modifier: Modifier = Modifier) {
    val bracket = AppUiTheme.palette.muted
    Box(modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = 2.dp.toPx()
            val arm = 11.dp.toPx()
            val stroke = 2.dp.toPx()
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                drawLine(bracket, Offset(x, y), Offset(x + dx * arm, y), stroke, StrokeCap.Round)
                drawLine(bracket, Offset(x, y), Offset(x, y + dy * arm), stroke, StrokeCap.Round)
            }
            corner(inset, inset, 1f, 1f)
            corner(size.width - inset, inset, -1f, 1f)
            corner(inset, size.height - inset, 1f, -1f)
            corner(size.width - inset, size.height - inset, -1f, -1f)
        }
        Icon(icon, null, Modifier.size(20.dp), tint = AppUiTheme.palette.accent)
    }
}

@Composable
fun FuyaoPageColumn(modifier: Modifier = Modifier, topInset: Dp = LocalPaneTopInset.current,
    horizontalPadding: Dp = FuyaoSpacing.content,
    content: @Composable ColumnScope.() -> Unit) {
    val bottom = maxOf(WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(), LocalBottomNavigationInset.current)
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        FuyaoPage(Modifier.widthIn(max = FuyaoLayout.readable).FuyaoNavigationBackdrop(),
            padding = PaddingValues(start = horizontalPadding, end = horizontalPadding, top = topInset,
                bottom = bottom + FuyaoSpacing.content)) {
            Column(verticalArrangement = Arrangement.spacedBy(FuyaoSpacing.content), content = content)
        }
    }
}

@Composable
fun FuyaoPageList(modifier: Modifier = Modifier, topInset: Dp = LocalPaneTopInset.current, content: LazyListScope.() -> Unit) {
    val bottom = maxOf(WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(), LocalBottomNavigationInset.current)
    FuyaoLazyPage(modifier.FuyaoNavigationBackdrop(), padding = PaddingValues(
        start = FuyaoSpacing.content, end = FuyaoSpacing.content, top = topInset,
        bottom = bottom + FuyaoSpacing.content), content = content)
}

/**
 * Photo workspace page: the preview component stays pinned at the top and carries its own
 * backdrop, [bar] floats over the list start, and list rows scroll beneath that bar through the
 * progressive scroll edge without ever passing the photo.
 */
@Composable
fun FixedPhotoPreviewListPage(
    modifier: Modifier = Modifier,
    topInset: Dp = LocalPaneTopInset.current,
    preview: @Composable () -> Unit,
    bar: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val density = LocalDensity.current
    val bottomInset = maxOf(WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(), LocalBottomNavigationInset.current)
    var barHeight by remember { mutableIntStateOf(0) }
    val barSpacing = FuyaoSpacing.content
    val barArea = with(density) { barHeight.toDp() + barSpacing }
    val scroll = rememberLazyListState()
    Column(modifier) {
        Column(Modifier.padding(top = topInset + FuyaoSpacing.content,
            start = FuyaoSpacing.content, end = FuyaoSpacing.content)) {
            preview()
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            FuyaoLazyPage(Modifier.FuyaoNavigationBackdrop(), state = scroll,
                padding = PaddingValues(start = FuyaoSpacing.content, end = FuyaoSpacing.content,
                    top = barArea, bottom = bottomInset + FuyaoSpacing.content), content = content)
            if (bar != null) {
                Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .padding(horizontal = FuyaoSpacing.content)
                    .onSizeChanged { barHeight = it.height }) {
                    bar()
                }
            }
        }
    }
}

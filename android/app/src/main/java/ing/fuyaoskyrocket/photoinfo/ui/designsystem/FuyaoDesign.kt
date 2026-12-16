package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import ing.fuyaoskyrocket.ui.AppUiTheme
import ing.fuyaoskyrocket.ui.component.FuyaoScaffold as LibraryScaffold
import ing.fuyaoskyrocket.ui.component.FuyaoToolbarAction
import ing.fuyaoskyrocket.ui.component.FuyaoTopAppBar
import ing.fuyaoskyrocket.ui.component.FuyaoText
import ing.fuyaoskyrocket.ui.component.FuyaoIcon
import ing.fuyaoskyrocket.ui.component.FuyaoIconButton as LibraryIconButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import ing.fuyaoskyrocket.photoinfo.domain.layout.PageGeometry

object FuyaoSpacing {
    val xs=4.dp;val small=8.dp;val compact=12.dp;val content=PageGeometry.MARGIN.dp;val cardInset=PageGeometry.CARD_INSET.dp;val large=24.dp;val extraLarge=32.dp
}
object FuyaoLayout {
    val appBar=48.dp;val appBarIcon=28.dp;val readable=840.dp;val editor=1040.dp;val inspector=360.dp
}
object FuyaoMotion {
    const val resetMillis=200
    val standard=CubicBezierEasing(.2f,0f,0f,1f)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuyaoScaffold(title:String,modifier:Modifier=Modifier,onBack:(()->Unit)?=null,
    actions:(@Composable RowScope.()->Unit)?=null,snackbarHost:@Composable ()->Unit={},showTopBar:Boolean=true,
    bottomBar:@Composable ()->Unit={},additionalTopInset:Dp=0.dp,content:@Composable (PaddingValues)->Unit) {
    Box(modifier.fillMaxSize()) {
        LibraryScaffold(
            safeToRecord = showTopBar && onBack != null && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 720,
            topBar = {
                if (showTopBar) FuyaoTopAppBar(title, Modifier.padding(top = additionalTopInset), onBack, actions)
            },
            bottomBar = bottomBar,
        ) { padding ->
            // Workspace previews and their controls already own the dock clearance.
            val direction = LocalLayoutDirection.current
            content(if (showTopBar) padding else PaddingValues(
                start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction),
                top = padding.calculateTopPadding(),
                bottom = if (LocalBottomNavigationInset.current > 0.dp) 0.dp else padding.calculateBottomPadding(),
            ))
        }
        Box(Modifier.align(Alignment.BottomCenter)) { snackbarHost() }
    }
}

/** ColorPicker's compact toolbar geometry, without changing buttons in photo content. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuyaoAppBarAction(icon:Int,label:String,onClick:()->Unit,enabled:Boolean=true) {
    TooltipBox(
        positionProvider=TooltipDefaults.rememberTooltipPositionProvider(positioning=TooltipAnchorPosition.Above),
        tooltip={ PlainTooltip { Text(label) } },
        state=rememberTooltipState(),
    ) {
        FuyaoToolbarAction(ImageVector.vectorResource(icon), label, onClick, enabled = enabled)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuyaoIconButton(icon:Int,label:String,onClick:()->Unit,enabled:Boolean=true,modifier:Modifier=Modifier) {
    TooltipBox(
        positionProvider=TooltipDefaults.rememberTooltipPositionProvider(positioning=TooltipAnchorPosition.Above),
        tooltip={ PlainTooltip { Text(label) } },
        state=rememberTooltipState(),
    ) {
        LibraryIconButton(onClick, modifier.size(48.dp), enabled) {
            FuyaoIcon(ImageVector.vectorResource(icon), label, Modifier.size(24.dp))
        }
    }
}

@Composable
fun FuyaoFormPage(padding:PaddingValues,content:@Composable ColumnScope.()->Unit) {
    val direction = LocalLayoutDirection.current
    val inset = maxOf(padding.calculateBottomPadding(), LocalBottomNavigationInset.current)
    CompositionLocalProvider(LocalBottomNavigationInset provides inset) {
        FuyaoPageColumn(Modifier.fillMaxSize().padding(
            start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction))
            .consumeWindowInsets(padding).imePadding(), topInset = padding.calculateTopPadding(),
            horizontalPadding = AppUiTheme.spacing.paneOuterInset, content = content)
    }
}

@Composable
fun SectionHeading(text:String,description:String?=null,modifier:Modifier=Modifier) {
    Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        FuyaoText(text,Modifier.semantics { heading() }, color = AppUiTheme.palette.accent,
            style=AppUiTheme.textStyles.label)
        if(description!=null)FuyaoText(description,style=AppUiTheme.textStyles.metadata,color=AppUiTheme.palette.muted)
    }
}

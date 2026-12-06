package ing.fuyaoskyrocket.photoinfo.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.activity.compose.LocalActivity
import androidx.core.view.WindowCompat
import androidx.window.layout.FoldingFeature
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.photoinfo.domain.layout.PreviewViewport
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.*
import ing.fuyaoskyrocket.photoinfo.platform.MotionClipSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import ing.fuyaoskyrocket.photoinfo.presentation.PhotoFailureMessages
import ing.fuyaoskyrocket.photoinfo.presentation.PhotoOperation
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PhotoPreview(bitmap:Bitmap?,modifier:Modifier=Modifier,showsBackdrop:Boolean=true,original:Boolean=false,
    photoModifier: Modifier = Modifier) {
    Box(modifier,contentAlignment=Alignment.Center) {
        if (showsBackdrop) PhotoAmbientBackdrop(bitmap, modifier=Modifier.matchParentSize())
        bitmap?.let {
            FittedPreviewImage(
                it,
                stringResource(if (original) R.string.original_preview else R.string.preview_content),
                photoModifier,
            )
        }
    }
}

@Composable
private fun FittedPreviewImage(bitmap: Bitmap, description: String, photoModifier: Modifier) {
    Layout(
        content = { Image(bitmap.asImageBitmap(), description, photoModifier, contentScale = ContentScale.FillBounds) },
        modifier = Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val viewport = IntSize(
            if (constraints.hasBoundedWidth) constraints.maxWidth else bitmap.width,
            if (constraints.hasBoundedHeight) constraints.maxHeight else bitmap.height,
        )
        val fitted = PreviewViewport.fittedSize(bitmap.width, bitmap.height, viewport.width, viewport.height)
        val photo = measurables.single().measure(Constraints.fixed(fitted.width, fitted.height))
        layout(viewport.width, viewport.height) {
            val origin = Alignment.Center.align(IntSize(fitted.width, fitted.height), viewport, layoutDirection)
            photo.place(origin.x, origin.y)
        }
    }
}

@Composable
fun FullScreenPreview(bitmap:Bitmap,photoId:String,loadFullResolution:suspend ()->Bitmap,motion:MotionClipSource?,
    showHdr:Boolean,hdrEnabled:Boolean,hdrAvailable:Boolean,onHdr:()->Unit,
    fold: FoldingFeature?,
    active: Boolean,
    publishFullResolution: Boolean,
    onFitChanged: (Boolean) -> Unit,
    photoTransition: @Composable (Boolean) -> Modifier,
    onDismiss:()->Unit) {
    var playing by remember(photoId) { mutableStateOf(false) }
    var playbackError by remember(photoId) { mutableStateOf(false) }
    val context=LocalContext.current
    val currentLoader by rememberUpdatedState(loadFullResolution)
    val closeFocus = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    var detail by remember(photoId,bitmap) { mutableStateOf<Bitmap?>(null) }
    var detailPublished by remember(photoId,bitmap) { mutableStateOf(false) }
    var loading by remember(photoId,bitmap) { mutableStateOf(true) }
    var failure by remember(photoId,bitmap) { mutableStateOf<String?>(null) }
    var retry by remember(photoId,bitmap) { mutableIntStateOf(0) }
    LaunchedEffect(photoId,bitmap,retry) {
        var pending:Bitmap?=null
        loading=true;failure=null
        try {
            val result=currentLoader().also { pending=it }
            currentCoroutineContext().ensureActive()
            detail=result;pending=null
        } catch(cancelled:CancellationException) { throw cancelled }
        catch(error:Exception) { failure=PhotoFailureMessages.describe(context,error,PhotoOperation.PREVIEW) }
        catch(error:OutOfMemoryError) { failure=PhotoFailureMessages.describe(context,error,PhotoOperation.PREVIEW) }
        finally { pending?.recycle();loading=false }
    }
    LaunchedEffect(publishFullResolution, detail) {
        if (publishFullResolution && detail != null) detailPublished = true
    }
    DisposableEffect(photoId, bitmap) {
        onDispose {
            if (!detailPublished) detail?.takeUnless { it === bitmap }?.recycle()
        }
    }
    LaunchedEffect(publishFullResolution) {
        if (publishFullResolution && inputMode == InputMode.Keyboard) closeFocus.requestFocus()
    }
    if(active && playbackError)AlertDialog(onDismissRequest={ playbackError=false },
        title={ Text(stringResource(R.string.motion_playback_title)) },text={ Text(stringResource(R.string.motion_playback_error)) },
        confirmButton={ TextButton(onClick={ playbackError=false }) { Text(stringResource(R.string.close)) } })
    // The published bitmap stays alive while Compose draws it; only unpublished results are recycled.
    val displayed = if (detailPublished) detail ?: bitmap else bitmap
    val currentBitmap by rememberUpdatedState(displayed)
    failure?.takeIf { active }?.let { message ->
        AlertDialog(onDismissRequest={ failure=null },
            title={ Text(stringResource(R.string.full_preview_error)) },text={ Text(message) },
            confirmButton={ TextButton(onClick={ retry++ }) { Text(stringResource(R.string.retry_preview)) } },
            dismissButton={ TextButton(onClick={ failure=null }) { Text(stringResource(R.string.keep_thumbnail_preview)) } })
    }
    var scale by remember(photoId) { mutableFloatStateOf(1f) }
    var offset by remember(photoId) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val activity = LocalActivity.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val scope=rememberCoroutineScope()
    var resetJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(photoId) { onDispose { resetJob?.cancel() } }
    fun bounded(value:Offset,zoom:Float):Offset {
        val pan=PreviewViewport.clamp(currentBitmap.width,currentBitmap.height,viewport.width,viewport.height,zoom,value.x,value.y)
        return Offset(pan.x,pan.y)
    }
    fun moveTo(target:Float) {
        resetJob?.cancel()
        val startScale=scale;val startOffset=offset
        val next=target.coerceIn(1f,8f)
        resetJob=scope.launch {
            // Compose's animation context honors the system animator-duration scale.
            animate(0f,1f,animationSpec=tween(FuyaoMotion.resetMillis,easing=FuyaoMotion.standard)) { fraction,_ ->
                scale=startScale+(next-startScale)*fraction
                offset=bounded(startOffset*(1-fraction),scale)
            }
        }
    }
    LaunchedEffect(viewport, displayed) { offset = bounded(offset, scale) }
    val window = activity?.window
    val view = LocalView.current
    val lightBars = MaterialTheme.colorScheme.surface.luminance() > .5f
    DisposableEffect(window, view, lightBars) {
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val lightStatus = controller?.isAppearanceLightStatusBars ?: false
        val lightNavigation = controller?.isAppearanceLightNavigationBars ?: false
        controller?.isAppearanceLightStatusBars = lightBars
        controller?.isAppearanceLightNavigationBars = lightBars
        onDispose {
            controller?.isAppearanceLightStatusBars = lightStatus
            controller?.isAppearanceLightNavigationBars = lightNavigation
        }
    }
    val zoomDescription = stringResource(R.string.zoom_value, (scale * 100).roundToInt())
    val fitViewport = scale == 1f && offset == Offset.Zero && !playing && fold == null
    SideEffect { onFitChanged(fitViewport) }
    val previewCanvas: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.clipToBounds().onSizeChanged { viewport=it }
            .pointerInput(photoId) {
                detectTransformGestures { centroid,pan,zoom,_ ->
                    if(playing)return@detectTransformGestures
                    resetJob?.cancel()
                    val old=scale;val next=(old*zoom).coerceIn(1f,8f)
                    val center=Offset(viewport.width/2f,viewport.height/2f)
                    val anchored=(offset-(centroid-center))*(next/old)+(centroid-center)+pan
                    scale=next;offset=bounded(anchored,next)
                }
            }.pointerInput(photoId) { detectTapGestures(onDoubleTap={ if(!playing)moveTo(1f) }) }) {
            FittedPreviewImage(displayed, stringResource(R.string.preview_content), photoTransition(fitViewport)
                .semantics { stateDescription=zoomDescription }
                .graphicsLayer { scaleX=scale;scaleY=scale;translationX=offset.x;translationY=offset.y })
            if(playing && motion!=null)MotionPhotoPreview(motion,Modifier.fillMaxSize(),
                onFinished={ playing=false },onError={ playing=false;playbackError=true })
        }
    }
    val toolbar: @Composable (Boolean) -> Unit = { wide ->
            Surface(Modifier.fillMaxWidth(),
                color=androidx.compose.ui.graphics.Color.Transparent,contentColor=MaterialTheme.colorScheme.onSurface) {
                Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top+WindowInsetsSides.Horizontal)).heightIn(min=48.dp).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically) {
                    FuyaoIconButton(R.drawable.ic_close, stringResource(R.string.close), onDismiss,
                        modifier = Modifier.focusRequester(closeFocus))
                    if (wide) Spacer(Modifier.weight(1f))
                    else Text(if(loading)stringResource(R.string.full_preview_loading) else stringResource(R.string.preview_quality,
                        zoomDescription,stringResource(if(detailPublished)R.string.original_size_preview else R.string.thumbnail_preview)),
                        Modifier.weight(1f),style=MaterialTheme.typography.labelLarge,maxLines=2)
                    if(motion!=null)PreviewMediaButton(if(playing)R.drawable.ic_stop else R.drawable.ic_motion,
                        stringResource(if(playing)R.string.stop_motion else R.string.play_motion),playing,{ playing=!playing },
                        enabled=!loading)
                    if(showHdr)PreviewMediaButton(R.drawable.ic_hdr,
                        stringResource(if(!hdrAvailable)R.string.hdr_unavailable else if(hdrEnabled)R.string.disable_hdr else R.string.enable_hdr),
                        hdrEnabled && hdrAvailable,{ playing=false;onHdr() },enabled=hdrAvailable)

                }
            }
    }
    val zoomControls: @Composable () -> Unit = {
            Surface(
                color=MaterialTheme.colorScheme.surface.copy(alpha=.92f),contentColor=MaterialTheme.colorScheme.onSurface,shape=MaterialTheme.shapes.large) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    FuyaoIconButton(R.drawable.ic_minus,stringResource(R.string.zoom_out),{ moveTo(scale/1.5f) },enabled=!playing && scale>1f)
                    FuyaoIconButton(R.drawable.ic_fit,stringResource(R.string.reset_zoom),{ moveTo(1f) },enabled=!playing)
                    FuyaoIconButton(R.drawable.ic_plus,stringResource(R.string.zoom_in),{ moveTo(scale*1.5f) },enabled=!playing && scale<8f)
                }
            }
    }
    val statusPanel: @Composable (Modifier) -> Unit = { modifier ->
        Surface(modifier, color=MaterialTheme.colorScheme.surfaceContainerLow, contentColor=MaterialTheme.colorScheme.onSurface) {
            Column(Modifier.padding(FuyaoSpacing.content),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Text(if(loading) stringResource(R.string.full_preview_loading)
                    else stringResource(R.string.preview_quality,zoomDescription,
                        stringResource(if(detailPublished)R.string.original_size_preview else R.string.thumbnail_preview)),
                    style=MaterialTheme.typography.labelLarge)
                zoomControls()
            }
        }
    }
    val phoneLayout: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            previewCanvas(Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.TopCenter)) { toolbar(false) }
            Box(Modifier.align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom+WindowInsetsSides.Horizontal))
                .padding(8.dp)) { zoomControls() }
        }
    }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(Modifier.fillMaxSize().then(if (active) Modifier else Modifier.inactiveTransitionContent())
        .background(MaterialTheme.colorScheme.surface)
        .onGloballyPositioned { bounds = it.boundsInWindow() }) {
        PhotoAmbientBackdrop(bitmap, featherEdges = false, modifier = Modifier.matchParentSize())
        val hinge = fold?.bounds
        val vertical = fold?.orientation == FoldingFeature.Orientation.VERTICAL && hinge != null &&
            hinge.left > bounds.left && hinge.right < bounds.right
        val horizontal = fold?.orientation == FoldingFeature.Orientation.HORIZONTAL && hinge != null &&
            hinge.top > bounds.top && hinge.bottom < bounds.bottom
        when {
            vertical -> {
                val foldBounds = requireNotNull(hinge)
                val left = with(density) { (foldBounds.left - bounds.left).toDp() }
                val right = with(density) { (bounds.right - foldBounds.right).toDp() }
                val gap = with(density) { foldBounds.width().toDp() }
                val photoWidth = if (direction == LayoutDirection.Ltr) left else right
                val controlsWidth = if (direction == LayoutDirection.Ltr) right else left
                if (density.fontScale <= 1.4f && photoWidth >= 280.dp && controlsWidth >= 180.dp) {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.width(photoWidth).fillMaxHeight()) {
                            previewCanvas(Modifier.fillMaxSize())
                            Box(Modifier.align(Alignment.TopCenter)) { toolbar(true) }
                        }
                        Spacer(Modifier.width(gap))
                        statusPanel(Modifier.weight(1f).fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom+WindowInsetsSides.End)))
                    }
                } else {
                    val useRight = right > left
                    phoneLayout(Modifier.fillMaxSize().absolutePadding(
                        left = if(useRight) left + gap else 0.dp,
                        right = if(useRight) 0.dp else right + gap))
                }
            }
            horizontal -> {
                val foldBounds = requireNotNull(hinge)
                val top = with(density) { (foldBounds.top - bounds.top).toDp() }
                val bottom = with(density) { (bounds.bottom - foldBounds.bottom).toDp() }
                val gap = with(density) { foldBounds.height().toDp() }
                if (top >= 320.dp && bottom >= 200.dp) Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().height(top)) {
                        previewCanvas(Modifier.fillMaxSize())
                        Box(Modifier.align(Alignment.TopCenter)) { toolbar(false) }
                    }
                    Spacer(Modifier.height(gap))
                    statusPanel(Modifier.fillMaxWidth().weight(1f)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom+WindowInsetsSides.Horizontal)))
                } else {
                    val useBottom = bottom > top
                    phoneLayout(Modifier.fillMaxSize().absolutePadding(
                        top = if(useBottom) top + gap else 0.dp,
                        bottom = if(useBottom) 0.dp else bottom + gap))
                }
            }
            maxWidth >= 840.dp && density.fontScale <= 1.4f -> Column(Modifier.fillMaxSize()) {
                toolbar(true)
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    previewCanvas(Modifier.weight(1f).fillMaxHeight())
                    statusPanel(Modifier.width(200.dp).fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom+WindowInsetsSides.End)))
                }
            }
            else -> phoneLayout(Modifier.fillMaxSize())
        }
    }
}

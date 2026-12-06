package ing.fuyaoskyrocket.photoinfo.ui

import android.Manifest
import android.net.Uri
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import android.content.Intent
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import ing.fuyaoskyrocket.photoinfo.ui.theme.LocalPhotoMotionEnabled
import ing.fuyaoskyrocket.photoinfo.ui.components.FuyaoBottomNavigation
import ing.fuyaoskyrocket.photoinfo.ui.components.FuyaoNavigationIndicator
import ing.fuyaoskyrocket.photoinfo.ui.components.NavigationDestination
import ing.fuyaoskyrocket.photoinfo.ui.components.NavigationBackdrop
import ing.fuyaoskyrocket.photoinfo.ui.components.LocalNavigationBackdrop
import ing.fuyaoskyrocket.photoinfo.ui.components.rememberNavigationBackdrop
import ing.fuyaoskyrocket.photoinfo.ui.components.navigationEnter
import ing.fuyaoskyrocket.photoinfo.ui.components.navigationExit
import ing.fuyaoskyrocket.photoinfo.ui.components.rootPageEnter
import ing.fuyaoskyrocket.photoinfo.ui.components.rootPageExit
import ing.fuyaoskyrocket.photoinfo.ui.components.FullscreenPhotoBounds
import ing.fuyaoskyrocket.photoinfo.ui.components.fullscreenPageEnter
import ing.fuyaoskyrocket.photoinfo.ui.components.fullscreenPageExit
import ing.fuyaoskyrocket.photoinfo.ui.components.ExportSheetAnchor
import ing.fuyaoskyrocket.photoinfo.ui.components.exportSheetAnchor
import ing.fuyaoskyrocket.photoinfo.ui.components.rememberExportSheetMotion
import ing.fuyaoskyrocket.photoinfo.ui.components.LensNameBounds
import ing.fuyaoskyrocket.photoinfo.ui.components.lensNamePageEnter
import ing.fuyaoskyrocket.photoinfo.ui.components.lensNamePageExit
import ing.fuyaoskyrocket.photoinfo.ui.components.PhotoDissolveHost
import ing.fuyaoskyrocket.photoinfo.ui.components.rememberPhotoDissolveController
import ing.fuyaoskyrocket.photoinfo.ui.components.PhotoReassemblyTarget
import ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature
import ing.fuyaoskyrocket.photoinfo.domain.model.WorkspaceSettings
import androidx.compose.ui.platform.LocalFocusManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ing.fuyaoskyrocket.photoinfo.ui.components.SystemBackObserver
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import ing.fuyaoskyrocket.photoinfo.platform.PhotoIntents
import ing.fuyaoskyrocket.photoinfo.ui.components.ExportNotice
import ing.fuyaoskyrocket.photoinfo.ui.components.ExportNoticeVisuals
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.DialogProperties
import ing.fuyaoskyrocket.photoinfo.domain.session.PhotoEditSnapshot
import ing.fuyaoskyrocket.photoinfo.ui.components.rememberConfirmedBack
import kotlin.math.roundToInt
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.*
import ing.fuyaoskyrocket.photoinfo.ui.components.EditorWorkspace
import ing.fuyaoskyrocket.photoinfo.ui.components.PhotoWorkspaceCanvas
import ing.fuyaoskyrocket.photoinfo.ui.components.EditorPreviewPane
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import ing.fuyaoskyrocket.photoinfo.platform.PreviewDynamicRange
import ing.fuyaoskyrocket.photoinfo.platform.hasHdrPreviewContent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.photoinfo.data.export.PhotoExporter
import ing.fuyaoskyrocket.photoinfo.domain.model.ExportOptions
import ing.fuyaoskyrocket.photoinfo.ui.components.ExportOptionsControls
import ing.fuyaoskyrocket.photoinfo.ui.components.ExportOptionsSaver
import ing.fuyaoskyrocket.photoinfo.ui.components.ExportRowStructure
import ing.fuyaoskyrocket.photoinfo.ui.components.animateExportRow
import ing.fuyaoskyrocket.photoinfo.domain.model.ExportFormat
import ing.fuyaoskyrocket.photoinfo.presentation.EditorViewModel
import ing.fuyaoskyrocket.photoinfo.presentation.MetadataViewModel
import ing.fuyaoskyrocket.photoinfo.presentation.originalPhoto
import ing.fuyaoskyrocket.photoinfo.ui.components.OriginalPreviewState
import ing.fuyaoskyrocket.photoinfo.ui.components.OriginalPreviewMode
import ing.fuyaoskyrocket.photoinfo.ui.components.EditorControls
import ing.fuyaoskyrocket.photoinfo.ui.components.exportBlockingNotice
import ing.fuyaoskyrocket.photoinfo.ui.components.FullScreenPreview
import ing.fuyaoskyrocket.photoinfo.ui.map.PhotoMapScreen

private enum class PhotoPage { MAP, EDITOR, METADATA, COLORS, SETTINGS, LENSES, LENS_EDIT, PREVIEW }

private data class FullscreenOrigin(val photoId: String, val original: Boolean, val windowSize: IntSize)
private data class LensNameOrigin(val profileId: String, val windowSize: IntSize)

private fun isFullscreenNavigation(from: String?, to: String?): Boolean =
    (from == PhotoPage.EDITOR.name && to == PhotoPage.PREVIEW.name) ||
        (from == PhotoPage.PREVIEW.name && to == PhotoPage.EDITOR.name)

private fun isLensEditNavigation(from: String?, to: String?): Boolean =
    (from == PhotoPage.LENSES.name && to == PhotoPage.LENS_EDIT.name) ||
        (from == PhotoPage.LENS_EDIT.name && to == PhotoPage.LENSES.name)

private data class PhotoTab(val page: PhotoPage, @StringRes val label: Int, @DrawableRes val icon: Int)
private val topLevelTabs = listOf(
    PhotoTab(PhotoPage.MAP, R.string.photo_map_title, R.drawable.ic_map),
    PhotoTab(PhotoPage.EDITOR, R.string.photo_cards_title, R.drawable.ic_photo_add),
    PhotoTab(PhotoPage.METADATA, R.string.photo_metadata_title, R.drawable.ic_info),
    PhotoTab(PhotoPage.COLORS, R.string.colors_title, R.drawable.cp_ic_colorize),
    PhotoTab(PhotoPage.SETTINGS, R.string.settings, R.drawable.ic_settings),
)
private val topLevelPages = topLevelTabs.map(PhotoTab::page)
private val topLevelRoutes = topLevelPages.map(PhotoPage::name)
private val navigationDestinations = topLevelTabs.map { NavigationDestination(it.label, it.icon) }

@Composable
private fun PhotoBottomBar(selected: PhotoPage, enabled: Boolean, backdrop: NavigationBackdrop, settings: WorkspaceSettings,
    onSelect: (PhotoPage) -> Unit) {
    FuyaoBottomNavigation(backdrop, settings, topLevelTabs.indexOfFirst { it.page == selected }.coerceAtLeast(0),
        navigationDestinations, enabled) { topLevelTabs.getOrNull(it)?.let { tab -> onSelect(tab.page) } }
}

@Composable
private fun PhotoSideRail(selected: PhotoPage, enabled: Boolean, modifier: Modifier = Modifier, onSelect: (PhotoPage) -> Unit) {
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    FuyaoNavigationIndicator(topLevelPages.indexOf(selected).coerceAtLeast(0), MaterialTheme.colorScheme.primary,
        modifier.background(surface), vertical = true) { track ->
        NavigationRail(containerColor = Color.Transparent, contentColor = contentColorFor(surface)) {
            topLevelTabs.forEachIndexed { index, tab ->
                NavigationRailItem(
                    selected = selected == tab.page,
                    onClick = { onSelect(tab.page) },
                    enabled = enabled,
                    icon = { Icon(painterResource(tab.icon), contentDescription = null, Modifier.size(24.dp).then(track(index))) },
                    label = { Text(stringResource(tab.label), textAlign = TextAlign.Center) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(vm: EditorViewModel = viewModel(), onExit: () -> Unit = {}) {
    val state = vm.state
    val motion = LocalPhotoMotionEnabled.current
    val metadata: MetadataViewModel = viewModel()
    val metadataState = metadata.state
    val metadataEdits: ing.fuyaoskyrocket.photoinfo.presentation.MetadataEditViewModel = viewModel()
    val cardChanges = state.hasChanges || state.photos.any { metadataEdits.hasChanges(it.id) }
    val colors: ing.fuyaoskyrocket.photoinfo.presentation.ColorPhotosViewModel = viewModel()
    val colorState = colors.state
    val dust = rememberPhotoDissolveController()
    val departureEffects = vm.photoDepartureEffects
    DisposableEffect(departureEffects, dust) {
        val receiverOwner = Any()
        departureEffects.bind(receiverOwner, dust::dissolve)
        onDispose { departureEffects.unbind(receiverOwner) }
    }
    SideEffect {
        metadataEdits.setSourceAccessPolicy { id, path ->
            when (vm.state.settings.workspace.owner(PhotoFeature.METADATA)) {
                PhotoFeature.CARDS -> vm.state.let { current ->
                    !current.busy && current.photos.getOrNull(current.photoIndex)?.let {
                        it.id == id && it.path == path
                    } == true
                }
                PhotoFeature.METADATA -> metadata.state.let { current ->
                    !current.busy && current.current?.let { it.id == id && it.file.absolutePath == path } == true
                }
                PhotoFeature.COLORS -> colors.state.let { current ->
                    !current.busy && current.current?.let { it.id == id && it.file.absolutePath == path } == true
                }
            }
        }
    }
    val backdrop = rememberNavigationBackdrop(state.settings.workspace.blurNavigation || state.settings.workspace.glassNavigation)
    val focus = LocalFocusManager.current
    var closingFeature by remember { mutableStateOf<PhotoFeature?>(null) }
    fun photosFor(owner: PhotoFeature) = when (owner) {
        PhotoFeature.CARDS -> vm.state.photos
        PhotoFeature.METADATA -> metadata.state.photos
        PhotoFeature.COLORS -> colors.state.photos
    }
    fun dissolveID(feature: PhotoFeature) = when (feature) {
        PhotoFeature.CARDS -> "cards-photo"
        PhotoFeature.METADATA -> "metadata-photo"
        PhotoFeature.COLORS -> "colors-photo"
    }
    fun closePhotos(feature: PhotoFeature) {
        if (metadataEdits.busy || vm.state.exporting) return
        val owner = vm.state.settings.workspace.owner(feature)
        val ids = photosFor(owner).map { it.id }.toSet()
        dust.reassemble(dissolveID(feature))
        focus.clearFocus(force = true)
        metadataEdits.discard(ids)
        when (owner) {
            PhotoFeature.CARDS -> vm.closeSession(showProgress = false) { }
            PhotoFeature.METADATA -> metadata.closeSession()
            PhotoFeature.COLORS -> colors.closeSession()
        }
    }
    fun requestClose(feature: PhotoFeature) {
        if (metadataEdits.busy || vm.state.exporting) return
        val owner = vm.state.settings.workspace.owner(feature)
        if ((owner == PhotoFeature.CARDS && vm.state.hasChanges) || photosFor(owner).any { metadataEdits.hasChanges(it.id) }) closingFeature = feature
        else closePhotos(feature)
    }
    fun importCards(uris: List<Uri>, sourceID: String = "cards-photo") {
        dust.clear()
        val previous = vm.state.photos.map { it.id }.toSet()
        vm.importPhotos(uris) { departureEffects.dispatch(sourceID); metadataEdits.discard(previous) }
    }
    val startupPage = rememberSaveable { state.settings.workspace.startPage.name }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showExport by rememberSaveable { mutableStateOf(false) }
    var showExportBlocked by rememberSaveable { mutableStateOf(false) }
    var saveButtonCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var saveSheetAnchor by remember { mutableStateOf<ExportSheetAnchor?>(null) }
    var saveSheetGeneration by remember { mutableIntStateOf(0) }
    fun dismissExportSheet() {
        showExport = false
        saveSheetAnchor = null
    }
    val activePhotoId = state.photos.getOrNull(state.photoIndex)?.id
    var editingPhotoText by remember(activePhotoId) { mutableStateOf(false) }
    var original by rememberSaveable { mutableStateOf(false) }
    var hdrEnabled by rememberSaveable { mutableStateOf(true) }
    val hasHdrContent=state.original.hasHdrPreviewContent()
    val hdrAvailable=hasHdrContent && LocalView.current.display?.hdrCapabilities?.supportedHdrTypes?.isNotEmpty()==true
    var showPhotoMenu by remember { mutableStateOf(false) }
    val navigation = rememberNavController()
    val currentEntry by navigation.currentBackStackEntryAsState()
    var fullscreenOrigin by remember { mutableStateOf<FullscreenOrigin?>(null) }
    var fullscreenFit by remember { mutableStateOf(true) }
    val fullscreenFocus = remember { FocusRequester() }
    var restoreFullscreenFocus by remember { mutableStateOf(false) }
    val inputMode = LocalInputModeManager.current.inputMode
    var requestedTab by remember { mutableStateOf<PhotoPage?>(null) }
    fun atPage(page: PhotoPage) = navigation.currentBackStackEntry?.let {
        it.destination.route == page.name && it.lifecycle.currentState == Lifecycle.State.RESUMED
    } == true
    fun openPage(from: PhotoPage, to: PhotoPage) {
        if (atPage(from)) {
            dust.clear()
            navigation.navigate(to.name) { launchSingleTop = true }
        }
    }
    fun returnFrom(page: PhotoPage) { if (atPage(page)) { dust.clear(); navigation.popBackStack() } }
    fun openFullscreen(origin: FullscreenOrigin?) {
        val entry = navigation.currentBackStackEntry ?: return
        if (entry.destination.route == PhotoPage.EDITOR.name && entry.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            fullscreenOrigin = origin
            fullscreenFit = true
            dust.clear()
            navigation.navigate(PhotoPage.PREVIEW.name) { launchSingleTop = true }
        }
    }
    fun returnFromFullscreen() {
        val entry = navigation.currentBackStackEntry ?: return
        if (entry.destination.route == PhotoPage.PREVIEW.name && entry.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            dust.clear()
            navigation.popBackStack()
        }
    }
    fun navigateToTab(page: PhotoPage) {
        dust.clear()
        val leavingSettings = currentEntry?.destination?.route == PhotoPage.SETTINGS.name
        navigation.navigate(page.name) {
            popUpTo(navigation.graph.startDestinationId) { saveState = !leavingSettings }
            launchSingleTop = true
            restoreState = page != PhotoPage.SETTINGS
        }
    }
    fun selectTab(page: PhotoPage) {
        if (page in topLevelPages) {
            if (navigation.currentBackStackEntry?.destination?.route != page.name) dust.clear()
            requestedTab = page
        }
    }
    LaunchedEffect(requestedTab, currentEntry) {
        val target = requestedTab ?: return@LaunchedEffect
        val entry = currentEntry ?: return@LaunchedEffect
        val interactiveState = if (entry.destination.route in topLevelRoutes) Lifecycle.State.STARTED else Lifecycle.State.RESUMED
        entry.lifecycle.currentStateFlow.first { it.isAtLeast(interactiveState) }
        if (requestedTab != target || navigation.currentBackStackEntry != entry) return@LaunchedEffect
        requestedTab = null
        if (entry.destination.route == target.name) return@LaunchedEffect
        navigateToTab(target)
    }
    var editingLens by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var editedLens by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var lensNameOrigin by remember { mutableStateOf<LensNameOrigin?>(null) }
    var pendingPhotos by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val photoPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendingPhotos?.let { values -> pendingPhotos = null; importCards(values.map(Uri::parse)) }
    }
    val importConfirmedPhotos: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            dust.clear()
            navigation.popBackStack(PhotoPage.EDITOR.name, false)
            if (Build.VERSION.SDK_INT >= 29 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                pendingPhotos = ArrayList(uris.map(Uri::toString))
                photoPermission.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
            } else importCards(uris)
        }
    }
    var replacementPhotos by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val importSelectedPhotos: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty() && !vm.state.busy && !metadataEdits.busy) {
            dust.clear()
            if (vm.state.hasChanges || vm.state.photos.any { metadataEdits.hasChanges(it.id) }) replacementPhotos = uris.map(Uri::toString)
            else importConfirmedPhotos(uris)
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), importSelectedPhotos)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(PhotoEditSnapshot.MAX_PHOTOS), importSelectedPhotos)
    fun launchCardsGallery() {
        dust.clear()
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    fun launchCardsFiles() {
        dust.clear()
        filePicker.launch(arrayOf("image/*", ing.fuyaoskyrocket.photoinfo.domain.media.FuyaoPhotosPackage.MIME, "application/octet-stream"))
    }
    var metadataPendingPhotos by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var metadataReplacement by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var metadataImportSharesCards by rememberSaveable { mutableStateOf(false) }
    var importFeature by rememberSaveable { mutableStateOf(ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.METADATA) }
    var importOwner by rememberSaveable { mutableStateOf(ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.METADATA) }
    fun importMetadataPhotos(uris: List<Uri>) {
        dust.clear()
        val sourceID = dissolveID(importFeature)
        val previous = photosFor(importOwner).map { it.id }.toSet()
        val replacing = { departureEffects.dispatch(sourceID); metadataEdits.discard(previous) }
        when (importOwner) {
            PhotoFeature.CARDS -> vm.importPhotos(uris, replacing)
            PhotoFeature.METADATA -> metadata.importPhotos(uris, replacing)
            PhotoFeature.COLORS -> colors.importPhotos(uris, replacing)
        }
    }
    val metadataPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        metadataPendingPhotos?.let { values ->
            metadataPendingPhotos = null
            importMetadataPhotos(values.map(Uri::parse))
        }
    }
    val confirmMetadataImport: (List<Uri>) -> Unit = { uris ->
        dust.clear()
        if (Build.VERSION.SDK_INT >= 29 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            metadataPendingPhotos = uris.map(Uri::toString)
            metadataPermission.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
        } else importMetadataPhotos(uris)
    }
    val selectMetadataPhotos: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            dust.clear()
            importOwner = vm.state.settings.workspace.owner(importFeature)
            metadataImportSharesCards = importOwner == ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.CARDS
            val replaced = when (importOwner) {
                ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.CARDS -> vm.state.photos
                ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.METADATA -> metadata.state.photos
                ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.COLORS -> colors.state.photos
            }
            if ((metadataImportSharesCards && vm.state.hasChanges) || replaced.any { metadataEdits.hasChanges(it.id) }) metadataReplacement = uris.map(Uri::toString)
            else confirmMetadataImport(uris)
        }
    }
    val metadataGallery = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(PhotoEditSnapshot.MAX_PHOTOS), selectMetadataPhotos)
    val metadataFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), selectMetadataPhotos)
    val captureColorPhoto = ing.fuyaoskyrocket.photoinfo.features.colors.rememberColorCamera(selectMetadataPhotos)
    fun launchMetadataGallery(feature: PhotoFeature) {
        dust.clear()
        importFeature = feature
        metadataGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    fun launchMetadataFiles(feature: PhotoFeature) {
        dust.clear()
        importFeature = feature
        metadataFiles.launch(arrayOf("image/*", ing.fuyaoskyrocket.photoinfo.domain.media.FuyaoPhotosPackage.MIME, "application/octet-stream"))
    }
    var folderFormat by rememberSaveable { mutableStateOf(ExportFormat.JPEG.name) }
    val exportFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.export(ExportFormat.valueOf(folderFormat), directory = uri)
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importFont) }
    val jpegDestination = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) {
        if (it != null) vm.export(ExportFormat.JPEG, it)
    }
    val pngDestination = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) {
        if (it != null) vm.export(ExportFormat.PNG, it)
    }
    val heicDestination = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/heic")) {
        if (it != null) vm.export(ExportFormat.HEIC, it)
    }
    val shareLabel = stringResource(R.string.share)
    LaunchedEffect(vm.sharedPhotos, state.busy, state.error, currentEntry, replacementPhotos, pendingPhotos, metadataPendingPhotos, metadataReplacement, metadataEdits.busy, closingFeature) {
        val incoming=vm.sharedPhotos
        if(incoming!=null && !state.busy && !metadataEdits.busy && closingFeature==null && state.error==null && currentEntry!=null && replacementPhotos==null && pendingPhotos==null && metadataPendingPhotos==null && metadataReplacement==null) {
            dust.clear()
            dismissExportSheet()
            showPhotoMenu=false
            if(cardChanges || currentEntry?.destination?.route!=PhotoPage.EDITOR.name) replacementPhotos=incoming.map(Uri::toString)
            else importConfirmedPhotos(incoming)
            vm.consumeSharedPhotos()
        }
    }
    LaunchedEffect(state.notice?.id, state.error, showExport) {
        state.notice?.takeIf { state.error == null && !showExport }?.let { notice ->
            snackbar.showSnackbar(ExportNoticeVisuals(notice,if(notice.photos.isNotEmpty())shareLabel else null))
            vm.clearNotice(notice.id)
        }
    }
    val currentPage = PhotoPage.entries.firstOrNull { it.name == currentEntry?.destination?.route }
    LaunchedEffect(currentPage) { dust.clear() }
    val sharesCards = state.settings.workspace.owner(ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.METADATA) == ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.CARDS
    val colorOwner = state.settings.workspace.owner(ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.COLORS)
    val colorPhoto = when (colorOwner) {
        ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.CARDS -> state.originalPhoto(vm.motionClip(activePhotoId))
        ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.METADATA -> metadataState.current
        ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.COLORS -> colorState.current
    }
    var colorHasHDR by remember { mutableStateOf(false) }
    var colorShowsHDR by remember { mutableStateOf(true) }
    val metadataPhoto = if (sharesCards) state.originalPhoto(vm.motionClip(activePhotoId)) else metadataState.current
    val metadataControls = remember(metadataPhoto?.id) { OriginalPreviewState() }
    val metadataHasHdr = metadataPhoto?.bitmap.hasHdrPreviewContent()
    val metadataHdrAvailable = metadataHasHdr && LocalView.current.display?.hdrCapabilities?.supportedHdrTypes?.isNotEmpty() == true
    val inMetadata = currentPage == PhotoPage.METADATA
    val inEditor = currentPage == PhotoPage.EDITOR || currentPage == PhotoPage.PREVIEW
    val inColors = currentPage == PhotoPage.COLORS
    PreviewDynamicRange(if (inColors) colorHasHDR else if (inMetadata) metadataHasHdr else inEditor && hasHdrContent,
        if (inColors) colorHasHDR && colorShowsHDR else
        if (inMetadata) metadataHdrAvailable && metadataControls.hdr && metadataControls.mode != OriginalPreviewMode.DEPTH
        else inEditor && hdrEnabled && hdrAvailable)
    val activity = LocalActivity.current
    val windowLayoutFlow: Flow<WindowLayoutInfo?> = remember(activity) {
        activity?.let { WindowInfoTracker.getOrCreate(it).windowLayoutInfo(it) } ?: emptyFlow()
    }
    val windowLayout by windowLayoutFlow.collectAsStateWithLifecycle(initialValue = null)
    val separatingFold = windowLayout?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull { it.isSeparating }
    PhotoDissolveHost(dust) {
    CompositionLocalProvider(LocalNavigationBackdrop provides backdrop) {
    BoxWithConstraints {
    val density = LocalDensity.current
    val useRail = maxWidth >= 840.dp && density.fontScale <= 1.4f
    val imeVisible = WindowInsets.isImeVisible
    val windowSize = IntSize(constraints.maxWidth, constraints.maxHeight)
    val origin = activePhotoId?.let { FullscreenOrigin(it, original, windowSize) }
    val canShareLensName = motion && windowLayout != null && separatingFold == null && !imeVisible &&
        maxWidth in 340.dp..<840.dp && maxHeight >= 640.dp && density.fontScale <= 1.3f &&
        state.settings.workspace.predictiveBackStyle != ing.fuyaoskyrocket.photoinfo.domain.model.PredictiveBackStyle.NONE
    val useLensNameTransition = canShareLensName && lensNameOrigin?.windowSize == windowSize
    val canShareFit = motion && windowLayout != null && separatingFold == null &&
        !imeVisible && !state.rendering && !editingPhotoText &&
        state.settings.workspace.predictiveBackStyle != ing.fuyaoskyrocket.photoinfo.domain.model.PredictiveBackStyle.NONE
    val usePhotoTransition = canShareFit && origin != null && fullscreenOrigin == origin && fullscreenFit
    var editorBottomInset by remember { mutableStateOf(0.dp) }
    var editorRailWidth by remember { mutableIntStateOf(0) }
    val rootDirection = if (useRail || LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    fun tabDirection(from: String?, to: String?): Int =
        if (from == to || from !in topLevelRoutes || to !in topLevelRoutes) 0
        else if (topLevelRoutes.indexOf(to) > topLevelRoutes.indexOf(from)) rootDirection else -rootDirection
    SharedTransitionLayout {
    val photoSharing = this
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!useRail && !imeVisible && currentPage in topLevelPages) PhotoBottomBar(
                currentPage ?: PhotoPage.EDITOR, !state.exporting && !state.closing && !metadataEdits.busy,
                backdrop, state.settings.workspace,
                ::selectTab)
        },
    ) { outerPadding ->
    val bottomInset = outerPadding.calculateBottomPadding()
    if (currentPage == PhotoPage.EDITOR) SideEffect { editorBottomInset = bottomInset }
    CompositionLocalProvider(LocalBottomNavigationInset provides bottomInset) {
    Row(Modifier.fillMaxSize().consumeWindowInsets(outerPadding)) {
    if (useRail && currentPage in topLevelPages) PhotoSideRail(
        currentPage ?: PhotoPage.EDITOR, !state.exporting && !state.closing && !metadataEdits.busy,
        Modifier.onSizeChanged { editorRailWidth = it.width }, ::selectTab,
    )
    Box(Modifier.weight(1f).fillMaxHeight()) {
    NavHost(
        navController = navigation,
        startDestination = startupPage,
        enterTransition = {
            val direction = tabDirection(initialState.destination.route, targetState.destination.route)
            if (direction != 0) rootPageEnter(direction, useRail, motion)
            else if (isFullscreenNavigation(initialState.destination.route, targetState.destination.route))
                fullscreenPageEnter(usePhotoTransition)
            else if (useLensNameTransition && isLensEditNavigation(initialState.destination.route, targetState.destination.route))
                lensNamePageEnter()
            else if (targetState.destination.route in setOf(PhotoPage.LENSES.name, PhotoPage.LENS_EDIT.name))
                navigationEnter(state.settings.workspace.predictiveBackStyle, motion)
            else EnterTransition.None
        },
        exitTransition = {
            if (tabDirection(initialState.destination.route, targetState.destination.route) != 0) rootPageExit(motion)
            else if (isFullscreenNavigation(initialState.destination.route, targetState.destination.route))
                fullscreenPageExit(usePhotoTransition)
            else if (useLensNameTransition && isLensEditNavigation(initialState.destination.route, targetState.destination.route))
                lensNamePageExit()
            else if (initialState.destination.route in setOf(PhotoPage.LENSES.name, PhotoPage.LENS_EDIT.name))
                navigationExit(state.settings.workspace.predictiveBackStyle, motion)
            else ExitTransition.None
        },
        popEnterTransition = {
            val direction = tabDirection(initialState.destination.route, targetState.destination.route)
            if (direction != 0) rootPageEnter(direction, useRail, motion)
            else if (isFullscreenNavigation(initialState.destination.route, targetState.destination.route))
                fullscreenPageEnter(usePhotoTransition)
            else if (useLensNameTransition && isLensEditNavigation(initialState.destination.route, targetState.destination.route))
                lensNamePageEnter()
            else if (targetState.destination.route in setOf(PhotoPage.LENSES.name, PhotoPage.LENS_EDIT.name))
                navigationEnter(state.settings.workspace.predictiveBackStyle, motion, pop = true)
            else EnterTransition.None
        },
        popExitTransition = {
            if (tabDirection(initialState.destination.route, targetState.destination.route) != 0) rootPageExit(motion)
            else if (isFullscreenNavigation(initialState.destination.route, targetState.destination.route))
                fullscreenPageExit(usePhotoTransition)
            else if (useLensNameTransition && isLensEditNavigation(initialState.destination.route, targetState.destination.route))
                lensNamePageExit()
            else if (initialState.destination.route in setOf(PhotoPage.LENSES.name, PhotoPage.LENS_EDIT.name))
                navigationExit(state.settings.workspace.predictiveBackStyle, motion, pop = true)
            else ExitTransition.None
        },
    ) {
        composable(PhotoPage.MAP.name) {
            PhotoMapScreen(onOpenMetadata = { selectTab(PhotoPage.METADATA) })
        }
        composable(PhotoPage.EDITOR.name) {
            val editorVisibility = this
            val editorBehindPreview = currentPage == PhotoPage.PREVIEW
            val editorVisible = currentPage == PhotoPage.EDITOR &&
                transition.currentState == EnterExitState.Visible && !transition.isRunning
            LaunchedEffect(editorVisible, restoreFullscreenFocus) {
                if (editorVisible && restoreFullscreenFocus) {
                    if (inputMode == InputMode.Keyboard && activePhotoId != null) fullscreenFocus.requestFocus()
                    restoreFullscreenFocus = false
                }
            }
            val rootBackEnabled = currentPage == PhotoPage.EDITOR &&
                (state.photos.isNotEmpty() || state.importing) && !state.closing &&
                !showExport && !showPhotoMenu && replacementPhotos == null && state.error == null
            SystemBackObserver(enabled = rootBackEnabled && !cardChanges && !state.busy && !metadataEdits.busy) {
                vm.closeSession(showProgress = false) { }
            }
            rememberConfirmedBack(onConfirmed = { vm.closeSession(onClosed = onExit) },
                hasChanges = cardChanges || state.busy || metadataEdits.busy, handleCleanBack = Build.VERSION.SDK_INT < 36,
                enabled = rootBackEnabled,
                title = R.string.exit_title, message = R.string.exit_message, confirmLabel = R.string.exit_confirm)
            val editorActions: @Composable RowScope.()->Unit = {
                Box {
                    FuyaoAppBarAction(R.drawable.ic_photo_add,stringResource(R.string.select_photo),{ showPhotoMenu=true },enabled=!state.busy)
                    DropdownMenu(showPhotoMenu,onDismissRequest={ showPhotoMenu=false }) {
                        DropdownMenuItem(text={ Text(stringResource(R.string.from_gallery)) },onClick={
                            showPhotoMenu=false;launchCardsGallery()
                        })
                        DropdownMenuItem(text={ Text(stringResource(R.string.from_file)) },onClick={ showPhotoMenu=false;launchCardsFiles() })
                    }
                }
                val exportNotice=exportBlockingNotice(state)
                ing.fuyaoskyrocket.photoinfo.ui.components.SaveProgressAction(
                    label = if(state.photos.size>1) stringResource(R.string.batch_export,state.photos.size) else stringResource(R.string.export),
                    saving = state.exporting, completed = state.exportCompleted, total = state.exportTotal, enabled = !state.busy,
                    modifier = Modifier.onGloballyPositioned { saveButtonCoordinates = it }) {
                    if (exportNotice != null) showExportBlocked = true
                    else if (!showExport) {
                        saveSheetAnchor = if (imeVisible) null else saveButtonCoordinates?.exportSheetAnchor()
                        saveSheetGeneration++
                        showExport = true
                    }
                }
            }
            // The underlying editor keeps its measured space as the shared picture passes the hidden navigation.
            val editorFrame = if (editorBehindPreview) {
                val padding = PaddingValues(bottom = editorBottomInset)
                Modifier.padding(start = if (useRail) with(density) { editorRailWidth.toDp() } else 0.dp)
                    .consumeWindowInsets(padding)
                    .inactiveTransitionContent()
            } else Modifier
            CompositionLocalProvider(LocalBottomNavigationInset provides if (editorBehindPreview) editorBottomInset else bottomInset) {
            FuyaoScaffold(title="", modifier = editorFrame, showTopBar=false,
                snackbarHost={ SnackbarHost(snackbar, Modifier.padding(bottom = LocalBottomNavigationInset.current)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) { data ->
                ExportNotice(data,onOpen={ notice ->
                    vm.clearNotice(notice.id)
                    if(!PhotoIntents.launch(context,PhotoIntents.open(notice.photos.last()))) vm.reportExternalError(R.string.open_photo_failed,R.string.error_export_title)
                },onShare={ notice ->
                    vm.clearNotice(notice.id)
                    if(!PhotoIntents.launch(context,Intent.createChooser(PhotoIntents.share(notice.photos),shareLabel))) vm.reportExternalError(R.string.share_failed,R.string.error_export_title)
                })
            } }) { padding ->
                    if(state.photos.isEmpty()) {
                        FuyaoFormPage(padding) {
                            PhotoReassemblyTarget("cards-photo", ready = !state.busy) {
                            PhotoImportCard(stringResource(R.string.photo_cards_title),
                                stringResource(R.string.empty_hint,PhotoEditSnapshot.MAX_PHOTOS),R.drawable.ic_photo_add,state.busy,
                                onGallery=::launchCardsGallery,
                                onFiles=::launchCardsFiles)
                            }
                        }
                    } else {
                        PhotoWorkspaceCanvas(state.original ?: state.preview, padding) {
                        val photoId = state.photos.getOrNull(state.photoIndex)?.id
                        val photoTransition = if (canShareFit && photoId != null) with(photoSharing) {
                            Modifier.sharedElement(
                                rememberSharedContentState("fullscreen-photo-$photoId-$original"), editorVisibility,
                                boundsTransform = FullscreenPhotoBounds,
                            )
                        } else Modifier
                        EditorWorkspace(
                            preview = { modifier, bottomSafe ->
                                EditorPreviewPane(state, vm::selectPhoto, original, { original = !original },
                                    { fittedStill ->
                                        openFullscreen(origin.takeIf { fittedStill && canShareFit })
                                    }, vm.motionClip(photoId),state.hdrPhoto || hasHdrContent,
                                    hdrEnabled,hdrAvailable,{ hdrEnabled=!hdrEnabled },
                                    onClose = { requestClose(PhotoFeature.CARDS) },
                                    closeEnabled = !state.exporting && !state.closing && !metadataEdits.busy,
                                    fullscreenFocus = fullscreenFocus,
                                    modifier = modifier, bottomSafe = bottomSafe, editingText = editingPhotoText,
                                    photoTransition = photoTransition, actions = editorActions)
                            },
                            controls = { modifier ->
                                key(photoId) {
                                    EditorControls(state, { field, value -> vm.updateField(field, value, photoId) },
                                        { vm.updateStyle(it, photoId) }, { field -> vm.resetField(field,photoId) },
                                        { vm.resetFields(photoId) },
                                        { fontPicker.launch(arrayOf("*/*")) }, vm::resetFont, vm::resolveLocation,
                                        { editingPhotoText = it }, modifier)
                                }
                            },
                        )
                    }
                        }
            }
            }
        }
        composable(PhotoPage.METADATA.name) {
            PhotoMetadataScreen(photo = metadataPhoto, photos = if (sharesCards) state.photos else metadataState.photos,
                photoIndex = if (sharesCards) state.photoIndex else metadataState.photoIndex,
                busy = metadataEdits.busy || if (sharesCards) state.busy else metadataState.busy, sharesCards = sharesCards,
                controls = metadataControls, hdrAvailable = metadataHdrAvailable,
                onSelectPhoto = { if (sharesCards) vm.selectPhoto(it) else metadata.selectPhoto(it) },
                onGallery = { launchMetadataGallery(PhotoFeature.METADATA) },
                onFiles = { launchMetadataFiles(PhotoFeature.METADATA) },
                onClose = { requestClose(PhotoFeature.METADATA) }, edit = metadataEdits)
        }
        composable(PhotoPage.COLORS.name) {
            val ownerPhotos = if (colorOwner == ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.METADATA) metadataState else colorState
            val cardOwner = colorOwner == ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.CARDS
            ing.fuyaoskyrocket.photoinfo.features.colors.ColorsScreen(colorPhoto,
                if (cardOwner) state.photos else ownerPhotos.photos,
                if (cardOwner) state.photoIndex else ownerPhotos.photoIndex,
                if (cardOwner) state.busy else ownerPhotos.busy,
                onSelect = { if (cardOwner) vm.selectPhoto(it) else if (colorOwner == ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature.METADATA) metadata.selectPhoto(it) else colors.selectPhoto(it) },
                onGallery = { launchMetadataGallery(PhotoFeature.COLORS) },
                onFiles = { launchMetadataFiles(PhotoFeature.COLORS) },
                onCamera = { dust.clear(); importFeature = PhotoFeature.COLORS; captureColorPhoto() },
                onHDR = { available, enabled -> colorHasHDR = available; colorShowsHDR = enabled },
                onClose = { requestClose(PhotoFeature.COLORS) })
        }
        composable(PhotoPage.SETTINGS.name) {
            SettingsScreen(state.settings, state.photos.isNotEmpty(),
                enabled = !state.busy && !metadataEdits.busy,
                onManageLenses = { editedLens = null; openPage(PhotoPage.SETTINGS, PhotoPage.LENSES) },
                onUpdate = { update ->
                    if (!vm.state.busy && !metadataEdits.busy && atPage(PhotoPage.SETTINGS)) {
                        vm.updateSettings(update)
                    }
                },
                onApplyAuthor = {
                    if (!vm.state.busy && !metadataEdits.busy && atPage(PhotoPage.SETTINGS)) vm.applyDefaultAuthor()
                })
        }
        composable(PhotoPage.LENSES.name) {
            val lensListVisibility = this
            LensProfilesScreen(state.settings.lenses, state.sourceModel, editedLens,
                onEditConsumed = { editedLens = null },
                onEdit = { profile, nameVisible ->
                    if (atPage(PhotoPage.LENSES)) {
                        editingLens = profile.fields()
                        lensNameOrigin = if (nameVisible && canShareLensName) LensNameOrigin(profile.id, windowSize) else null
                        openPage(PhotoPage.LENSES, PhotoPage.LENS_EDIT)
                    }
                },
                onBack = { returnFrom(PhotoPage.LENSES) },
                onSave = { profiles ->
                    if (!vm.state.busy && !metadataEdits.busy && atPage(PhotoPage.LENSES)) {
                        vm.updateSettings { it.copy(lenses = profiles) }
                        returnFrom(PhotoPage.LENSES)
                    }
                },
                nameTransition = { profileId ->
                    if (canShareLensName) with(photoSharing) {
                        Modifier.sharedElement(rememberSharedContentState(LensNameOrigin(profileId, windowSize)),
                            lensListVisibility, boundsTransform = LensNameBounds)
                    } else Modifier
                })
        }
        composable(PhotoPage.LENS_EDIT.name) {
            val lensEditorVisibility = this
            editingLens?.let { fields ->
                val lens = lensFromFields(fields)
                val nameTransition = if (useLensNameTransition && lensNameOrigin?.profileId == lens.id) with(photoSharing) {
                    Modifier.sharedElement(rememberSharedContentState(LensNameOrigin(lens.id, windowSize)),
                        lensEditorVisibility, boundsTransform = LensNameBounds)
                } else Modifier
                LensEditScreen(lens, nameTransition = nameTransition, currentExifModel = state.sourceModel,
                    onBack = { returnFrom(PhotoPage.LENS_EDIT) },
                    onSave = { if (atPage(PhotoPage.LENS_EDIT)) { editedLens = it.fields(); returnFrom(PhotoPage.LENS_EDIT) } })
            }
        }
        composable(PhotoPage.PREVIEW.name) {
            val previewVisibility = this
            if (currentPage == PhotoPage.PREVIEW) SideEffect { restoreFullscreenFocus = true }
            val bitmap = if (original) state.original else state.preview
            val photoId=state.photos.getOrNull(state.photoIndex)?.id
            if (bitmap != null && photoId != null) {
                FullScreenPreview(bitmap, photoId,
                    loadFullResolution = { vm.fullResolutionPreview(photoId, original) }, motion = vm.motionClip(photoId),
                    showHdr = state.hdrPhoto || hasHdrContent, hdrEnabled = hdrEnabled, hdrAvailable = hdrAvailable,
                    onHdr = { hdrEnabled = !hdrEnabled }, fold = separatingFold,
                    active = currentPage == PhotoPage.PREVIEW,
                    publishFullResolution = transition.currentState == EnterExitState.Visible && !transition.isRunning,
                    onFitChanged = { fullscreenFit = it },
                    photoTransition = { fit ->
                        if (fit && usePhotoTransition) with(photoSharing) {
                            Modifier.sharedElement(
                                rememberSharedContentState("fullscreen-photo-$photoId-$original"), previewVisibility,
                                boundsTransform = FullscreenPhotoBounds,
                            )
                        } else Modifier
                    },
                    onDismiss = ::returnFromFullscreen,
                )
            } else LaunchedEffect(state.busy) { if (!state.busy) returnFromFullscreen() }
        }
    }
    }
    }
    }
    }
    }
    }
    }
    }
    closingFeature?.let { feature ->
        AlertDialog(onDismissRequest = { closingFeature = null }, title = { Text(stringResource(R.string.close_photo_title)) },
            text = { Text(stringResource(R.string.close_photo_message)) },
            confirmButton = { TextButton(onClick = { closingFeature = null; closePhotos(feature) }) { Text(stringResource(R.string.close_photo)) } },
            dismissButton = { TextButton(onClick = { closingFeature = null }) { Text(stringResource(R.string.continue_editing)) } })
    }
    metadataReplacement?.let { selected ->
        AlertDialog(onDismissRequest = { metadataReplacement = null },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.metadata_shared_replace)) },
            confirmButton = { TextButton(onClick = {
                metadataReplacement = null
                confirmMetadataImport(selected.map(Uri::parse))
            }) { Text(stringResource(R.string.replace_photos_confirm)) } },
            dismissButton = { TextButton(onClick = { metadataReplacement = null }) { Text(stringResource(R.string.continue_editing)) } })
    }
    metadataState.error?.let { message ->
        AlertDialog(onDismissRequest = metadata::clearError,
            title = { Text(stringResource(R.string.error_import_title)) }, text = { Text(message) },
            confirmButton = { TextButton(onClick = metadata::clearError) { Text(stringResource(R.string.close)) } })
    }
    colorState.error?.let { message ->
        AlertDialog(onDismissRequest = colors::clearError,
            title = { Text(stringResource(R.string.error_import_title)) }, text = { Text(message) },
            confirmButton = { TextButton(onClick = colors::clearError) { Text(stringResource(R.string.close)) } })
    }
    replacementPhotos?.let { selected ->
        AlertDialog(onDismissRequest = { replacementPhotos = null },
            title = { Text(stringResource(if(state.photos.size==1)R.string.replace_photos_title_one else R.string.replace_photos_title_many)) },
            text = { Text(stringResource(if(selected.size==1)R.string.replace_photos_message_one else R.string.replace_photos_message_many,
                selected.size)) },
            confirmButton = { TextButton(onClick = {
                replacementPhotos = null
                importConfirmedPhotos(selected.map(Uri::parse))
            }) { Text(stringResource(R.string.replace_photos_confirm)) } },
            dismissButton = { TextButton(onClick = { replacementPhotos = null }) { Text(stringResource(R.string.continue_editing)) } })
    }
    if (showExportBlocked) AlertDialog(onDismissRequest={ showExportBlocked=false },
        title={ Text(stringResource(R.string.photo_export_blocked_title)) },
        text={ Column {
            Text(exportBlockingNotice(state) ?: stringResource(R.string.media_unsupported))
            state.blockDetail?.takeIf { it.isNotBlank() }?.let { detail ->
                Spacer(Modifier.height(8.dp))
                Text(detail, style = MaterialTheme.typography.labelSmall)
            }
        } },
        confirmButton={ TextButton(onClick={ showExportBlocked=false }) { Text(stringResource(R.string.close)) } })
    if (showExport) {
    val generation = saveSheetGeneration
    ExportDialog(
        width = state.width, height = state.height, count = state.photos.size, jpegRequired = state.exportRequiresJpeg,
        hasMotion = state.exportHasMotion, hasPortrait = state.exportHasPortrait, avifRequired=state.exportRequiresAvif, defaults = state.settings.exportDefaults,
        anchor = saveSheetAnchor,
        onDismiss = { if (saveSheetGeneration == generation) dismissExportSheet() }, onExport = { options ->
            vm.setExportOptions(options)
            val format=options.format
            val needsPackageDirectory = options.separateLivePhoto && state.exportHasMotion
            val usesSystemPicker = needsPackageDirectory || Build.VERSION.SDK_INT < 29
            if (usesSystemPicker) {
                dismissExportSheet()
                if (needsPackageDirectory || state.photos.size > 1) {
                    folderFormat = format.name
                    exportFolder.launch(null)
                } else if (format == ExportFormat.JPEG) jpegDestination.launch(PhotoExporter.filename(format, state.motionPhoto))
                else if (format == ExportFormat.HEIC) heicDestination.launch(PhotoExporter.filename(format))
                else pngDestination.launch(PhotoExporter.filename(format, state.motionPhoto))
            } else vm.export(format)
            usesSystemPicker
        },
    )
    }
    if (state.closing && !state.closingInBackground) AlertDialog(onDismissRequest = {}, confirmButton = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        text = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CircularProgressIndicator(Modifier.size(24.dp)); Text(stringResource(R.string.closing_session))
        } })
    var showErrorDetails by rememberSaveable { mutableStateOf(false) }
    state.error?.takeUnless { showExport }?.let { message ->
        AlertDialog(onDismissRequest = vm::clearError, title = { Text(stringResource(state.errorTitle)) },
            text = { Text(message, Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = vm::clearError) { Text(stringResource(R.string.close)) } },
            dismissButton = state.errorDetail?.let { detail ->
                {
                    Row {
                        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                        val copied = state.error.orEmpty() + "\n\n" + detail
                        TextButton(onClick = { clipboard.setText(AnnotatedString(copied)) }) {
                            Text(stringResource(R.string.error_copy_details))
                        }
                        TextButton(onClick = { showErrorDetails = true }) {
                            Text(stringResource(R.string.error_show_details))
                        }
                    }
                }
            })
    }
    if (showErrorDetails) {
        AlertDialog(onDismissRequest = { showErrorDetails = false },
            title = { Text(stringResource(state.errorTitle)) },
            text = {
                Text(state.errorDetail.orEmpty(),
                    Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall)
            },
            confirmButton = { TextButton(onClick = { showErrorDetails = false }) { Text(stringResource(R.string.close)) } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportDialog(width: Int, height: Int, count: Int, jpegRequired: Boolean, hasMotion: Boolean, hasPortrait: Boolean, avifRequired: Boolean, defaults: ExportOptions,
    anchor: ExportSheetAnchor?, onDismiss: () -> Unit, onExport: (ExportOptions) -> Boolean) {
    var options by rememberSaveable(stateSaver=ExportOptionsSaver) {
        val supported = if ((Build.VERSION.SDK_INT < 28 && defaults.format == ExportFormat.HEIC) ||
            (Build.VERSION.SDK_INT < 34 && defaults.format == ExportFormat.AVIF) ||
            (hasPortrait && !defaults.applePortrait && !defaults.appleStyle) ||
            (hasMotion && defaults.separateLivePhoto && defaults.format !in setOf(ExportFormat.JPEG,ExportFormat.HEIC)))
            defaults.copy(format = ExportFormat.JPEG, appleStyle = false, appleStyle3 = false) else defaults
        mutableStateOf((when {
            avifRequired && supported.format !in setOf(ExportFormat.HEIC,ExportFormat.AVIF) ->
                supported.copy(format = if (Build.VERSION.SDK_INT >= 28 &&
                    ing.fuyaoskyrocket.photoinfo.platform.ImageEncoderSupport.supports(ExportFormat.HEIC))
                    ExportFormat.HEIC else ExportFormat.AVIF)
            (hasPortrait && supported.applePortrait) || supported.appleStyle -> supported.copy(format=ExportFormat.HEIC,
                applePortrait=supported.applePortrait || (supported.appleStyle && hasPortrait))
            else -> supported
        }).photoSave().sanitized(jpegRequired))
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val motionEnabled = LocalPhotoMotionEnabled.current
    val motion = rememberExportSheetMotion(anchor.takeIf { motionEnabled }, sheetState)
    fun closeSheet() {
        scope.launch {
            try { sheetState.hide() }
            finally { onDismiss() }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = motion.surface,
        sheetGesturesEnabled = !closing,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !closing, shouldDismissOnClickOutside = !closing),
        dragHandle = { BottomSheetDefaults.DragHandle(Modifier.graphicsLayer { alpha = motion.contentAlpha }) },
    ) {
        val row = Modifier.animateExportRow(ExportRowStructure(options))
        Column(Modifier.fillMaxWidth().then(if (closing) Modifier.inactiveTransitionContent() else Modifier)
            .graphicsLayer { alpha = motion.contentAlpha }
            .verticalScroll(rememberScrollState()).padding(horizontal = FuyaoSpacing.content),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.save_options), style = MaterialTheme.typography.headlineSmall)
            Text(if(count>1) stringResource(R.string.batch_export_size,count) else stringResource(R.string.export_size, width, height),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ExportOptionsControls(options, { if (!closing) options = it }, jpegRequired, hasMotion, hasPortrait,
                showLiveOption = hasMotion, showPortraitOption = hasPortrait, avifRequired = avifRequired)
            Text(stringResource(R.string.export_temporary_hint),row,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(if (options.separateLivePhoto && hasMotion) R.string.package_destination_hint else R.string.gallery_destination_hint),
                row,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(avifRequired)Text(stringResource(R.string.avif_precision_required),style=MaterialTheme.typography.bodySmall,
                modifier=row,color=MaterialTheme.colorScheme.onSurfaceVariant)
            val compatible=(!hasPortrait || options.format==(if(options.applePortrait)ExportFormat.HEIC else ExportFormat.JPEG)) &&
                (!hasMotion || options.format==ExportFormat.JPEG || options.format==ExportFormat.HEIC) &&
                (!avifRequired || options.format==ExportFormat.AVIF || options.format==ExportFormat.HEIC) &&
                (!options.appleStyle || options.format==ExportFormat.HEIC) &&
                (!options.appleStyle3 || options.format==ExportFormat.HEIC) && !(hasMotion && options.separateLivePhoto && options.appleStyle)
            if(!compatible)Text(stringResource(R.string.export_formats_conflict),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
            Button(enabled = compatible && ing.fuyaoskyrocket.photoinfo.platform.ImageEncoderSupport.supports(options.format), onClick = {
                if (!closing) {
                    closing = true
                    val pickerTakesOver = onExport(options.sanitized(jpegRequired))
                    if (!pickerTakesOver) closeSheet()
                }
            }, modifier = row.fillMaxWidth()) {
                Text(if (options.separateLivePhoto && hasMotion) stringResource(R.string.package_export_action)
                    else if(count>1)stringResource(R.string.batch_export,count) else stringResource(R.string.export))
            }
            TextButton(onClick = {
                if (!closing) {
                    closing = true
                    closeSheet()
                }
            }, modifier = row.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

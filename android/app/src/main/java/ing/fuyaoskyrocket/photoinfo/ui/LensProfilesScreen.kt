package ing.fuyaoskyrocket.photoinfo.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.SystemClock
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.core.content.ContextCompat
import androidx.compose.foundation.clickable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import ing.fuyaoskyrocket.photoinfo.ui.components.rememberConfirmedBack
import ing.fuyaoskyrocket.photoinfo.ui.components.isVisibleLensName
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.photoinfo.data.camera.*
import ing.fuyaoskyrocket.photoinfo.domain.lens.LensProfile
import ing.fuyaoskyrocket.photoinfo.domain.lens.LensProfileFields
import ing.fuyaoskyrocket.photoinfo.domain.lens.LensBindings
import ing.fuyaoskyrocket.photoinfo.domain.metadata.MetadataFormatting
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.*
import ing.fuyaoskyrocket.photoinfo.ui.theme.LocalPhotoMotionEnabled
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import ing.fuyaoskyrocket.photoinfo.domain.motion.PhotoMotionTokens
import ing.fuyaoskyrocket.photoinfo.ui.components.DissolvingRow

private data class DepartingLens(val profile: LensProfile, val index: Int, val deadline: Long)

internal fun LensProfile.fields() = LensProfileFields.encode(this)
internal fun lensFromFields(fields: List<String>): LensProfile {
    val lens = LensProfileFields.decode(fields)
    return if (LensProfileFields.sizeFor(fields.firstOrNull()) == 10 && lens.cameraId.isNotBlank()) lens.copy(hardwareDevice=LocalCameraDevice.hardwareKey) else lens
}
internal val ProfilesSaver = Saver<List<LensProfile>, ArrayList<String>>(
    save = { ArrayList(it.flatMap { lens -> lens.fields() }) },
    restore = { values ->
        val size = LensProfileFields.sizeFor(values.firstOrNull())
        require(values.size % size == 0)
        values.chunked(size).map(::lensFromFields)
    })

@Composable
fun LensProfilesScreen(initial:List<LensProfile>,exifModelHint:String="",editedFields:List<String>?,onEditConsumed:()->Unit,
    onEdit:(LensProfile, Boolean)->Unit,onBack:()->Unit,onSave:(List<LensProfile>)->Unit,
    nameTransition: @Composable (String) -> Modifier) {
    val motionEnabled = LocalPhotoMotionEnabled.current
    var profiles by rememberSaveable(stateSaver=ProfilesSaver) { mutableStateOf(initial) }
    var departing by remember { mutableStateOf(emptyList<DepartingLens>()) }
    val deletionTokens = remember { mutableMapOf<String, String>() }
    val displayedProfiles = remember(profiles, departing) {
        profiles.toMutableList().apply {
            departing.sortedBy { it.index }.forEach { item ->
                if (none { it.id == item.profile.id }) add(item.index.coerceIn(0, size), item.profile)
            }
        }
    }
    LaunchedEffect(departing) {
        val deadline = departing.minOfOrNull { it.deadline } ?: return@LaunchedEffect
        delay((deadline - SystemClock.uptimeMillis()).coerceAtLeast(0))
        departing = departing.filter { it.deadline > SystemClock.uptimeMillis() }
    }
    var inventory by remember { mutableStateOf<CameraInventory?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var bindingProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    var bindingFailed by remember { mutableStateOf(false) }
    var expandedDevices by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val context=LocalContext.current;val scope=rememberCoroutineScope();val snackbar=remember { SnackbarHostState() }
    val removedText=stringResource(R.string.lens_removed);val undoText=stringResource(R.string.undo)
    fun remove(profile: LensProfile) {
        val index = profiles.indexOfFirst { it.id == profile.id }
        if (index < 0) return
        val token = UUID.randomUUID().toString()
        deletionTokens[profile.id] = token
        if (motionEnabled) departing = (departing.filterNot { it.profile.id == profile.id } +
            DepartingLens(profile, index, SystemClock.uptimeMillis() + PhotoMotionTokens.dissolveMillis + 120)).takeLast(3)
        profiles = profiles.filterNot { it.id == profile.id }
        scope.launch {
            if (snackbar.showSnackbar(removedText, actionLabel = undoText, withDismissAction = true,
                    duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed &&
                deletionTokens[profile.id] == token && profiles.none { it.id == profile.id }) {
                departing = departing.filterNot { it.profile.id == profile.id }
                profiles = profiles.toMutableList().apply { add(index.coerceIn(0, size), profile) }
            }
            if (deletionTokens[profile.id] == token) deletionTokens.remove(profile.id)
        }
    }
    val hardwareDevice = LocalCameraDevice.hardwareKey
    var productName by remember { mutableStateOf<String?>(null) }
    val aliases = LocalCameraDevice.aliases(productName)
    fun reconcile(values: List<LensProfile>) = inventory?.let {
        LensBindings.reconcile(values, it.lenses, hardwareDevice, LocalCameraDevice.aliases(productName))
    } ?: values
    fun scan() { scope.launch {
        scanning=true;failed=false;denied=false
        inventory=withContext(Dispatchers.IO) { runCatching { CameraInventoryReader(context).scan() }.getOrNull() }
        profiles = reconcile(profiles)
        failed=inventory==null;scanning=false
    } }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted->if(granted)scan() else denied=true }
    LaunchedEffect(Unit) {
        productName = LocalCameraDevice.productName()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) scan()
    }
    LaunchedEffect(productName) { profiles = reconcile(profiles) }
    fun draft(hardware: HardwareLens? = null) = LensProfile(UUID.randomUUID().toString(), requireNotNull(productName), "",
        hardware?.id.orEmpty(), 0.0, 0.0, physicalMin=hardware?.physicalFocals?.minOrNull(), physicalMax=hardware?.physicalFocals?.maxOrNull(),
        exifModel=exifModelHint, hardwareDevice=if(hardware==null) "" else hardwareDevice,
        hardwareModel=if(hardware==null) "" else hardwareDevice, facing=hardware?.facing.orEmpty())
    val duplicateBindings = LensBindings.hasDuplicates(profiles)
    LaunchedEffect(editedFields) {
        editedFields?.let { seed ->
            val changed=lensFromFields(seed)
            profiles=reconcile(if(profiles.any { it.id==changed.id })profiles.map { if(it.id==changed.id)changed else it } else profiles+changed)
            onEditConsumed()
        }
    }
    val inventoryItems: LazyListScope.() -> Unit = {
        item(key = "lens-intro") {
            FuyaoPageIntro(stringResource(R.string.lens_profiles), stringResource(R.string.lens_entry_hint), R.drawable.ic_photo_info)
        }
        item(key = "configuration-transfer") {
            FuyaoFormSection(stringResource(R.string.lens_transfer_title), stringResource(R.string.lens_file_description)) {
                ing.fuyaoskyrocket.photoinfo.ui.components.LensProfileTransferControls(profiles) {
                    profiles = reconcile(it)
                    if (inventory == null) permission.launch(Manifest.permission.CAMERA)
                }
            }
        }
        item(key = "hardware-inventory") {
            FuyaoFormSection(stringResource(R.string.scan_lenses), stringResource(R.string.inventory_hint)) {
                OutlinedButton(onClick = { permission.launch(Manifest.permission.CAMERA) }, enabled = !scanning,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.scan_lenses)) }
                if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (denied) {
                    Text(stringResource(R.string.camera_permission_denied), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"))) }) { Text(stringResource(R.string.open_app_settings)) }
                }
                if (failed) Text(stringResource(R.string.inventory_failed), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
                inventory?.let { result ->
                    val unconfigured = LensBindings.unconfigured(result.lenses.map { it.id }, profiles, hardwareDevice).toSet()
                    Column(verticalArrangement = Arrangement.spacedBy(FuyaoSpacing.small)) {
                        Text(stringResource(R.string.inventory_count, result.lenses.size, result.logicalCount),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.inventory_configured, result.lenses.size - unconfigured.size, unconfigured.size),
                            style = MaterialTheme.typography.bodySmall)
                        if (result.incomplete) Text(stringResource(R.string.inventory_incomplete), style = MaterialTheme.typography.bodySmall)
                        if (unconfigured.isEmpty()) Text(stringResource(R.string.all_lenses_configured), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (unconfigured.isNotEmpty()) Column {
                        result.lenses.filter { it.id in unconfigured }.forEach { hardware ->
                            key(hardware.id) {
                                HorizontalDivider()
                                var menu by remember(hardware.id) { mutableStateOf(false) }
                                Row(Modifier.fillMaxWidth().padding(vertical = FuyaoSpacing.small),
                                    horizontalArrangement = Arrangement.spacedBy(FuyaoSpacing.compact), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FuyaoSpacing.xs)) {
                                        Text(stringResource(R.string.hardware_identity, stringResource(when (hardware.facing) {
                                            "FRONT" -> R.string.lens_front; "BACK" -> R.string.lens_back; else -> R.string.lens_external
                                        }), hardware.id), style = MaterialTheme.typography.titleSmall)
                                        Text(stringResource(R.string.hardware_values,
                                            hardware.physicalFocals.joinToString { MetadataFormatting.number(it, 3) },
                                            hardware.apertures.joinToString { MetadataFormatting.number(it, 2) }),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Box {
                                        FuyaoIconButton(R.drawable.ic_plus, stringResource(R.string.configure_lens), { menu = true }, enabled = productName != null)
                                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                                            DropdownMenuItem(text = { Text(stringResource(R.string.add_lens)) }, enabled = profiles.size < 64,
                                                onClick = { menu = false; onEdit(draft(hardware), false) })
                                            profiles.filter { it.hardwareDevice.isBlank() && LensBindings.isCurrent(it, hardwareDevice, aliases) }.forEach { profile ->
                                                DropdownMenuItem(text = { Text(stringResource(R.string.link_existing_lens, profile.name)) },
                                                    enabled = LensBindings.compatible(profile, hardware, false), onClick = {
                                                        menu = false
                                                        try { profiles = LensBindings.bind(profiles, profile.id, hardware.id, result.lenses, hardwareDevice) }
                                                        catch (_: IllegalArgumentException) { bindingFailed = true }
                                                    })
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
    }
    val savedItems: LazyListScope.() -> Unit = {
        if (displayedProfiles.isEmpty()) item(key = "profiles-empty") {
            FuyaoFormSection(stringResource(R.string.saved_profiles)) {
                Text(stringResource(R.string.no_lens_profiles), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { onEdit(draft(), false) }, enabled = productName != null) { Text(stringResource(R.string.add_lens)) }
            }
        }
        LensBindings.groups(displayedProfiles, hardwareDevice, aliases).forEachIndexed { groupIndex, group ->
            val model = group.model
            val lenses = group.profiles
            val expanded = model in expandedDevices
            val rowOrder = lenses.map(LensProfile::id)
            item(key = "device-$model") {
                val expandedLabel = stringResource(if (expanded) R.string.lens_group_expanded else R.string.lens_group_collapsed)
                val rotation by animateFloatAsState(if (expanded) 90f else 0f,
                    animationSpec = if (motionEnabled) tween(180) else snap(), label = "lensDisclosure")
                FuyaoFormSection(title = if (groupIndex == 0) stringResource(R.string.saved_profiles) else null,
                    modifier = if (motionEnabled) Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null,
                        placementSpec = tween(PhotoMotionTokens.containerMillis, easing = TabTravelEasing)) else Modifier,
                    contentPadding = PaddingValues(horizontal = FuyaoSpacing.xs, vertical = FuyaoSpacing.small), verticalSpacing = 0.dp) {
                    Column {
                        if (groupIndex == 0 && duplicateBindings) Text(stringResource(R.string.duplicate_lens_binding),
                            Modifier.padding(horizontal = 16.dp, vertical = FuyaoSpacing.small), color = MaterialTheme.colorScheme.error)
                        ListItem(modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) {
                            expandedDevices = if (expanded) expandedDevices - model else expandedDevices + model
                        }.semantics { heading(); stateDescription = expandedLabel },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(group.device, style = MaterialTheme.typography.titleMedium) },
                            overlineContent = if (group.isCurrent) { { Text(stringResource(R.string.lens_group_current)) } } else null,
                            supportingContent = { Text(if (lenses.size == 1) stringResource(R.string.lens_group_one)
                                else stringResource(R.string.lens_group_count, lenses.size)) },
                            trailingContent = { Icon(painterResource(R.drawable.ic_chevron), null, Modifier.rotate(rotation)) })
                        AnimatedVisibility(expanded,
                            enter = fadeIn(tween(PhotoMotionTokens.reducedFadeMillis, if (motionEnabled) 120 else 0)),
                            exit = fadeOut(tween(if (motionEnabled) 90 else PhotoMotionTokens.reducedFadeMillis))) {
                            Column(if (expanded) Modifier else Modifier.inactiveTransitionContent()) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(FuyaoSpacing.small)) {
                                if (LensProfile.normalize(group.device) != model) Text(lenses.first().exifModel,
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!group.isCurrent) TextButton(onClick = {
                                    profiles = reconcile(profiles.map { if (it.acceptsExif(model)) it.copy(hardwareModel = hardwareDevice, hardwareDevice = "") else it })
                                    if (inventory == null) permission.launch(Manifest.permission.CAMERA)
                                }, contentPadding = PaddingValues(vertical = FuyaoSpacing.small)) { Text(stringResource(R.string.lens_hardware_this_device)) }
                            }
                            lenses.forEach { profile ->
                                key(profile.id) {
                                    var nameCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                    DissolvingRow(removed = profiles.none { it.id == profile.id },
                                        onFinished = { departing = departing.filterNot { it.profile.id == profile.id } }) {
                                    Column(Modifier.animateRowPosition(rowOrder, PhotoMotionTokens.containerMillis)) {
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                    ListItem(colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        headlineContent = {
                                            Text(profile.name, Modifier.onGloballyPositioned { nameCoordinates = it }
                                                .then(nameTransition(profile.id)), style = MaterialTheme.typography.titleMedium)
                                        },
                                        supportingContent = {
                                            Column(verticalArrangement = Arrangement.spacedBy(FuyaoSpacing.xs)) {
                                                val low = MetadataFormatting.number(profile.equivalentMin, 2)
                                                val high = MetadataFormatting.number(profile.equivalentMax, 2)
                                                Text(if (profile.equivalentMin == profile.equivalentMax) "$low mm"
                                                    else stringResource(R.string.lens_group_range, low, high),
                                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                if (profile.cameraId.isNotBlank()) Text(stringResource(
                                                    if (profile.hardwareDevice == hardwareDevice) R.string.bound_camera_id else R.string.lens_hardware_id_hint,
                                                    profile.cameraId), style = MaterialTheme.typography.bodySmall)
                                                if (inventory != null && profile.hardwareDevice == hardwareDevice && inventory?.lenses?.any { it.id == profile.cameraId } == true)
                                                    Text(stringResource(R.string.hardware_linked), style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary)
                                                TextButton(onClick = {
                                                    bindingProfileId = profile.id
                                                    if (inventory == null) permission.launch(Manifest.permission.CAMERA)
                                                }, contentPadding = PaddingValues(vertical = FuyaoSpacing.small)) { Text(stringResource(R.string.lens_hardware_bind)) }
                                            }
                                        },
                                        trailingContent = { Row(verticalAlignment = Alignment.CenterVertically) {
                                            FuyaoIconButton(R.drawable.ic_edit, stringResource(R.string.lens_action, stringResource(R.string.edit_lens), profile.name), {
                                                onEdit(profile, profile.name.isNotBlank() && nameCoordinates?.isVisibleLensName() == true)
                                            })
                                            FuyaoIconButton(R.drawable.ic_delete, stringResource(R.string.lens_action, stringResource(R.string.delete_lens), profile.name), { remove(profile) })
                                        } })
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
    }
    val requestBack = rememberConfirmedBack(onBack, hasChanges = profiles != initial)
    profiles.firstOrNull { it.id == bindingProfileId }?.let { profile ->
        ing.fuyaoskyrocket.photoinfo.ui.components.LensHardwareBindingDialog(profile, profiles, inventory?.lenses.orEmpty(), hardwareDevice,
            onDismiss = { bindingProfileId = null }, onSelect = { cameraId ->
                try {
                    profiles = if (cameraId == null) profiles.map { if (it.id == profile.id) it.copy(cameraId="",hardwareDevice="") else it }
                    else LensBindings.bind(profiles, profile.id, cameraId, inventory?.lenses.orEmpty(), hardwareDevice)
                } catch (_: IllegalArgumentException) { bindingFailed = true }
                bindingProfileId = null
            })
    }
    if (bindingFailed) AlertDialog(onDismissRequest = { bindingFailed=false }, title = { Text(stringResource(R.string.lens_hardware_bind)) },
        text = { Text(stringResource(R.string.lens_hardware_invalid)) },
        confirmButton = { TextButton(onClick = { bindingFailed=false }) { Text(stringResource(R.string.close)) } })
    FuyaoScaffold(stringResource(R.string.lens_profiles),onBack=requestBack,
        snackbarHost={ SnackbarHost(snackbar, Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) },
        actions={
            FuyaoAppBarAction(R.drawable.ic_plus,stringResource(R.string.add_lens),{ onEdit(draft(), false) },enabled=profiles.size<64&&productName!=null)
            TextButton(onClick={ onSave(profiles) },enabled=!duplicateBindings) { Text(stringResource(R.string.save_profiles)) }
        }) { padding ->
        FuyaoAdaptivePage(padding,contentUnderTopEdge=true,
            single = { modifier ->
                Box(modifier,contentAlignment=Alignment.TopCenter) {
                    FuyaoPageList(Modifier.widthIn(max=FuyaoLayout.readable).fillMaxSize()) {
                        inventoryItems(); savedItems()
                    }
                }
            },
            leading = { modifier ->
                FuyaoPageList(modifier) { inventoryItems() }
            },
            trailing = { modifier ->
                FuyaoPageList(modifier) {
                    savedItems()
                }
            })
    }

}

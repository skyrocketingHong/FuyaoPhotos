package ing.fuyaoskyrocket.photoinfo.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.photoinfo.domain.model.ExportFormat
import ing.fuyaoskyrocket.photoinfo.domain.model.ExportOptions
import kotlin.math.roundToInt
import ing.fuyaoskyrocket.photoinfo.platform.ImageEncoderSupport
import ing.fuyaoskyrocket.photoinfo.ui.theme.LocalPhotoMotionEnabled
import ing.fuyaoskyrocket.photoinfo.domain.motion.PhotoMotionTokens
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.animateRowPosition

val ExportOptionsSaver = listSaver<ExportOptions, String>(save={ it.fields() }, restore={ ExportOptions.restore(it) })

internal data class ExportRowStructure(
    val format: ExportFormat, val separatesLivePhoto: Boolean, val applePortrait: Boolean, val appleStyle: Boolean,
) {
    constructor(options: ExportOptions) : this(options.format, options.separateLivePhoto, options.applePortrait, options.appleStyle)
}

internal fun Modifier.animateExportRow(structure: ExportRowStructure) = animateRowPosition(structure, 240)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ExportOptionsControls(options: ExportOptions, onChange: (ExportOptions) -> Unit, jpegRequired: Boolean = false,
    hasMotion: Boolean = false, hasPortrait: Boolean = false, showLiveOption: Boolean = true, showPortraitOption: Boolean = true,
    avifRequired: Boolean = false, editMetadata: Boolean = false, enabled: Boolean = true) {
    var expanded by remember { mutableStateOf(false) }
    val supportedFormats=remember { ExportFormat.entries.filter(ImageEncoderSupport::supports) }
    val motionEnabled = LocalPhotoMotionEnabled.current
    val layout = ExportRowStructure(options)
    val row = Modifier.animateExportRow(layout)
    LaunchedEffect(enabled) { if (!enabled) expanded = false }
    ExposedDropdownMenuBox(expanded, { expanded = enabled && it }) {
        OutlinedTextField(options.format.name, {}, readOnly = true, enabled = enabled, label = { Text(stringResource(R.string.export_format)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled))
        ExposedDropdownMenu(expanded, { expanded = false }) {
            ExportFormat.entries.forEach { format ->
                DropdownMenuItem(text = { Text(format.name) },
                    enabled = enabled && (!jpegRequired || format != ExportFormat.PNG) &&
                        format in supportedFormats &&
                        (!avifRequired || format in setOf(ExportFormat.AVIF, ExportFormat.HEIC)) &&
                        (!hasPortrait || format==(if(options.applePortrait)ExportFormat.HEIC else ExportFormat.JPEG)) &&
                        (!options.appleStyle || format==ExportFormat.HEIC) &&
                        (!hasMotion || format==ExportFormat.JPEG || format==ExportFormat.HEIC) &&
                        (format != ExportFormat.HEIC || Build.VERSION.SDK_INT >= 28) &&
                        (format != ExportFormat.AVIF || Build.VERSION.SDK_INT >= 34) &&
                        (!avifRequired || format==ExportFormat.AVIF || format==ExportFormat.HEIC),
                    onClick = { onChange(options.copy(format = format)); expanded = false })
            }
        }
    }
    ExportOptionHint(options.format !in supportedFormats, R.string.image_encoder_unavailable, row, MaterialTheme.colorScheme.error)
    if(showLiveOption) MetadataSwitch(R.string.live_pair,R.string.live_pair_hint,options.separateLivePhoto, enabled, row) {
        onChange(options.copy(separateLivePhoto=it))
    }
    ExportOptionHint(hasMotion && !options.separateLivePhoto, R.string.motion_gallery_hint, row)
    ExportOptionHint(hasMotion && options.separateLivePhoto && options.appleStyle, R.string.package_style_unsupported, row, MaterialTheme.colorScheme.error)
    if(editMetadata && showPortraitOption && Build.VERSION.SDK_INT>=34 && ExportFormat.HEIC in supportedFormats) MetadataSwitch(R.string.apple_portrait,R.string.apple_portrait_hint,options.applePortrait, enabled, row) {
        onChange(options.copy(applePortrait=it,
            format=if(it)ExportFormat.HEIC else if(hasPortrait)ExportFormat.JPEG else options.format))
    }
    if(editMetadata && ExportFormat.HEIC in supportedFormats && Build.VERSION.SDK_INT>=28) MetadataSwitch(R.string.apple_style,R.string.apple_style_hint,options.appleStyle, enabled, row) {
        // HEIC cannot carry the Xiaomi tail, so enabling the style pulls in the depth
        // conversion when the photo has one; motion stays embedded either way.
        onChange(options.copy(appleStyle=it,
            appleStyle3=it && options.appleStyle3,
            applePortrait=options.applePortrait || (it && hasPortrait),
            format=if(it)ExportFormat.HEIC else options.format))
    }
    if(editMetadata && options.appleStyle && ExportFormat.HEIC in supportedFormats && Build.VERSION.SDK_INT>=28)
        MetadataSwitch(R.string.apple_style3,R.string.apple_style3_hint,options.appleStyle3, enabled, row) {
            // The native contract requires the 2023 styles item to coexist with
            // texture styles, so enabling it pulls the plain style along.
            onChange(options.copy(appleStyle3=it, appleStyle=it || options.appleStyle,
                applePortrait=options.applePortrait || (it && hasPortrait),
                format=if(it)ExportFormat.HEIC else options.format))
        }
    ExportOptionHint(options.format == ExportFormat.HEIC, R.string.heic_sdr_hint, row)
    ExportOptionHint(options.format == ExportFormat.HEIC && hasMotion && !options.separateLivePhoto, R.string.heic_motion_hint, row)
    AnimatedVisibility(visible = options.format != ExportFormat.PNG,
        modifier = row,
        enter = fadeIn(tween(PhotoMotionTokens.reducedFadeMillis)),
        exit = fadeOut(tween(if (motionEnabled) 72 else PhotoMotionTokens.reducedFadeMillis))) {
        Column(Modifier.fillMaxWidth()) {
        val label=stringResource(R.string.encoding_quality)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.value_percent,options.jpegQuality),style=MaterialTheme.typography.labelLarge)
        }
        Slider(options.jpegQuality.toFloat(),{ if (options.format != ExportFormat.PNG) onChange(options.copy(jpegQuality=it.roundToInt())) },
            enabled = enabled && options.format != ExportFormat.PNG,
            valueRange=0f..100f,steps=99,modifier=Modifier.fillMaxWidth().semantics { contentDescription=label })
        }
    }
    if (editMetadata) {
        MetadataSwitch(R.string.keep_metadata,R.string.keep_metadata_hint,options.keepExif, enabled, row) { onChange(options.copy(keepExif=it)) }
        MetadataSwitch(R.string.keep_location,R.string.keep_location_hint,options.keepLocation, enabled, row) { onChange(options.copy(keepLocation=it)) }
        MetadataSwitch(R.string.keep_capture_time,R.string.keep_capture_time_hint,options.keepCaptureTime, enabled, row) { onChange(options.copy(keepCaptureTime=it)) }
    }
}

@Composable
private fun ExportOptionHint(visible: Boolean, resource: Int, modifier: Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val motion = LocalPhotoMotionEnabled.current
    AnimatedVisibility(visible, modifier,
        enter = fadeIn(tween(PhotoMotionTokens.reducedFadeMillis)),
        exit = fadeOut(tween(if (motion) 72 else PhotoMotionTokens.reducedFadeMillis))) {
        Text(stringResource(resource), style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun MetadataSwitch(label: Int, hint: Int, checked: Boolean, enabled: Boolean, modifier: Modifier,
    onChange: (Boolean) -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min=64.dp).toggleable(checked,enabled=enabled,role=Role.Switch,onValueChange=onChange),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(label),style=MaterialTheme.typography.bodyLarge)
            Text(stringResource(hint),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked,onCheckedChange=null,enabled=enabled)
    }
}

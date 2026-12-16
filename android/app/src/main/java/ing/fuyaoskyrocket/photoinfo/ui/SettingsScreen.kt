package ing.fuyaoskyrocket.photoinfo.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.photoinfo.domain.model.EditorSettings
import ing.fuyaoskyrocket.photoinfo.domain.model.PhotoSharing
import ing.fuyaoskyrocket.photoinfo.domain.model.PhotoFeature
import ing.fuyaoskyrocket.photoinfo.domain.model.StartPage
import ing.fuyaoskyrocket.photoinfo.ui.components.ExportOptionsControls
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.*
import ing.fuyaoskyrocket.ui.LocalAppMotionEnabled
import androidx.compose.ui.graphics.vector.ImageVector
import ing.fuyaoskyrocket.photoinfo.BuildConfig
import ing.fuyaoskyrocket.ui.R as UiR
import androidx.compose.ui.res.vectorResource
import ing.fuyaoskyrocket.ui.AppUiTheme
import ing.fuyaoskyrocket.ui.app.*
import ing.fuyaoskyrocket.ui.component.*

internal const val CategoryRoute = "photo-settings/{category}"

@Composable
internal fun photoAbout(): About {
    val project = "https://github.com/skyrocketingHong/FuyaoPhotos"
    val license = stringResource(UiR.string.fuyao_project_license)
    return About(
        description = stringResource(R.string.about_summary),
        author = "扶摇skyrocketing",
        version = stringResource(R.string.about_version, BuildConfig.MARKETING_VERSION,
            BuildConfig.BUILD_NUMBER, BuildConfig.BUILD_TYPE),
        projectUrl = project,
        features = listOf(
            AppRow.Info("metadata", stringResource(R.string.photo_metadata_title), stringResource(R.string.photo_metadata_description)),
            AppRow.Info("colors", stringResource(R.string.colors_title), stringResource(R.string.colors_description)),
        ),
        usage = listOf(
            AppRow.Info("cards", stringResource(R.string.photo_cards_title),
                stringResource(R.string.empty_hint, ing.fuyaoskyrocket.photoinfo.domain.session.PhotoEditSnapshot.MAX_PHOTOS)),
        ),
        credits = listOf(
            Credit("Fuyao Color", stringResource(R.string.about_colors_credit),
                "https://github.com/skyrocketingHong/FuyaoColorPicker"),
        ),
        loadLibraries = { listOf(
            LibraryNotice("Fuyao Photos", license, licenses = mapOf("AGPL-3.0-only" to "$project/blob/main/LICENSE")),
        ) },
    )
}

internal enum class SettingsCategory(@StringRes val label: Int, @StringRes val description: Int, @DrawableRes val icon: Int) {
    CARDS(R.string.photo_cards_title, R.string.settings_cards_description, R.drawable.ic_photo_add),
    METADATA(R.string.section_metadata, R.string.settings_metadata_description, R.drawable.ic_info),
    EXPORT(R.string.export_defaults, R.string.settings_export_description, R.drawable.ic_export),
    LENSES(R.string.lens_settings, R.string.settings_lenses_description, R.drawable.ic_photo_info),
    WORKSPACE(R.string.workspace_header, R.string.settings_workspace_description, R.drawable.ic_settings),
}

@Composable
internal fun SettingsScreen(settings: EditorSettings, hasPhoto: Boolean, shared: SettingsScope,
    category: SettingsCategory?, onOpen: (SettingsCategory) -> Unit, onBack: () -> Unit,
    enabled: Boolean = true, onManageLenses: () -> Unit,
    onUpdate:((EditorSettings)->EditorSettings)->Unit,onApplyAuthor:()->Unit) {
    var author by rememberSaveable { mutableStateOf(settings.defaultAuthor) }
    var mainFocal by rememberSaveable { mutableStateOf(settings.fallbackMainFocal) }
    val geocode = settings.resolvePhotoLocation
    val preferLensPixelCount = settings.preferLensPixelCount
    val exportDefaults = settings.exportDefaults
    val hevcEncoder = settings.hevcEncoder
    val workspace = settings.workspace
    val startPage = workspace.startPage
    val sharing = workspace.sharing
    val validMainFocal = settings.copy(fallbackMainFocal = mainFocal).validFocal
    var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategory.CARDS) }
    val motionEnabled = LocalAppMotionEnabled.current

    @Composable fun categoryContent(category: SettingsCategory, canEdit: () -> Boolean = { enabled }) {
        val pad = Modifier.fillMaxWidth().padding(horizontal = AppUiTheme.spacing.paneOuterInset + 16.dp, vertical = 12.dp)
        FuyaoText(stringResource(category.description), pad, style = AppUiTheme.textStyles.body, color = AppUiTheme.palette.muted)
        when(category) {
            SettingsCategory.WORKSPACE -> FuyaoSettingsGroup("") {
                SettingsChoiceRow(stringResource(R.string.workspace_startup), startPage,
                    StartPage.entries.associateWith { stringResource(when(it) {
                        StartPage.MAP -> R.string.photo_map_title; StartPage.EDITOR -> R.string.photo_cards_title
                        StartPage.METADATA -> R.string.photo_metadata_title; StartPage.COLORS -> R.string.colors_title
                    }) }, enabled = enabled) { value ->
                        if (canEdit()) onUpdate { it.copy(workspace = it.workspace.copy(startPage = value)) }
                    }
                SettingsChoiceRow(stringResource(R.string.workspace_sharing), sharing,
                    PhotoSharing.entries.associateWith { stringResource(when(it) {
                        PhotoSharing.ALL -> R.string.workspace_sharing_all; PhotoSharing.INDEPENDENT -> R.string.workspace_sharing_none
                        PhotoSharing.PARTIAL -> R.string.workspace_sharing_partial
                    }) }, enabled = enabled) { value ->
                        if (canEdit()) onUpdate { it.copy(workspace = it.workspace.copy(sharing = value)) }
                    }
                AnimatedVisibility(visible = sharing == PhotoSharing.PARTIAL,
                    enter = if (motionEnabled) fadeIn(tween(180)) + expandVertically(tween(200)) else EnterTransition.None,
                    exit = if (motionEnabled) fadeOut(tween(120)) + shrinkVertically(tween(180)) else ExitTransition.None) {
                Column {
                PhotoFeature.entries.forEach { feature ->
                    val selected = feature in workspace.sharedFeatures
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min=48.dp).toggleable(selected, enabled = enabled && sharing == PhotoSharing.PARTIAL, role=Role.Checkbox,
                        onValueChange={ checked -> if (canEdit()) onUpdate {
                            it.copy(workspace = it.workspace.copy(sharedFeatures = if (checked)
                                it.workspace.sharedFeatures + feature else it.workspace.sharedFeatures - feature))
                        } }),
                        verticalAlignment=Alignment.CenterVertically) {
                        Text(stringResource(when(feature) {
                            PhotoFeature.CARDS -> R.string.photo_cards_title; PhotoFeature.METADATA -> R.string.photo_metadata_title
                            PhotoFeature.COLORS -> R.string.colors_title
                        }), Modifier.weight(1f))
                        FuyaoCheckbox(selected, onCheckedChange=null, enabled=enabled)
                    }
                }
                }
                }
                FuyaoText(stringResource(R.string.workspace_sharing_hint), Modifier.padding(16.dp),
                    style = AppUiTheme.textStyles.metadata, color = AppUiTheme.palette.muted)
            }
            SettingsCategory.CARDS -> FuyaoSettingsGroup("") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    FuyaoFormField(author, { value -> if (canEdit() && value.length <= 512) {
                        author = value
                        onUpdate { it.copy(defaultAuthor = value) }
                    } }, Modifier.fillMaxWidth(), enabled = enabled,
                        label = stringResource(R.string.field_author), maxLines = 3,
                        supportingText = stringResource(R.string.default_author_hint))
                    FuyaoTextButton(stringResource(R.string.apply_author_to_photo), {
                        if (canEdit()) onApplyAuthor()
                    }, enabled = enabled && hasPhoto)
                }
                FuyaoSwitchPreference(stringResource(R.string.prefer_lens_pixel_count), preferLensPixelCount,
                    { value -> if (canEdit()) onUpdate { it.copy(preferLensPixelCount = value) } },
                    summary = stringResource(R.string.prefer_lens_pixel_count_hint), enabled = enabled)
            }
            SettingsCategory.EXPORT -> FuyaoSettingsGroup("") {
                ExportOptionsControls(exportDefaults, { value ->
                    if (canEdit()) onUpdate { it.copy(exportDefaults = value.photoSave()) }
                }, enabled = enabled)
                FuyaoText(stringResource(R.string.export_defaults_hint), Modifier.padding(16.dp),
                    style = AppUiTheme.textStyles.metadata, color = AppUiTheme.palette.muted)
                val x265 = ing.fuyaoskyrocket.photoinfo.platform.HevcEncoders.x265Available
                FuyaoSwitchPreference(stringResource(R.string.hevc_encoder),
                    hevcEncoder == ing.fuyaoskyrocket.photoinfo.platform.HevcEncoderKind.X265,
                    { value -> if (canEdit() && x265) onUpdate { it.copy(hevcEncoder = if (value)
                        ing.fuyaoskyrocket.photoinfo.platform.HevcEncoderKind.X265
                        else ing.fuyaoskyrocket.photoinfo.platform.HevcEncoderKind.PLATFORM) } },
                    summary = stringResource(if (x265) R.string.hevc_encoder_hint else R.string.hevc_encoder_unavailable),
                    enabled = enabled && x265)
            }
            SettingsCategory.METADATA -> FuyaoSettingsGroup("") {
                FuyaoSwitchPreference(stringResource(R.string.resolve_location), geocode,
                    { value -> if (canEdit()) onUpdate { it.copy(resolvePhotoLocation = value) } },
                    summary = stringResource(R.string.resolve_location_hint), enabled = enabled)
            }
            SettingsCategory.LENSES -> FuyaoSettingsGroup("") {
                val label = stringResource(R.string.manage_lenses, settings.lenses.size)
                if (enabled) FuyaoNavigationPreference(label, { if (canEdit()) onManageLenses() },
                    materialIcon = ImageVector.vectorResource(R.drawable.ic_photo_info))
                else FuyaoPreference(label)
                FuyaoFormField(mainFocal,{ value -> if(canEdit() && value.length<=12) {
                    mainFocal=value
                    if (settings.copy(fallbackMainFocal=value).validFocal) onUpdate { it.copy(fallbackMainFocal=value) }
                } },Modifier.fillMaxWidth().padding(16.dp), enabled=enabled,
                    label = stringResource(R.string.main_focal),
                    placeholder = stringResource(R.string.focal_example),
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),
                    isError=!validMainFocal,
                    supportingText = stringResource(if(validMainFocal)R.string.main_focal_hint else R.string.main_focal_error))
            }
        }
    }

    @Composable fun overview(modifier: Modifier, open: (SettingsCategory) -> Unit) {
        Box(modifier) {
            FuyaoSettingsPage(stringResource(R.string.settings)) {
                FuyaoSettingsGroup(stringResource(R.string.app_name)) {
                    SettingsCategory.entries.forEach { option ->
                        FuyaoNavigationPreference(stringResource(option.label), { open(option) },
                            materialIcon = ImageVector.vectorResource(option.icon))
                    }
                }
                shared.Content()
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    FuyaoAdaptivePage(PaddingValues(0.dp), leadingPaneWidth = 340.dp,
        single = { modifier ->
            if (category == null) overview(modifier, onOpen)
            else Box(modifier) {
                FuyaoSettingsPage(stringResource(category.label), onBack) { categoryContent(category) }
            }
        },
        leading = { modifier ->
            overview(modifier) {
                if (category == null) selectedCategory = it else onOpen(it)
            }
        },
        trailing = { modifier ->
            val active = category ?: selectedCategory
            Box(modifier) {
                key(active) { FuyaoSettingsPage(stringResource(active.label)) { categoryContent(active) } }
            }
        })
}

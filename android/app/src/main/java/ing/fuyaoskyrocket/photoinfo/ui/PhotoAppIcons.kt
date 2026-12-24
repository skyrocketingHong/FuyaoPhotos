package ing.fuyaoskyrocket.photoinfo.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.ui.AppIconOption

internal object PhotoLauncherAliases {
    const val Default = "ing.fuyaoskyrocket.photoinfo.LauncherDefault"
    const val Tangerine = "ing.fuyaoskyrocket.photoinfo.LauncherTangerine"
    const val Obsidian = "ing.fuyaoskyrocket.photoinfo.LauncherObsidian"
    const val Monet = "ing.fuyaoskyrocket.photoinfo.LauncherMonet"
    const val Classic = "ing.fuyaoskyrocket.photoinfo.LauncherClassic"

    val all = listOf(Default, Tangerine, Obsidian, Monet, Classic)
}

@Composable
internal fun photoAppIcons(): List<AppIconOption> = listOf(
    AppIconOption(
        id = "ceramic",
        aliasName = PhotoLauncherAliases.Default,
        label = stringResource(R.string.app_icon_ceramic_label),
        previewRes = R.mipmap.ic_launcher,
        summary = stringResource(R.string.app_icon_ceramic_summary),
        isDefault = true,
    ),
    AppIconOption(
        id = "tangerine",
        aliasName = PhotoLauncherAliases.Tangerine,
        label = stringResource(R.string.app_icon_tangerine_label),
        previewRes = R.mipmap.ic_launcher_tangerine,
        summary = stringResource(R.string.app_icon_tangerine_summary),
    ),
    AppIconOption(
        id = "obsidian",
        aliasName = PhotoLauncherAliases.Obsidian,
        label = stringResource(R.string.app_icon_obsidian_label),
        previewRes = R.mipmap.ic_launcher_obsidian,
        summary = stringResource(R.string.app_icon_obsidian_summary),
    ),
    AppIconOption(
        id = "monet",
        aliasName = PhotoLauncherAliases.Monet,
        label = stringResource(R.string.app_icon_monet_label),
        previewRes = R.mipmap.ic_launcher_monet,
        summary = stringResource(R.string.app_icon_monet_summary),
    ),
    AppIconOption(
        id = "classic",
        aliasName = PhotoLauncherAliases.Classic,
        label = stringResource(R.string.app_icon_classic_label),
        previewRes = R.mipmap.ic_launcher_classic,
        summary = stringResource(R.string.app_icon_classic_summary),
    ),
)

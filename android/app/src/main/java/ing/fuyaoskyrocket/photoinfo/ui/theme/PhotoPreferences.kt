package ing.fuyaoskyrocket.photoinfo.ui.theme

import ing.fuyaoskyrocket.photoinfo.domain.model.*
import ing.fuyaoskyrocket.ui.*

internal val photoThemes = ThemeCatalog()

/** Legacy workspace preferences are fallbacks until the user changes the corresponding shared setting. */
internal fun WorkspaceSettings.appearanceDefaults() = Appearance(
    mode = DisplayMode.valueOf(appearance.name), systemFont = false, pureBlack = pureBlackTheme,
    glass = glassNavigation, blur = blurNavigation, transparentBar = blurNavigation && !glassNavigation,
    accent = if (dynamicTheme) Accent.Default else Accent.Indigo,
    customSeed = if (dynamicTheme) null else themeSeed.toInt(),
    palette = when (themePalette) {
        ThemePalette.TONAL_SPOT -> Palette.Tonal
        ThemePalette.NEUTRAL -> Palette.Neutral
        ThemePalette.VIBRANT -> Palette.Vibrant
        ThemePalette.EXPRESSIVE -> Palette.Expressive
        ThemePalette.RAINBOW -> Palette.Rainbow
        ThemePalette.FRUIT_SALAD -> Palette.FruitSalad
        ThemePalette.MONOCHROME -> Palette.Monochrome
        ThemePalette.FIDELITY -> Palette.Fidelity
        ThemePalette.CONTENT -> Palette.Content
    },
    colorSpec = if (themeColorSpec == ThemeColorSpec.SPEC_2025) ColorSpecVersion.V2025 else ColorSpecVersion.V2021,
    contrast = when (themeContrast) {
        ThemeContrast.STANDARD -> ColorContrast.Standard
        ThemeContrast.MEDIUM -> ColorContrast.Medium
        ThemeContrast.HIGH -> ColorContrast.High
    },
    backAnimation = when (predictiveBackStyle) {
        PredictiveBackStyle.NONE -> BackAnimation.Disabled
        PredictiveBackStyle.SCALE -> BackAnimation.Scale
        PredictiveBackStyle.SLIDE -> BackAnimation.Parallax
        else -> BackAnimation.Android
    },
)

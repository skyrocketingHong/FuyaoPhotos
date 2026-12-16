package ing.fuyaoskyrocket.photoinfo

import ing.fuyaoskyrocket.photoinfo.domain.model.*
import ing.fuyaoskyrocket.photoinfo.ui.theme.appearanceDefaults
import ing.fuyaoskyrocket.ui.*
import org.junit.Assert.*
import org.junit.Test

class PhotoThemeTest {
    @Test fun legacyPalettesReachDistinctSharedPalettes() {
        val mapped = ThemePalette.entries.map { WorkspaceSettings(themePalette = it).appearanceDefaults().palette }
        assertEquals(ThemePalette.entries.size, mapped.distinct().size)
    }

    @Test fun manualSeedAndContrastSurviveMigration() {
        val input = WorkspaceSettings(dynamicTheme = false, themeSeed = 0xFF006F6B, themeContrast = ThemeContrast.HIGH)
        val migrated = input.appearanceDefaults()
        assertEquals(input.themeSeed.toInt(), migrated.customSeed)
        assertEquals(ColorContrast.High, migrated.contrast)
        assertNull(input.copy(dynamicTheme = true).appearanceDefaults().customSeed)
    }

    @Test fun preservingBlackModeDoesNotForceDarkMode() {
        val value = WorkspaceSettings(appearance = AppAppearance.LIGHT, pureBlackTheme = true).appearanceDefaults()
        assertEquals(DisplayMode.LIGHT, value.mode)
        assertTrue(value.pureBlack)
    }
}

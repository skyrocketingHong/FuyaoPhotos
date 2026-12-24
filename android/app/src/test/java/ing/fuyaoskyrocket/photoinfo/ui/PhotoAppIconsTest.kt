package ing.fuyaoskyrocket.photoinfo.ui

import ing.fuyaoskyrocket.ui.AppIconOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoAppIconsTest {

    @Test
    fun launcherAliasesAreUniqueAndFullyQualified() {
        val aliases = PhotoLauncherAliases.all
        assertEquals(5, aliases.size)
        assertEquals(aliases.size, aliases.distinct().size)
        assertTrue(aliases.all { it.startsWith("ing.fuyaoskyrocket.photoinfo.Launcher") })
    }

    @Test
    fun appIconOptionsValidateWithFuyaoUi() {
        val options = listOf(
            AppIconOption("ceramic", PhotoLauncherAliases.Default, "Rangefinder Ceramic", 1, isDefault = true),
            AppIconOption("tangerine", PhotoLauncherAliases.Tangerine, "Tangerine Shutter", 2),
            AppIconOption("obsidian", PhotoLauncherAliases.Obsidian, "Obsidian Camera", 3),
            AppIconOption("monet", PhotoLauncherAliases.Monet, "Dynamic Monet", 4),
            AppIconOption("classic", PhotoLauncherAliases.Classic, "Classic", 5),
        )
        assertEquals(PhotoLauncherAliases.all, options.map { it.aliasName })
        assertEquals(1, options.count { it.isDefault })
        assertEquals(PhotoLauncherAliases.all.size, options.map { it.id }.distinct().size)
    }
}

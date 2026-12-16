package ing.fuyaoskyrocket.photoinfo

import ing.fuyaoskyrocket.ui.*
import ing.fuyaoskyrocket.ui.glass.FuyaoGlassNavigation
import ing.fuyaoskyrocket.photoinfo.ui.theme.*
import androidx.compose.runtime.CompositionLocalProvider
import android.os.Bundle
import android.content.Context
import ing.fuyaoskyrocket.ui.component.fuyaoLanguageContext
import android.content.Intent
import androidx.activity.viewModels
import ing.fuyaoskyrocket.photoinfo.presentation.EditorViewModel
import ing.fuyaoskyrocket.photoinfo.platform.PhotoIntents
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import ing.fuyaoskyrocket.photoinfo.platform.enableFuyaoEdgeToEdge
import ing.fuyaoskyrocket.photoinfo.ui.EditorScreen

class MainActivity : ComponentActivity() {
    private val editor: EditorViewModel by viewModels()
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.fuyaoLanguageContext())

    override fun onCreate(savedInstanceState: Bundle?) {
        val store = getSharedPreferences("app_theme", MODE_PRIVATE)
        FuyaoSplashScreen(if (savedInstanceState == null) LaunchDuration.read(store) else 0)
        super.onCreate(savedInstanceState)
        enableFuyaoEdgeToEdge()
        if (savedInstanceState == null) receivePhotos(intent)
        setContent {
            val defaults = editor.state.settings.workspace.appearanceDefaults()
            FuyaoAppearanceHost(store, photoThemes, defaults) { _, change ->
                FuyaoSystemBars(window)
                CompositionLocalProvider(LocalPhotoMotionEnabled provides LocalAppMotionEnabled.current) {
                    FuyaoGlassNavigation { bar ->
                        EditorScreen(vm = editor, glassBar = bar, onAppearance = change, onExit = ::finishAndRemoveTask)
                    }
                }
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receivePhotos(intent)
    }
    private fun receivePhotos(intent: Intent) {
        try { PhotoIntents.sharedImages(intent)?.let(editor::receiveSharedPhotos) }
        catch (_: RuntimeException) { editor.reportExternalError(R.string.shared_photo_invalid) }
    }
}

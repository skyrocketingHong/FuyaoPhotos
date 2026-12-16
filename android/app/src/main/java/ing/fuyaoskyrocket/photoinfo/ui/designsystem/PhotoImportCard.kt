package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.ui.component.FuyaoButton
import ing.fuyaoskyrocket.ui.component.FuyaoOutlinedButton

@Composable
fun PhotoImportCard(description: String, @DrawableRes icon: Int, busy: Boolean,
                    onGallery: () -> Unit, onFiles: () -> Unit, onCamera: (() -> Unit)? = null) {
    val slot = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    FuyaoPageIntro(description, icon, actionsInSeparateColumn = true) {
        FuyaoButton(stringResource(R.string.from_gallery), onGallery,
            slot.semantics { liveRegion = LiveRegionMode.Polite }, enabled = !busy,
            busyLabel = if (busy) stringResource(R.string.importing_photos) else null)
        FuyaoOutlinedButton(stringResource(R.string.from_file), onFiles, slot, enabled = !busy)
        if (onCamera != null) FuyaoOutlinedButton(stringResource(R.string.colors_camera), onCamera, slot, enabled = !busy)
    }
}

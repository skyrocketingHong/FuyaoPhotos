package ing.fuyaoskyrocket.photoinfo.ui.map

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.FuyaoScaffold
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.FuyaoFormPage
import ing.fuyaoskyrocket.photoinfo.ui.designsystem.FuyaoPageIntro

@Composable
fun PhotoMapScreen(modifier: Modifier = Modifier, onOpenMetadata: () -> Unit) {
    FuyaoScaffold(title = stringResource(R.string.photo_map_title), modifier = modifier) { padding ->
        FuyaoFormPage(padding) {
            FuyaoPageIntro(stringResource(R.string.photo_map_reserved_body),R.drawable.ic_map) {
                ing.fuyaoskyrocket.ui.component.FuyaoTonalButton(
                    stringResource(R.string.photo_metadata_title), onOpenMetadata, Modifier.fillMaxWidth())
            }
        }
    }
}

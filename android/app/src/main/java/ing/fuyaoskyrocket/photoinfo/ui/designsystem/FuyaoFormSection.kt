package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import androidx.compose.foundation.layout.*
import ing.fuyaoskyrocket.ui.component.FuyaoCard
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun FuyaoFormSection(title: String? = null, description: String? = null, modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(FuyaoSpacing.cardInset),
    verticalSpacing: Dp = FuyaoSpacing.compact,
    content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(FuyaoSpacing.small)) {
        if (title != null) SectionHeading(title, description, Modifier.padding(horizontal = FuyaoSpacing.cardInset))
        FuyaoCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(verticalSpacing), content = content)
        }
    }
}

package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ing.fuyaoskyrocket.ui.motion.MotionPanel

@Composable
fun FuyaoPrimaryTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier) {
    ing.fuyaoskyrocket.ui.FuyaoTabs(labels, selected, onSelect, modifier)
}

@Composable
internal fun FuyaoTabPanel(selected: Int, modifier: Modifier = Modifier, content: @Composable (Int, Boolean) -> Unit) {
    MotionPanel(selected, modifier, tabIndex = { it }, content = content)
}

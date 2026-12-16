package ing.fuyaoskyrocket.photoinfo.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ing.fuyaoskyrocket.ui.component.AppPreferenceOption
import ing.fuyaoskyrocket.ui.component.FuyaoChoicePreference
import ing.fuyaoskyrocket.ui.component.FuyaoPreference

@Composable
internal fun <T : Any> SettingsChoiceRow(
    title: String, selected: T, options: Map<T, String>, modifier: Modifier = Modifier,
    enabled: Boolean = true, onSelect: (T) -> Unit,
) {
    if (enabled && selected in options) {
        FuyaoChoicePreference(title, selected, options.map { AppPreferenceOption(it.key, it.value) },
            { value, _ -> if (value in options) onSelect(value) }, modifier)
    } else FuyaoPreference(title, modifier, summary = options[selected])
}

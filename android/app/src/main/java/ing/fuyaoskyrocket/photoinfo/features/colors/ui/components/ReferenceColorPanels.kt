package ing.fuyaoskyrocket.photoinfo.features.colors.ui.components

import ing.fuyaoskyrocket.ui.component.FuyaoValueTable
import ing.fuyaoskyrocket.ui.component.ValueItem
import ing.fuyaoskyrocket.ui.component.FuyaoColorSample
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.photoinfo.features.colors.domain.model.SampledColor
import java.util.Locale

@Composable
internal fun CssNamedColorContent(sampledColor: SampledColor?, modifier: Modifier = Modifier) {
    val match = sampledColor?.representations?.cssNamedColor
    val status = when {
        match == null -> stringResource(R.string.cp_css_name_keyword_label)
        match.isExact -> stringResource(R.string.cp_css_name_exact)
        else -> stringResource(
            R.string.cp_css_name_nearest,
            String.format(Locale.US, "%.4f", match.deltaEOk),
        )
    }
    val names = match?.names?.joinToString(" / ").orEmpty()
    FuyaoValueTable(
        items = listOf(
            ValueItem(stringResource(R.string.cp_color_value_hex), match?.color?.hex),
            ValueItem(stringResource(R.string.cp_color_value_rgb), match?.color?.rgbComponents),
        ),
        modifier = modifier,
        header = {
            FuyaoColorSample(
                color = match?.color?.argb?.let { Color(it) },
                title = names,
                subtitle = status,
            )
        },
    )
}

@Composable
internal fun RalValueContent(sampledColor: SampledColor?, modifier: Modifier = Modifier) {
    val match = sampledColor?.match
    FuyaoValueTable(
        items = listOf(
            ValueItem(stringResource(R.string.cp_color_value_hex), match?.hex),
            ValueItem(stringResource(R.string.cp_color_value_rgb), match?.rgbComponents),
        ),
        modifier = modifier,
        header = {
            FuyaoColorSample(
                color = match?.let { Color(it.red, it.green, it.blue) },
                title = match?.let { stringResource(R.string.cp_ral_code, it.code) }.orEmpty(),
                subtitle = match?.name.orEmpty(),
            )
        },
    )
}

package ing.fuyaoskyrocket.photoinfo.ui.components

import androidx.compose.material3.rememberSliderState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ing.fuyaoskyrocket.photoinfo.R
import ing.fuyaoskyrocket.photoinfo.ui.theme.LocalPhotoMotionEnabled

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun CardStyleSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    referenceValue: Float,
    label: String,
    valueText: String,
    maxValueText: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val markerOuter = MaterialTheme.colorScheme.onSurface
    val markerInner = MaterialTheme.colorScheme.surface
    val referenceFraction = ((referenceValue - valueRange.start) /
        (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    val span = valueRange.endInclusive - valueRange.start
    val atMinimum = value <= valueRange.start + span * 0.001f
    val atMaximum = value >= valueRange.endInclusive - span * 0.001f
    val motionEnabled = LocalPhotoMotionEnabled.current
    val minScale by animateFloatAsState(if (atMinimum) 1.12f else 1f,
        spring(stiffness = 900f), label = "slider min emphasis")
    val maxScale by animateFloatAsState(if (atMaximum) 1.12f else 1f,
        spring(stiffness = 900f), label = "slider max emphasis")
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_minus), null,
            Modifier.size(20.dp).scale(if (motionEnabled) minScale else 1f),
            tint = if (atMinimum) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        val slider = rememberSliderState(value, 0, valueRange)
        slider.value = value
        Slider(
            state = slider,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).semantics {
                contentDescription = label
                stateDescription = valueText
            },
            enabled = enabled,
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    enabled = enabled,
                    drawStopIndicator = null,
                    modifier = Modifier.drawWithContent {
                        drawContent()
                        val x = if (layoutDirection == LayoutDirection.Rtl) 1f - referenceFraction else referenceFraction
                        val center = Offset(size.width * x, size.height / 2f)
                        drawCircle(markerOuter, radius = 4.dp.toPx(), center = center)
                        drawCircle(markerInner, radius = 2.dp.toPx(), center = center)
                    },
                )
            },
        )
        Spacer(Modifier.width(4.dp))
        Icon(painterResource(R.drawable.ic_plus), null,
            Modifier.size(20.dp).scale(if (motionEnabled) maxScale else 1f),
            tint = if (atMaximum) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant)
        // The slot reserves the widest formatted value so a changing digit count never
        // moves the track endpoints; only a font or window change re-lays it out.
        Box(Modifier.padding(start = 8.dp), contentAlignment = Alignment.CenterEnd) {
            Text(maxValueText, Modifier.alpha(0f).clearAndSetSemantics { },
                style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            Text(valueText, Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

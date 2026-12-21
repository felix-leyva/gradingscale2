package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_slider_cd
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightCriterionItem
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Weight slider in the criterion's swatch colour; values above the locked maximum are clamped, never rejected. */
@Composable
internal fun CriterionWeightSlider(
    item: WeightCriterionItem,
    displayName: String,
    swatchColor: Color,
    onSliderChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sliderDescription = stringResource(Res.string.rubric_weights_slider_cd, displayName, item.weightPercent)
    Slider(
        value = item.weightPercent.toFloat(),
        onValueChange = { rawValue ->
            onSliderChange(rawValue.roundToInt().coerceIn(0, item.maxAllowedPercent))
        },
        valueRange = 0f..100f,
        enabled = item.canChange,
        colors = SliderDefaults.colors(
            thumbColor = swatchColor,
            activeTrackColor = swatchColor,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
        modifier = modifier.semantics { contentDescription = sliderDescription },
    )
}

@Preview
@Composable
private fun CriterionWeightSliderPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        CriterionWeightSlider(
            item = WeightCriterionItem(
                id = "grammar",
                name = "Grammar",
                weightPercent = 40,
                weightFraction = 0.40,
                fieldText = "40",
                isLocked = false,
                canChange = true,
                isSoleUnlocked = false,
                showSoleUnlockedNote = false,
                canToggleLock = true,
                maxAllowedPercent = 75,
                lockedOthersPercent = 25,
                isFocused = false,
                feedback = null,
            ),
            displayName = "Grammar",
            swatchColor = MaterialTheme.rubricColors.criterionColor(1),
            onSliderChange = {},
        )
    }
}

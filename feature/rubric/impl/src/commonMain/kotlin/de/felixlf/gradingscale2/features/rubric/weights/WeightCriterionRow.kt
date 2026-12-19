package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_slider_cd
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightCriterionItem
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightFieldFeedback
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Borderless adaptive criterion weight row rendering either the stacked Phone layout or
 * single-line Desktop layout with raised focus highlight and inline feedback note.
 */
@Composable
internal fun WeightCriterionRow(
    item: WeightCriterionItem,
    swatchColor: Color,
    layout: CriteriaTreeLayout = CriteriaTreeLayout.Phone,
    onFocus: () -> Unit = {},
    onSliderChange: (Int) -> Unit = {},
    onFieldTextChange: (String) -> Unit = {},
    onFieldCommit: () -> Unit = {},
    onToggleLock: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    val rubricColors = MaterialTheme.rubricColors
    val nameMissingLabel = stringResource(Res.string.rubric_criteria_name_missing)
    val isNameBlank = item.name.isBlank()
    val displayName = item.name.trim().ifEmpty { nameMissingLabel }

    val swatch: @Composable () -> Unit = {
        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(swatchColor))
    }
    val label: @Composable (Modifier) -> Unit = { labelModifier ->
        Text(
            text = displayName,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isNameBlank) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            maxLines = if (isDesktop) 1 else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = labelModifier,
        )
    }
    val field: @Composable () -> Unit = {
        WeightsPercentageField(
            fieldText = item.fieldText,
            criterionName = displayName,
            enabled = item.canChange,
            isError = item.feedback is WeightFieldFeedback.ImmediateError,
            onTextChange = onFieldTextChange,
            onCommit = onFieldCommit,
            onFocused = onFocus,
        )
    }
    val lockButton: @Composable () -> Unit = {
        WeightCriterionLockButton(
            displayName = displayName,
            isLocked = item.isLocked,
            canToggleLock = item.canToggleLock,
            buttonSize = if (isDesktop) 40.dp else 44.dp,
            onToggleLock = onToggleLock,
        )
    }
    val slider: @Composable (Modifier) -> Unit = { sliderModifier ->
        CriterionWeightSlider(item, displayName, swatchColor, onSliderChange, sliderModifier)
    }
    val note: @Composable (Modifier) -> Unit = { noteModifier ->
        WeightCriterionFeedbackNote(item.feedback, item.showSoleUnlockedNote, noteModifier)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (item.isFocused) rubricColors.raisedCard else Color.Transparent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onFocus)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (isDesktop) {
                DesktopCriterionRowContent(swatch, label, slider, field, lockButton, note)
            } else {
                PhoneCriterionRowContent(swatch, label, slider, field, lockButton, note)
            }
        }
    }
}

@Composable
private fun PhoneCriterionRowContent(
    swatch: @Composable () -> Unit,
    label: @Composable (Modifier) -> Unit,
    slider: @Composable (Modifier) -> Unit,
    field: @Composable () -> Unit,
    lockButton: @Composable () -> Unit,
    note: @Composable (Modifier) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        swatch()
        label(Modifier.weight(1f))
        field()
        lockButton()
    }
    note(Modifier.padding(start = 22.dp))
    slider(Modifier.fillMaxWidth().height(32.dp))
}

@Composable
private fun DesktopCriterionRowContent(
    swatch: @Composable () -> Unit,
    label: @Composable (Modifier) -> Unit,
    slider: @Composable (Modifier) -> Unit,
    field: @Composable () -> Unit,
    lockButton: @Composable () -> Unit,
    note: @Composable (Modifier) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        swatch()
        label(Modifier.width(128.dp))
        slider(Modifier.weight(1f))
        field()
        lockButton()
    }
    note(Modifier.padding(start = 24.dp))
}

@Composable
private fun CriterionWeightSlider(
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

@Composable
private fun WeightCriterionRowPreviewContent(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
) = AppTheme(darkTheme = darkTheme) {
    val rubricColors = MaterialTheme.rubricColors
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WeightCriterionRow(
                item = WeightCriterionItem(
                    id = "conjugation",
                    name = "Conjugation",
                    weightPercent = 50,
                    weightFraction = 0.50,
                    fieldText = "95",
                    isLocked = false,
                    canChange = true,
                    isSoleUnlocked = false,
                    showSoleUnlockedNote = false,
                    canToggleLock = true,
                    maxAllowedPercent = 75,
                    lockedOthersPercent = 25,
                    isFocused = true,
                    feedback = WeightFieldFeedback.ImmediateError(
                        WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25),
                    ),
                ),
                swatchColor = rubricColors.criterionColor(1),
                layout = layout,
            )
            WeightCriterionRow(
                item = WeightCriterionItem(
                    id = "structure",
                    name = "Sentence structure",
                    weightPercent = 50,
                    weightFraction = 0.50,
                    fieldText = "50",
                    isLocked = false,
                    canChange = false,
                    isSoleUnlocked = true,
                    showSoleUnlockedNote = true,
                    canToggleLock = false,
                    maxAllowedPercent = 50,
                    lockedOthersPercent = 50,
                    isFocused = false,
                    feedback = WeightFieldFeedback.Reverted(
                        previousPercent = 50,
                        reason = WeightFieldFeedback.InvalidReason.NotWholeNumberInRange(75),
                    ),
                ),
                swatchColor = rubricColors.criterionColor(2),
                layout = layout,
            )
        }
    }
}

@Preview
@Composable
private fun WeightCriterionRowPhoneLightPreview() {
    WeightCriterionRowPreviewContent(darkTheme = false, layout = CriteriaTreeLayout.Phone)
}

@Preview
@Composable
private fun WeightCriterionRowPhoneDarkPreview() {
    WeightCriterionRowPreviewContent(darkTheme = true, layout = CriteriaTreeLayout.Phone)
}

@Preview(widthDp = 520)
@Composable
private fun WeightCriterionRowDesktopLightPreview() {
    WeightCriterionRowPreviewContent(darkTheme = false, layout = CriteriaTreeLayout.Desktop)
}

@Preview(widthDp = 520)
@Composable
private fun WeightCriterionRowDesktopDarkPreview() {
    WeightCriterionRowPreviewContent(darkTheme = true, layout = CriteriaTreeLayout.Desktop)
}

package de.felixlf.gradingscale2.features.rubric.components.weights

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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_only_unlocked
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_slider_cd
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val ROW_CORNER_RADIUS = 12.dp
private val SWATCH_SIZE = 14.dp
private val SWATCH_CORNER_RADIUS = 4.dp
private val DESKTOP_NAME_WIDTH = 128.dp
private val PHONE_LOCK_SIZE = 44.dp
private val DESKTOP_LOCK_SIZE = 40.dp
private val PHONE_SLIDER_HEIGHT = 28.dp

/**
 * Single sibling criterion editor row: 2-tier vertical on phone, single horizontal row on desktop.
 * Reuses `MaterialTheme.rubricColors.raisedCard` for focus and `warningContainer` for lock pills.
 */
@Composable
internal fun WeightsCriterionRow(
    scope: WeightsEditorScope,
    item: WeightsEditorItemState,
    isOnlyOneUnlocked: Boolean,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit = {},
) {
    val rubricColors = MaterialTheme.rubricColors
    val accentColor = rubricColors.weightsEditorColor(scope, item.index)
    val rowBackground = if (item.isFocused) rubricColors.raisedCard else Color.Transparent
    val displayName = weightsEditorDisplayName(item.name)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ROW_CORNER_RADIUS))
            .background(rowBackground)
            .clickable { onCommand(WeightsEditorCommand.FocusCriterion(item.index)) }
            .semantics { selected = item.isFocused }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (isCompact) {
            PhoneRowContent(item, displayName, accentColor, isOnlyOneUnlocked, onCommand)
        } else {
            DesktopRowContent(item, displayName, accentColor, isOnlyOneUnlocked, onCommand)
        }
    }
}

@Composable
private fun PhoneRowContent(
    item: WeightsEditorItemState,
    displayName: String,
    accentColor: Color,
    isOnlyOneUnlocked: Boolean,
    onCommand: (WeightsEditorCommand) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CriterionSwatch(color = accentColor)
        Text(
            text = displayName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        WeightsNumberField(item.index, displayName, item.fieldText, item.canEdit, item.fieldError, onCommand = onCommand)
        WeightsLockTogglePill(item.index, displayName, item.isLocked, item.canToggleLock, PHONE_LOCK_SIZE, onCommand = onCommand)
    }
    WeightStatusLine(item, isOnlyOneUnlocked, indent = 22.dp)
    CriterionSlider(item, displayName, accentColor, Modifier.fillMaxWidth().height(PHONE_SLIDER_HEIGHT), onCommand)
}

@Composable
private fun DesktopRowContent(
    item: WeightsEditorItemState,
    displayName: String,
    accentColor: Color,
    isOnlyOneUnlocked: Boolean,
    onCommand: (WeightsEditorCommand) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CriterionSwatch(color = accentColor)
        Text(
            text = displayName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(DESKTOP_NAME_WIDTH),
        )
        CriterionSlider(item, displayName, accentColor, Modifier.weight(1f), onCommand)
        WeightsNumberField(item.index, displayName, item.fieldText, item.canEdit, item.fieldError, onCommand = onCommand)
        WeightsLockTogglePill(item.index, displayName, item.isLocked, item.canToggleLock, DESKTOP_LOCK_SIZE, onCommand = onCommand)
    }
    WeightStatusLine(item, isOnlyOneUnlocked, indent = 24.dp)
}

@Composable
private fun CriterionSwatch(color: Color) {
    Box(modifier = Modifier.size(SWATCH_SIZE).background(color = color, shape = RoundedCornerShape(SWATCH_CORNER_RADIUS)))
}

@Composable
private fun CriterionSlider(
    item: WeightsEditorItemState,
    displayName: String,
    accentColor: Color,
    modifier: Modifier,
    onCommand: (WeightsEditorCommand) -> Unit,
) {
    val sliderLabel = stringResource(Res.string.rubric_weights_slider_cd, displayName)
    Slider(
        value = item.weight.toFloat().coerceIn(0f, 1f),
        onValueChange = { value -> onCommand(WeightsEditorCommand.ChangeSlider(item.index, value.toDouble())) },
        enabled = item.canEdit,
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor),
        modifier = modifier.semantics { contentDescription = sliderLabel },
    )
}

@Composable
private fun WeightStatusLine(
    item: WeightsEditorItemState,
    isOnlyOneUnlocked: Boolean,
    indent: Dp,
) {
    val statusText = when {
        item.fieldError != null -> weightsEditorFieldErrorText(item.fieldError)
        item.revertNotice != null -> weightsEditorRevertNoticeText(item.revertNotice)
        isOnlyOneUnlocked && !item.isLocked -> stringResource(Res.string.rubric_weights_only_unlocked)
        else -> null
    } ?: return
    val isError = item.fieldError != null
    val isLive = isError || item.revertNotice != null
    Text(
        text = statusText,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = indent).semantics { if (isLive) liveRegion = LiveRegionMode.Polite },
    )
}

@Preview(name = "Row Phone Error Light")
@Composable
private fun WeightsCriterionRowPhoneLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsCriterionRow(
            scope = WeightsEditorScope.MainCriteria,
            item = WeightsEditorPreviewData.lockedWithError.items[1],
            isOnlyOneUnlocked = false,
            isCompact = true,
        )
    }
}

@Preview(name = "Row Desktop Locked Dark")
@Composable
private fun WeightsCriterionRowDesktopDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsCriterionRow(
            scope = WeightsEditorScope.MainCriteria,
            item = WeightsEditorPreviewData.singleUnlocked.items[0],
            isOnlyOneUnlocked = true,
            isCompact = false,
        )
    }
}

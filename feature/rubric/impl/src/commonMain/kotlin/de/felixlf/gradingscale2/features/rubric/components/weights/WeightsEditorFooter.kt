package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_apply
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_cancel
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_split_evenly
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val BANNER_CORNER_RADIUS = 12.dp
private val MIN_BUTTON_HEIGHT = 40.dp
private val WARNING_ICON_SIZE = 20.dp

/**
 * Footer displaying the optional recalculation warning banner above `"Split evenly"`, `"Cancel"`,
 * and `"Apply"`. Uses `MaterialTheme.rubricColors.warningContainer` / `onWarningContainer` to match
 * the spec's amber tonal surface rather than the app's slate-blue `colorScheme.tertiaryContainer`.
 */
@Composable
internal fun WeightsEditorFooter(
    inUseWarning: String?,
    canSplitEvenly: Boolean,
    canApply: Boolean,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 16.dp),
    ) {
        if (!inUseWarning.isNullOrBlank()) {
            InUseWarningBanner(message = inUseWarning)
        }
        FooterActionRow(
            canSplitEvenly = canSplitEvenly,
            canApply = canApply,
            isCompact = isCompact,
            onCommand = onCommand,
        )
    }
}

@Composable
private fun InUseWarningBanner(message: String) {
    val rubricColors = MaterialTheme.rubricColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = rubricColors.warningContainer, shape = RoundedCornerShape(BANNER_CORNER_RADIUS))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.Warning,
            contentDescription = null,
            tint = rubricColors.onWarningContainer,
            modifier = Modifier.size(WARNING_ICON_SIZE),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = rubricColors.onWarningContainer,
        )
    }
}

@Composable
private fun FooterActionRow(
    canSplitEvenly: Boolean,
    canApply: Boolean,
    isCompact: Boolean,
    onCommand: (WeightsEditorCommand) -> Unit,
) {
    val rubricColors = MaterialTheme.rubricColors
    val horizontalSplitPadding = if (isCompact) 14.dp else 16.dp
    val horizontalApplyPadding = if (isCompact) 20.dp else 24.dp
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = { onCommand(WeightsEditorCommand.SplitEvenly) },
            enabled = canSplitEvenly,
            colors = ButtonDefaults.buttonColors(
                containerColor = rubricColors.warningContainer,
                contentColor = rubricColors.onWarningContainer,
            ),
            contentPadding = PaddingValues(horizontal = horizontalSplitPadding, vertical = 6.dp),
            modifier = Modifier.heightIn(min = MIN_BUTTON_HEIGHT),
        ) {
            Text(text = stringResource(Res.string.rubric_weights_split_evenly))
        }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(
            onClick = { onCommand(WeightsEditorCommand.Cancel) },
            contentPadding = PaddingValues(horizontal = if (isCompact) 12.dp else 16.dp, vertical = 6.dp),
            modifier = Modifier.heightIn(min = MIN_BUTTON_HEIGHT),
        ) {
            Text(text = stringResource(Res.string.rubric_weights_cancel))
        }
        Button(
            onClick = { onCommand(WeightsEditorCommand.Apply) },
            enabled = canApply,
            contentPadding = PaddingValues(horizontal = horizontalApplyPadding, vertical = 6.dp),
            modifier = Modifier.heightIn(min = MIN_BUTTON_HEIGHT),
        ) {
            Text(text = stringResource(Res.string.rubric_weights_apply))
        }
    }
}

@Preview(name = "Footer Default Light")
@Composable
private fun WeightsEditorFooterLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorFooter(inUseWarning = null, canSplitEvenly = true, canApply = true, isCompact = true)
    }
}

@Preview(name = "Footer Warning Dark")
@Composable
private fun WeightsEditorFooterWarningDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorFooter(
            inUseWarning = "14 students have already been graded with this rubric. Changing weights recalculates their scores.",
            canSplitEvenly = false,
            canApply = true,
            isCompact = false,
        )
    }
}

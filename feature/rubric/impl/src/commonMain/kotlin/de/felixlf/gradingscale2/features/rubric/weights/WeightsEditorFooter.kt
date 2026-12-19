package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_apply
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_cancel
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_split_evenly
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * Footer showing an optional in-use warning banner above the Split evenly, Cancel, and Apply actions.
 */
@Composable
internal fun WeightsEditorFooter(
    inUseWarning: String?,
    isSplitEvenlyEnabled: Boolean,
    onSplitEvenly: () -> Unit = {},
    onCancel: () -> Unit = {},
    onApply: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        inUseWarning?.takeIf { it.isNotBlank() }?.let { warningText ->
            InUseWarningBanner(warningText = warningText)
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            val rubricColors = MaterialTheme.rubricColors
            Button(
                onClick = onSplitEvenly,
                enabled = isSplitEvenlyEnabled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = rubricColors.warningContainer,
                    contentColor = rubricColors.onWarningContainer,
                ),
            ) {
                Text(text = stringResource(Res.string.rubric_weights_split_evenly))
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) {
                    Text(text = stringResource(Res.string.rubric_weights_cancel))
                }
                Button(onClick = onApply) {
                    Text(text = stringResource(Res.string.rubric_weights_apply))
                }
            }
        }
    }
}

@Composable
private fun InUseWarningBanner(warningText: String) {
    val rubricColors = MaterialTheme.rubricColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = rubricColors.warningContainer,
        contentColor = rubricColors.onWarningContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = warningText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                ),
            )
        }
    }
}

@Preview
@Composable
private fun WeightsEditorFooterLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorFooter(
            inUseWarning = "In use: applying recalculates the final grades of 34 students in 2 evaluations.",
            isSplitEvenlyEnabled = true,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview
@Composable
private fun WeightsEditorFooterDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorFooter(
            inUseWarning = null,
            isSplitEvenlyEnabled = false,
            modifier = Modifier.padding(12.dp),
        )
    }
}

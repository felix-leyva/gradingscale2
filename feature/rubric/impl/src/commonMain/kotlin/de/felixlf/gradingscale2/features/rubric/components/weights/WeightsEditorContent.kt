package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews

/**
 * Shared stateless body for both phone sheet (stacked donut above rows) and desktop dialog
 * (donut left of rows with `24 dp` gap).
 */
@Composable
internal fun WeightsEditorContent(
    uiState: WeightsEditorUIState,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 16.dp),
    ) {
        WeightsEditorHeader(
            scope = uiState.scope,
            isCompact = isCompact,
            onClose = { onCommand(WeightsEditorCommand.Cancel) },
        )
        if (isCompact) {
            CompactBody(uiState = uiState, onCommand = onCommand)
        } else {
            ExpandedBody(uiState = uiState, onCommand = onCommand)
        }
        WeightsEditorFooter(
            inUseWarning = uiState.inUseWarning,
            canSplitEvenly = uiState.canSplitEvenly,
            canApply = uiState.canApply,
            isCompact = isCompact,
            onCommand = onCommand,
        )
    }
}

@Composable
private fun CompactBody(
    uiState: WeightsEditorUIState,
    onCommand: (WeightsEditorCommand) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WeightsDonutChart(uiState = uiState, isCompact = true, onCommand = onCommand)
        CriteriaRowsColumn(uiState = uiState, isCompact = true, onCommand = onCommand)
    }
}

@Composable
private fun ExpandedBody(
    uiState: WeightsEditorUIState,
    onCommand: (WeightsEditorCommand) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeightsDonutChart(uiState = uiState, isCompact = false, onCommand = onCommand)
        CriteriaRowsColumn(
            uiState = uiState,
            isCompact = false,
            modifier = Modifier.weight(1f),
            onCommand = onCommand,
        )
    }
}

@Composable
private fun CriteriaRowsColumn(
    uiState: WeightsEditorUIState,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    onCommand: (WeightsEditorCommand) -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        uiState.items.forEach { item ->
            WeightsCriterionRow(
                scope = uiState.scope,
                item = item,
                isOnlyOneUnlocked = uiState.isOnlyOneUnlocked,
                isCompact = isCompact,
                onCommand = onCommand,
            )
        }
    }
}

@FormFactorPreviews
@Composable
private fun WeightsEditorContentLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorContent(
            uiState = WeightsEditorPreviewData.defaultMain,
            isCompact = true,
        )
    }
}

@FormFactorPreviews
@Composable
private fun WeightsEditorContentExpandedDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorContent(
            uiState = WeightsEditorPreviewData.revertedWithInUseWarning,
            isCompact = false,
        )
    }
}

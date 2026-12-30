package de.felixlf.gradingscale2.features.calculator

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.calculator.CalculatorUIEvent
import de.felixlf.gradingscale2.entities.features.calculator.GradeScaleCalculatorUIState
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import de.felixlf.gradingscale2.features.calculator.components.CalculatorContent
import de.felixlf.gradingscale2.features.calculator.components.CalculatorHeader
import de.felixlf.gradingscale2.features.calculator.components.EmptyScalePlaceholder
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.LocalHazeState
import de.felixlf.gradingscale2.uicomponents.AdaptiveGradeScaleSelector
import dev.chrisbanes.haze.hazeSource
import kotlinx.collections.immutable.toImmutableList
import org.koin.compose.viewmodel.koinViewModel

/**
 * The Calculator Screen allows users to calculate grades bidirectionally
 * across total points, earned points, percentage, and grade letters.
 */
@Composable
internal fun GradeScaleCalculatorScreen(
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: CalculatorViewModel = koinViewModel(),
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()

    GradeScaleCalculatorScreen(
        modifier = modifier,
        uiState = uiState.value,
        onSelectGradeScale = { viewModel.sendCommand(CalculatorUIEvent.SelectGradeScale(it)) },
        onSetTotalPoints = { viewModel.sendCommand(CalculatorUIEvent.SetTotalPoints(it)) },
        onSetPoints = { viewModel.sendCommand(CalculatorUIEvent.SetPoints(it)) },
        onSetPercentage = { viewModel.sendCommand(CalculatorUIEvent.SetPercentage(it)) },
        onSelectGradeName = { viewModel.sendCommand(CalculatorUIEvent.SetGradeName(it)) },
        onOpenSettings = onOpenSettings,
    )
}

@Composable
internal fun GradeScaleCalculatorScreen(
    modifier: Modifier = Modifier,
    uiState: GradeScaleCalculatorUIState,
    onSelectGradeScale: (String) -> Unit = {},
    onSetTotalPoints: (Double) -> Unit = {},
    onSetPoints: (Double) -> Unit = {},
    onSetPercentage: (Double) -> Unit = {},
    onSelectGradeName: (String) -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
) {
    val onSelectId: (String?) -> Unit = { id ->
        uiState.gradeScalesNamesWithId.find { scale -> scale.gradeScaleId == id }?.gradeScaleName?.let(onSelectGradeScale)
    }
    AdaptiveGradeScaleSelector(
        items = uiState.gradeScaleItems,
        selectedItemId = uiState.selectedGradeScaleId,
        onSelectionChange = onSelectId,
        // Around both panes: the modifier brings the insets, and the list pane must stay under the status bar too.
        modifier = modifier,
    ) { isListPaneVisible ->
        Column(
            modifier = Modifier
                .hazeSource(LocalHazeState.current)
                .fillMaxSize()
                .padding(16.dp),
        ) {
            CalculatorHeader(
                isListPaneVisible = isListPaneVisible,
                items = uiState.gradeScaleItems,
                selectedItemId = uiState.selectedGradeScaleId,
                hasSelectedGradeScale = uiState.hasSelectedGradeScale,
                onSelectionChange = onSelectId,
                onOpenSettings = onOpenSettings,
            )

            if (!uiState.hasSelectedGradeScale) {
                EmptyScalePlaceholder()
            } else {
                CalculatorContent(
                    uiState = uiState,
                    onSetTotalPoints = onSetTotalPoints,
                    onSetPoints = onSetPoints,
                    onSetPercentage = onSetPercentage,
                    onSelectGradeName = onSelectGradeName,
                )
            }
        }
    }
}

@Preview
@Composable
private fun CalculatorScreenPreview() = AppTheme {
    GradeScaleCalculatorScreen(
        uiState = GradeScaleCalculatorUIState(
            selectedGradeScale = MockGradeScalesGenerator().gradeScales.first(),
            gradeScalesNamesWithId = MockGradeScalesGenerator()
                .gradeScales
                .map {
                    GradeScaleCalculatorUIState.GradeScaleNameWithId(
                        gradeScaleName = it.gradeScaleName,
                        gradeScaleId = it.id,
                    )
                }.toImmutableList(),
            currentPercentage = 0.85,
            totalPoints = 100.0,
        ),
    )
}

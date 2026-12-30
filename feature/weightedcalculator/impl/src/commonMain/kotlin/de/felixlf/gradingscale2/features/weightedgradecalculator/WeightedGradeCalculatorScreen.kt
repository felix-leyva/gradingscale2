package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.add_grade
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.WeightCalculatorUIState
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.WeightedCalculatorCommand
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.NoGradeScalesPlaceholder
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedGradeItemCard
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedPhoneTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedWideTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.weightedCalculatorPreviewState
import de.felixlf.gradingscale2.features.weightedgradecalculator.dialogs.GradeEditDialog
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.LocalHazeState
import de.felixlf.gradingscale2.uicomponents.AdaptiveGradeScaleSelector
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.uicomponents.LoadingContent
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import dev.chrisbanes.haze.hazeSource
import kotlinx.collections.immutable.toPersistentList
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.uuid.Uuid

@Composable
internal fun WeightedGradeCalculatorScreen(
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: WeightedCalculatorViewModelWithEvents = koinViewModel<WeightedCalculatorViewModelWithEvents>(),
) {
    val uiState by viewModel.uiState.collectAsState()

    WeightedGradeCalculatorScreen(
        modifier = modifier,
        uiState = uiState,
        onSendCommand = viewModel::sendCommand,
        onOpenSettings = onOpenSettings,
    )
}

@Composable
internal fun WeightedGradeCalculatorScreen(
    modifier: Modifier = Modifier,
    uiState: WeightCalculatorUIState,
    onSendCommand: (WeightedCalculatorCommand) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
) {
    val dialogCoordinator = remember { WeightedGradeDialogCoordinator() }
    val onAddGrade: () -> Unit = { dialogCoordinator.startAddGrade(uiState) }

    Box(modifier = modifier.hazeSource(LocalHazeState.current).fillMaxSize()) {
        when {
            uiState.isLoading -> LoadingContent()
            uiState.hasNoGradeScales -> NoGradeScalesPlaceholder(onOpenSettings = onOpenSettings)
            else -> MainContent(
                uiState = uiState,
                onSendCommand = onSendCommand,
                onAddGrade = onAddGrade,
                onOpenSettings = onOpenSettings,
            )
        }
    }

    // Show dialog for editing/adding grades
    dialogCoordinator.activeDialogGrade(uiState)?.let { activeGrade ->
        val selectedScale = uiState.selectedGradeScale ?: return@let
        key(activeGrade.uuid) {
            GradeEditDialog(
                grade = activeGrade,
                gradeScale = selectedScale,
                isNewGrade = dialogCoordinator.isEditingDraft(),
                onSave = { updatedGrade ->
                    dialogCoordinator.save(updatedGrade, uiState, onSendCommand)
                },
                onDelete = {
                    dialogCoordinator.delete(activeGrade, uiState, onSendCommand)
                },
                onDismiss = {
                    dialogCoordinator.dismiss(onSendCommand)
                },
            )
        }
    }
}

internal class WeightedGradeDialogCoordinator(
    private val createUuid: () -> String = { Uuid.random().toString() },
) {
    var draftGrade: WeightedGrade? by mutableStateOf(null)
        private set

    fun startAddGrade(uiState: WeightCalculatorUIState): Boolean {
        if (uiState.selectedGradeScale == null || draftGrade != null || uiState.selectedGrade != null) {
            return false
        }
        draftGrade = WeightedGrade(
            percentage = 1.0,
            weight = 1.0,
            uuid = createUuid(),
        )
        return true
    }

    fun activeDialogGrade(uiState: WeightCalculatorUIState): WeightedGrade? {
        if (uiState.selectedGradeScale == null) return null
        return draftGrade ?: uiState.selectedGrade
    }

    fun isEditingDraft(): Boolean = draftGrade != null

    fun save(
        updatedGrade: WeightedGrade,
        uiState: WeightCalculatorUIState,
        onSendCommand: (WeightedCalculatorCommand) -> Unit,
    ) {
        if (draftGrade?.uuid == updatedGrade.uuid) {
            draftGrade = null
            onSendCommand(WeightedCalculatorCommand.AddGradeAtPos(uiState.grades.size, updatedGrade))
        } else if (uiState.grades.any { it.uuid == updatedGrade.uuid }) {
            onSendCommand(WeightedCalculatorCommand.UpdateGrade(updatedGrade))
        } else {
            onSendCommand(WeightedCalculatorCommand.AddGradeAtPos(uiState.grades.size, updatedGrade))
        }
    }

    fun delete(
        grade: WeightedGrade,
        uiState: WeightCalculatorUIState,
        onSendCommand: (WeightedCalculatorCommand) -> Unit,
    ) {
        if (draftGrade?.uuid == grade.uuid) {
            draftGrade = null
        } else if (uiState.grades.any { it.uuid == grade.uuid }) {
            onSendCommand(WeightedCalculatorCommand.RemoveGrade(grade.uuid))
        }
    }

    fun dismiss(onSendCommand: (WeightedCalculatorCommand) -> Unit) {
        if (draftGrade != null) {
            draftGrade = null
        } else {
            onSendCommand(WeightedCalculatorCommand.SelectGrade(null))
        }
    }
}

@Composable
private fun MainContent(
    uiState: WeightCalculatorUIState,
    onSendCommand: (WeightedCalculatorCommand) -> Unit,
    onAddGrade: () -> Unit,
    onOpenSettings: (() -> Unit)?,
) {
    val gradeScaleItems = uiState.gradeScaleNameAndIds.toPersistentList()

    AdaptiveGradeScaleSelector(
        items = gradeScaleItems,
        selectedItemId = uiState.selectedGradeScale?.id,
        onSelectionChange = { id ->
            onSendCommand(WeightedCalculatorCommand.SelectGradeScale(id))
        },
        listPaneModifier = Modifier.coachMarkAnchor(CoachMarkTarget.WeightedGradeScale),
    ) { isListPaneVisible ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (!isListPaneVisible) {
                // Mobile compact portrait layout
                MobileWeightedCalculatorContent(
                    uiState = uiState,
                    onSendCommand = onSendCommand,
                    onAddGrade = onAddGrade,
                    onOpenSettings = onOpenSettings,
                )

                if (uiState.selectedGradeScale != null) {
                    FloatingAddButton(
                        onClick = onAddGrade,
                        isExplained = uiState.weightedGrades.isNotEmpty(),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
                    )
                }
            } else {
                // Expanded tablet / desktop landscape layout
                ExpandedWeightedCalculatorContent(
                    uiState = uiState,
                    onSendCommand = onSendCommand,
                    onAddGrade = onAddGrade,
                    onOpenSettings = onOpenSettings,
                )
            }
        }
    }
}

/** [isExplained] is off while the placeholder shows: then its button has the help mark. */
@Composable
private fun FloatingAddButton(onClick: () -> Unit, isExplained: Boolean, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = onClick,
        modifier = if (isExplained) modifier.coachMarkAnchor(CoachMarkTarget.WeightedAddGrade) else modifier,
        containerColor = MaterialTheme.colorScheme.primary,
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = stringResource(Res.string.add_grade),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
private fun MobileWeightedCalculatorContent(
    uiState: WeightCalculatorUIState,
    onSendCommand: (WeightedCalculatorCommand) -> Unit,
    onAddGrade: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "top") {
                WeightedPhoneTop(
                    uiState = uiState,
                    onSelectGradeScale = { id -> onSendCommand(WeightedCalculatorCommand.SelectGradeScale(id)) },
                    onAddGrade = onAddGrade,
                    onOpenSettings = onOpenSettings,
                )
            }
            items(
                items = uiState.weightedGrades,
                key = { it.grade.uuid },
            ) { item ->
                PartialGradeCard(item = item, totalWeight = uiState.totalWeight, onSendCommand = onSendCommand)
            }
        }
    }
}

@Composable
private fun ExpandedWeightedCalculatorContent(
    uiState: WeightCalculatorUIState,
    onSendCommand: (WeightedCalculatorCommand) -> Unit,
    onAddGrade: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 300.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "expanded_top") {
            WeightedWideTop(uiState = uiState, onAddGrade = onAddGrade, onOpenSettings = onOpenSettings)
        }
        items(
            items = uiState.weightedGrades,
            key = { it.grade.uuid },
        ) { item ->
            PartialGradeCard(item = item, totalWeight = uiState.totalWeight, onSendCommand = onSendCommand)
        }
    }
}

@Composable
private fun PartialGradeCard(
    item: WeightedGradeWithName,
    totalWeight: Double,
    onSendCommand: (WeightedCalculatorCommand) -> Unit,
) = WeightedGradeItemCard(
    item = item,
    totalWeight = totalWeight,
    onEditClick = { onSendCommand(WeightedCalculatorCommand.SelectGrade(item.grade.uuid)) },
    onDeleteClick = { onSendCommand(WeightedCalculatorCommand.RemoveGrade(item.grade.uuid)) },
)

@FormFactorPreviews
@Preview
@Composable
private fun WeightedGradeCalculatorScreenPreview() = AppTheme {
    WeightedGradeCalculatorScreen(uiState = weightedCalculatorPreviewState(), onSendCommand = {})
}

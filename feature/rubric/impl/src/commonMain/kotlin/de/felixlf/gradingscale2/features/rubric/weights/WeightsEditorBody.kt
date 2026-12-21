package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorCommand
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorReducer
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIState
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.MinHeightSlotLayout
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.RubricColors
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

private val DESKTOP_TWO_COLUMN_BREAKPOINT = 600.dp

/** Enough for the phone donut (200 dp) plus the start of the first row. */
private val MIDDLE_MIN_HEIGHT = 280.dp

/**
 * Stateless body shared by Phone ModalBottomSheet and Desktop Dialog rendering the contextual
 * header, [WeightsDonutChart], sibling [WeightCriterionRow] list, optional `inUseWarning` banner,
 * and Split evenly / Cancel / Apply action bar with distinct categorical slice colours.
 */
@Composable
internal fun WeightsEditorBody(
    uiState: WeightsEditorUIState,
    layout: CriteriaTreeLayout = CriteriaTreeLayout.Phone,
    onCommand: (WeightsEditorCommand) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    val rubricColors = MaterialTheme.rubricColors
    val sliceColors = remember(uiState.items.size, rubricColors) {
        resolveSliceColors(uiState.items.size, rubricColors)
    }

    // Header and footer stay put while the donut + rows scroll; at large font scales they would squeeze that middle
    // to nothing (in-use banner at 320 dp × 200 %), so it keeps MIDDLE_MIN_HEIGHT and the whole body scrolls instead.
    MinHeightSlotLayout(
        minSlotHeight = MIDDLE_MIN_HEIGHT,
        gap = if (isDesktop) 16.dp else 10.dp,
        slotFillsHeight = false,
        header = {
            WeightsEditorHeader(
                scope = uiState.scope,
                layout = layout,
                onClose = { onCommand(WeightsEditorCommand.Cancel) },
            )
        },
        slot = {
            if (uiState.items.isNotEmpty()) {
                WeightsEditorScrollableContent(
                    uiState = uiState,
                    layout = layout,
                    sliceColors = sliceColors,
                    onCommand = onCommand,
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                )
            }
        },
        footer = {
            WeightsEditorFooter(
                inUseWarning = uiState.inUseWarning,
                isSplitEvenlyEnabled = uiState.isSplitEvenlyEnabled,
                onSplitEvenly = { onCommand(WeightsEditorCommand.SplitEvenly) },
                onCancel = { onCommand(WeightsEditorCommand.Cancel) },
                onApply = { onCommand(WeightsEditorCommand.Apply) },
            )
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun WeightsEditorScrollableContent(
    uiState: WeightsEditorUIState,
    layout: CriteriaTreeLayout,
    sliceColors: ImmutableList<Color>,
    onCommand: (WeightsEditorCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val donut: @Composable () -> Unit = {
        WeightsDonutChart(
            slices = uiState.slices,
            handles = uiState.handles,
            sliceColors = sliceColors,
            focusedItem = uiState.focusedItem,
            contentDescription = weightsDonutAccessibleSummary(uiState.items),
            layout = layout,
            onFocusSlice = { index -> onCommand(WeightsEditorCommand.FocusCriterion(index)) },
            onDragBoundary = { leftIndex, newLeftFraction ->
                onCommand(WeightsEditorCommand.DragBoundary(leftIndex, newLeftFraction))
            },
        )
    }
    val rows: @Composable (Modifier) -> Unit = { rowsModifier ->
        WeightsCriterionRowsList(
            uiState = uiState,
            layout = layout,
            sliceColors = sliceColors,
            onCommand = onCommand,
            modifier = rowsModifier,
        )
    }

    if (layout == CriteriaTreeLayout.Desktop) {
        BoxWithConstraints(modifier = modifier) {
            if (maxWidth >= DESKTOP_TWO_COLUMN_BREAKPOINT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    donut()
                    rows(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    donut()
                    rows(Modifier.fillMaxWidth())
                }
            }
        }
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            donut()
            rows(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun WeightsCriterionRowsList(
    uiState: WeightsEditorUIState,
    layout: CriteriaTreeLayout,
    sliceColors: ImmutableList<Color>,
    onCommand: (WeightsEditorCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        uiState.items.forEachIndexed { index, item ->
            key(item.id) {
                WeightCriterionRow(
                    item = item,
                    swatchColor = sliceColors[index],
                    layout = layout,
                    onFocus = { onCommand(WeightsEditorCommand.FocusCriterion(index)) },
                    onSliderChange = { percent ->
                        onCommand(WeightsEditorCommand.SetSliderPercent(index, percent))
                    },
                    onFieldTextChange = { text ->
                        onCommand(WeightsEditorCommand.ChangeFieldText(index, text))
                    },
                    onFieldCommit = { onCommand(WeightsEditorCommand.CommitField(index)) },
                    onToggleLock = { onCommand(WeightsEditorCommand.ToggleLock(index)) },
                )
            }
        }
    }
}

/** Uses categorical sibling colours for both main and sub-criteria so slices stay distinct. */
private fun resolveSliceColors(
    count: Int,
    rubricColors: RubricColors,
): ImmutableList<Color> = List(count) { index ->
    rubricColors.criterionColor(index)
}.toImmutableList()

@Composable
private fun WeightsEditorBodyPreviewShell(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
    uiState: WeightsEditorUIState,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorBody(
            uiState = uiState,
            layout = layout,
            modifier = Modifier.padding(if (layout == CriteriaTreeLayout.Desktop) 24.dp else 16.dp),
        )
    }
}

private fun sampleMainCriteria(): PersistentList<Criterion> = persistentListOf(
    Criterion(id = "vocab", name = "Vocabulary", weight = 0.30),
    Criterion(
        id = "grammar",
        name = "Grammar",
        weight = 0.40,
        subCriteria = persistentListOf(
            Criterion(id = "accents", name = "Accents", weight = 0.25),
            Criterion(id = "conjugation", name = "Conjugation", weight = 0.50),
            Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
        ),
    ),
    Criterion(id = "exec", name = "Execution", weight = 0.30),
)

@FormFactorPreviews
@Composable
private fun WeightsEditorBodyMainLightPreview() {
    val criteria = sampleMainCriteria()
    val state = WeightsEditorReducer.toUIState(
        WeightsEditorReducer.createInitialDraft(
            criteria = criteria,
            request = WeightEditRequest.MainCriteria(criterionId = "grammar", focusedIndex = 1),
            inUseWarning = null,
        ),
    )
    WeightsEditorBodyPreviewShell(
        darkTheme = false,
        layout = CriteriaTreeLayout.Phone,
        uiState = state,
    )
}

@Preview
@Composable
private fun WeightsEditorBodySubInUseDarkPreview() {
    val criteria = sampleMainCriteria()
    var draft = WeightsEditorReducer.createInitialDraft(
        criteria = criteria,
        request = WeightEditRequest.SubCriteria(parentCriterionId = "grammar", parentIndex = 1, focusedIndex = 1),
        inUseWarning = "In use: applying recalculates the final grades of 34 students in 2 evaluations.",
    )
    draft = WeightsEditorReducer.toggleLock(draft, 0)
    draft = WeightsEditorReducer.evaluateFieldInput(draft, 1, "95")
    WeightsEditorBodyPreviewShell(
        darkTheme = true,
        layout = CriteriaTreeLayout.Desktop,
        uiState = WeightsEditorReducer.toUIState(draft),
    )
}

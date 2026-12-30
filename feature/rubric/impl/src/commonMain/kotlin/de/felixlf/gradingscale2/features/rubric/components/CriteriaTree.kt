package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_default_main_name
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_default_sub_name
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_hint_desktop
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_hint_phone
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.Uuid

/**
 * Stateful shared hierarchical criteria editor used by both the Create Rubric wizard and Edit Rubric screen.
 * Keeps sibling weights (`0.0..1.0` fractions) summing to `1.0` via [WeightMath], coordinates
 * drag/keyboard reordering, and shows an Undo snackbar on deletion. [hasGrades] = students are graded with these criteria.
 */
@Composable
internal fun CriteriaTree(
    criteria: PersistentList<Criterion>,
    callbacks: CriteriaTreeCallbacks,
    modifier: Modifier = Modifier,
    state: CriteriaTreeState = rememberCriteriaTreeState(),
    layout: CriteriaTreeLayout = currentCriteriaTreeLayout(),
    snackbarHostState: SnackbarHostState? = null,
    hasGrades: Boolean = false,
    createId: () -> String = { Uuid.random().toString() },
) {
    val metrics = remember(layout) { CriteriaTreeMetrics.forLayout(layout) }
    val coroutineScope = rememberCoroutineScope()
    val ownsSnackbarHost = snackbarHostState == null
    val fallbackSnackbarHostState = remember { SnackbarHostState() }
    val activeSnackbarHostState = snackbarHostState ?: fallbackSnackbarHostState

    val latestCriteria by rememberUpdatedState(criteria)
    val latestCallbacks by rememberUpdatedState(callbacks)
    val defaultMainName = stringResource(Res.string.rubric_criteria_default_main_name)
    val defaultSubName = stringResource(Res.string.rubric_criteria_default_sub_name)
    val latestDefaultSubName by rememberUpdatedState(defaultSubName)
    val latestCreateId by rememberUpdatedState(createId)

    val effectiveCollapsedIds = remember(state.collapsedIds, criteria) {
        state.effectiveCollapsedIds(criteria)
    }
    val visibleRows = remember(criteria, effectiveCollapsedIds) {
        buildVisibleCriteriaRows(criteria = criteria, collapsedIds = effectiveCollapsedIds)
    }
    val latestVisibleRows by rememberUpdatedState(visibleRows)
    val hasAnySubCriteria = remember(criteria) { criteria.any { it.subCriteria.isNotEmpty() } }
    val totalWeight = remember(criteria) { criteria.sumOf { it.weight } }

    val pendingUndos = rememberPendingUndos()
    val undoController = remember(state, activeSnackbarHostState, coroutineScope, pendingUndos) {
        CriteriaTreeUndoController(
            state = state,
            snackbarHostState = activeSnackbarHostState,
            coroutineScope = coroutineScope,
            pending = pendingUndos,
            getLatestCallbacks = { latestCallbacks },
        )
    }
    val rowCallbacksProvider = remember(state, undoController) {
        DefaultCriteriaTreeRowCallbacksProvider(
            state = state,
            getDefaultSubName = { latestDefaultSubName },
            getCreateId = { latestCreateId() },
            onDeleteResult = undoController::handleDeleteResult,
            onSplitResult = undoController::handleSplitResult,
            getLatestCriteria = { latestCriteria },
            getLatestVisibleRows = { latestVisibleRows },
            getLatestCallbacks = { latestCallbacks },
        )
    }

    LaunchedEffect(criteria) { undoController.dismissIfExternalEdit(criteria) }
    LaunchedEffect(hasGrades) { if (hasGrades) undoController.dismissIfItDeletesGrades() }
    // Something else ended it, such as a new grading scale.
    LaunchedEffect(pendingUndos.criteria) { if (pendingUndos.criteria == null) undoController.dismiss() }
    // After those above, so only what is still valid is offered again.
    LaunchedEffect(undoController) { undoController.offerAgain() }
    LaunchedEffect(visibleRows) { state.clearStaleDragIfRemoved(visibleRows) }
    // A drag knows places, not criteria: in a tree that another device has rearranged it would move the wrong one.
    val placesOfCriteria = remember(criteria) { criteria.map { main -> listOf(main.id) + main.subCriteria.map { it.id } } }
    LaunchedEffect(placesOfCriteria) { state.cancelDrag() }

    Box(modifier = modifier) {
        CriteriaTreeContent(
            visibleRows = visibleRows,
            hasAnySubCriteria = hasAnySubCriteria,
            hasCriteria = criteria.isNotEmpty(),
            totalWeight = totalWeight,
            layout = layout,
            metrics = metrics,
            activeDrag = state.activeDrag,
            hoveredDropTargetKey = state.hoveredTarget?.highlightRowKey,
            onExpandAll = state::expandAll,
            onCollapseAll = { state.collapseAll(latestCriteria) },
            onAddMainClick = {
                latestCallbacks.onCriteriaChange(
                    CriteriaTreeOperations.addMainCriterion(
                        criteria = latestCriteria,
                        newId = latestCreateId(),
                        defaultName = defaultMainName,
                    ),
                )
            },
            onPieClick = callbacks.onPieClick,
            onRowBoundsChanged = state::updateRowBounds,
            onRowBoundsDisposed = state::removeRowBounds,
            rowCallbacksProvider = rowCallbacksProvider,
        )

        if (ownsSnackbarHost) {
            AppSnackbarHost(
                layout = layout,
                snackbarHostState = activeSnackbarHostState,
                modifier = Modifier.align(
                    if (layout == CriteriaTreeLayout.Phone) Alignment.BottomCenter else Alignment.BottomStart,
                ),
            )
        }
    }
}

/**
 * Stateless criteria tree card rendering header, hint bar, hierarchical rows, and footer.
 */
@Composable
internal fun CriteriaTreeContent(
    visibleRows: ImmutableList<CriteriaTreeRow>,
    hasAnySubCriteria: Boolean,
    hasCriteria: Boolean,
    totalWeight: Double,
    layout: CriteriaTreeLayout,
    metrics: CriteriaTreeMetrics,
    activeDrag: ActiveCriteriaDrag? = null,
    hoveredDropTargetKey: String? = null,
    onExpandAll: () -> Unit = {},
    onCollapseAll: () -> Unit = {},
    onAddMainClick: () -> Unit = {},
    onPieClick: (() -> Unit)? = null,
    onRowBoundsChanged: (rowKey: String, bounds: RowVerticalBounds) -> Unit = { _, _ -> },
    onRowBoundsDisposed: (rowKey: String) -> Unit = {},
    rowCallbacksProvider: CriteriaTreeRowCallbacksProvider = CriteriaTreeRowCallbacksProvider.NoOp,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = rubricColors.raisedCard,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CriteriaTreeHeader(
                hasAnySubCriteria = hasAnySubCriteria,
                onExpandAll = onExpandAll,
                onCollapseAll = onCollapseAll,
            )

            Text(
                text = stringResource(
                    if (layout == CriteriaTreeLayout.Phone) {
                        Res.string.rubric_criteria_hint_phone
                    } else {
                        Res.string.rubric_criteria_hint_desktop
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)

            CriteriaTreeRowsColumn(
                visibleRows = visibleRows,
                layout = layout,
                metrics = metrics,
                activeDrag = activeDrag,
                hoveredDropTargetKey = hoveredDropTargetKey,
                onRowBoundsChanged = onRowBoundsChanged,
                onRowBoundsDisposed = onRowBoundsDisposed,
                rowCallbacksProvider = rowCallbacksProvider,
            )

            CriteriaTreeFooter(
                layout = layout,
                totalWeight = totalWeight,
                hasCriteria = hasCriteria,
                onAddMainClick = onAddMainClick,
                onPieClick = onPieClick,
            )
        }
    }
}

private fun sampleOralExamCriteria(
    blankWordChoice: Boolean = false,
    longNames: Boolean = false,
): PersistentList<Criterion> = persistentListOf(
    Criterion(
        id = "vocab",
        name = if (longNames) "Lexical variety and idiomatic expression" else "Vocabulary",
        weight = 0.3,
        subCriteria = persistentListOf(
            Criterion(id = "range", name = "Range", weight = 0.6),
            Criterion(
                id = "word-choice",
                name = if (blankWordChoice) "" else "Word choice",
                weight = 0.4,
            ),
        ),
    ),
    Criterion(
        id = "grammar",
        name = "Grammar",
        weight = 0.4,
        subCriteria = persistentListOf(
            Criterion(id = "accents", name = "Accents", weight = 1.0 / 3.0),
            Criterion(id = "conjugation", name = "Conjugation", weight = 1.0 / 3.0),
            Criterion(
                id = "structure",
                name = if (longNames) "Complex subordinate clause word order" else "Sentence structure",
                weight = 1.0 / 3.0,
            ),
        ),
    ),
    Criterion(
        id = "execution",
        name = "Execution",
        weight = 0.3,
    ),
)

@Composable
private fun CriteriaTreeContentPreviewBackdrop(
    darkTheme: Boolean,
    criteria: PersistentList<Criterion> = sampleOralExamCriteria(),
    layout: CriteriaTreeLayout? = null,
    showPieButton: Boolean? = null,
    collapsedIds: PersistentSet<String> = persistentSetOf(),
    activeDrag: ActiveCriteriaDrag? = null,
    hoveredDropTargetKey: String? = null,
) = AppTheme(darkTheme = darkTheme) {
    val resolvedLayout = layout ?: currentCriteriaTreeLayout()
    val resolvedPie = showPieButton ?: (resolvedLayout == CriteriaTreeLayout.Phone)
    val metrics = remember(resolvedLayout) { CriteriaTreeMetrics.forLayout(resolvedLayout) }
    val rows = remember(criteria, collapsedIds) { buildVisibleCriteriaRows(criteria, collapsedIds) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        CriteriaTreeContent(
            visibleRows = rows,
            hasAnySubCriteria = criteria.any { it.subCriteria.isNotEmpty() },
            hasCriteria = criteria.isNotEmpty(),
            totalWeight = criteria.sumOf { it.weight },
            layout = resolvedLayout,
            metrics = metrics,
            activeDrag = activeDrag,
            hoveredDropTargetKey = hoveredDropTargetKey,
            onPieClick = if (resolvedPie) ({}) else null,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        )
    }
}

@FormFactorPreviews
@Composable
private fun CriteriaTreeContentLightPreview() {
    CriteriaTreeContentPreviewBackdrop(darkTheme = false)
}

@FormFactorPreviews
@Composable
private fun CriteriaTreeContentDarkPreview() {
    CriteriaTreeContentPreviewBackdrop(darkTheme = true)
}

@Preview(name = "Phone Blank Name Light (Screen 46)", widthDp = 360, heightDp = 760, showBackground = true)
@Composable
private fun CriteriaTreeContentBlankNameLightPreview() {
    CriteriaTreeContentPreviewBackdrop(
        darkTheme = false,
        criteria = sampleOralExamCriteria(blankWordChoice = true),
        layout = CriteriaTreeLayout.Phone,
    )
}

@Preview(name = "Phone Blank Name Dark", widthDp = 360, heightDp = 760, showBackground = true)
@Composable
private fun CriteriaTreeContentBlankNameDarkPreview() {
    CriteriaTreeContentPreviewBackdrop(
        darkTheme = true,
        criteria = sampleOralExamCriteria(blankWordChoice = true),
        layout = CriteriaTreeLayout.Phone,
    )
}

@Preview(name = "Phone Collapsed", widthDp = 360, heightDp = 760, showBackground = true)
@Composable
private fun CriteriaTreeContentCollapsedPreview() {
    CriteriaTreeContentPreviewBackdrop(
        darkTheme = false,
        layout = CriteriaTreeLayout.Phone,
        collapsedIds = persistentSetOf("vocab", "grammar"),
    )
}

@Preview(name = "Phone Empty", widthDp = 360, heightDp = 480, showBackground = true)
@Composable
private fun CriteriaTreeContentEmptyPreview() {
    CriteriaTreeContentPreviewBackdrop(
        darkTheme = false,
        criteria = persistentListOf(),
        layout = CriteriaTreeLayout.Phone,
    )
}

@Preview(name = "Desktop Editor With Pie", widthDp = 640, heightDp = 760, showBackground = true)
@Composable
private fun CriteriaTreeContentDesktopEditorPiePreview() {
    CriteriaTreeContentPreviewBackdrop(
        darkTheme = false,
        layout = CriteriaTreeLayout.Desktop,
        showPieButton = true,
    )
}

@Preview(name = "Narrow 320dp Long Names 1.3x", widthDp = 320, heightDp = 760, fontScale = 1.3f, showBackground = true)
@Composable
private fun CriteriaTreeContentNarrowLargeFontPreview() {
    CriteriaTreeContentPreviewBackdrop(
        darkTheme = false,
        criteria = sampleOralExamCriteria(longNames = true),
        layout = CriteriaTreeLayout.Phone,
    )
}

@Preview(name = "Phone 200% Font Long Names", widthDp = 360, heightDp = 760, fontScale = 2.0f, showBackground = true)
@Composable
private fun CriteriaTreeContentExtraLargeFontPreview() {
    CriteriaTreeContentPreviewBackdrop(
        darkTheme = false,
        criteria = sampleOralExamCriteria(longNames = true),
        layout = CriteriaTreeLayout.Phone,
    )
}

@Preview(name = "Dragging & Drop Target", widthDp = 360, heightDp = 760, showBackground = true)
@Composable
private fun CriteriaTreeContentDraggingPreview() {
    CriteriaTreeContentPreviewBackdrop(
        darkTheme = false,
        layout = CriteriaTreeLayout.Phone,
        activeDrag = ActiveCriteriaDrag.Sub(mainIndex = 0, subIndex = 0, criterionId = "range"),
        hoveredDropTargetKey = "main-grammar",
    )
}

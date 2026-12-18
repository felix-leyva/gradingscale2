package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/**
 * Stateless column of flattened visible main, sub-criterion, and add-sub-criterion rows.
 */
@Composable
internal fun CriteriaTreeRowsColumn(
    visibleRows: ImmutableList<CriteriaTreeRow>,
    layout: CriteriaTreeLayout,
    metrics: CriteriaTreeMetrics,
    activeDrag: ActiveCriteriaDrag? = null,
    hoveredDropTargetKey: String? = null,
    onRowBoundsChanged: (rowKey: String, bounds: RowVerticalBounds) -> Unit = { _, _ -> },
    onRowBoundsDisposed: (rowKey: String) -> Unit = {},
    rowCallbacksProvider: CriteriaTreeRowCallbacksProvider = CriteriaTreeRowCallbacksProvider.NoOp,
    modifier: Modifier = Modifier,
) {
    val draggedMainId = (activeDrag as? ActiveCriteriaDrag.Main)?.criterionId
    val draggedSubId = (activeDrag as? ActiveCriteriaDrag.Sub)?.criterionId

    Column(modifier = modifier.fillMaxWidth()) {
        visibleRows.forEach { row ->
            key(row.key) {
                DisposableEffect(row.key) {
                    onDispose { onRowBoundsDisposed(row.key) }
                }
                val rowModifier = Modifier.onGloballyPositioned { coords ->
                    val bounds = coords.boundsInParent()
                    onRowBoundsChanged(
                        row.key,
                        RowVerticalBounds(top = bounds.top, bottom = bounds.bottom),
                    )
                }
                CriteriaTreeRowSlot(
                    row = row,
                    layout = layout,
                    metrics = metrics,
                    draggedMainId = draggedMainId,
                    draggedSubId = draggedSubId,
                    isDropTarget = hoveredDropTargetKey == row.key,
                    rowCallbacksProvider = rowCallbacksProvider,
                    modifier = rowModifier,
                )
            }
        }
    }
}

@Composable
private fun CriteriaTreeRowSlot(
    row: CriteriaTreeRow,
    layout: CriteriaTreeLayout,
    metrics: CriteriaTreeMetrics,
    draggedMainId: String?,
    draggedSubId: String?,
    isDropTarget: Boolean,
    rowCallbacksProvider: CriteriaTreeRowCallbacksProvider,
    modifier: Modifier = Modifier,
) {
    when (row) {
        is CriteriaTreeRow.Main -> {
            val callbacks = remember(row.criterion.id, rowCallbacksProvider) {
                rowCallbacksProvider.mainCallbacks(row.criterion)
            }
            MainCriterionRow(
                modifier = modifier,
                criterion = row.criterion,
                mainIndex = row.mainIndex,
                totalMainCount = row.totalMainCount,
                isExpanded = row.isExpanded,
                metrics = metrics,
                dragState = CriterionRowDragVisualState(
                    isDragging = draggedMainId == row.criterion.id,
                    isDropTarget = isDropTarget,
                ),
                callbacks = callbacks,
            )
        }

        is CriteriaTreeRow.Sub -> {
            val callbacks = remember(row.criterion.id, rowCallbacksProvider) {
                rowCallbacksProvider.subCallbacks(row.parentId, row.criterion)
            }
            SubCriterionRow(
                modifier = modifier,
                criterion = row.criterion,
                subIndex = row.subIndex,
                totalSubCount = row.totalSubCount,
                metrics = metrics,
                dragState = CriterionRowDragVisualState(
                    isDragging = draggedMainId == row.parentId || draggedSubId == row.criterion.id,
                    isDropTarget = isDropTarget,
                ),
                callbacks = callbacks,
            )
        }

        is CriteriaTreeRow.AddSub -> AddSubCriterionRow(
            modifier = modifier,
            parentName = row.parentName,
            hasSubCriteria = row.hasSubCriteria,
            layout = layout,
            metrics = metrics,
            dragState = CriterionRowDragVisualState(
                isDragging = draggedMainId == row.parentId,
                isDropTarget = isDropTarget,
            ),
            onAddSubClick = { rowCallbacksProvider.onAddSubClick(row.parentId) },
        )
    }
}

private fun samplePreviewRows(): ImmutableList<CriteriaTreeRow> = buildVisibleCriteriaRows(
    criteria = persistentListOf(
        Criterion(
            id = "vocab",
            name = "Vocabulary",
            weight = 0.5,
            subCriteria = persistentListOf(
                Criterion(id = "range", name = "Range", weight = 0.6),
                Criterion(id = "word-choice", name = "Word choice", weight = 0.4),
            ),
        ),
        Criterion(id = "exec", name = "Execution", weight = 0.5),
    ),
    collapsedIds = persistentSetOf(),
)

@Preview
@Composable
private fun CriteriaTreeRowsColumnLightPreview() = AppTheme(darkTheme = false) {
    CriteriaTreeRowsColumn(
        visibleRows = samplePreviewRows(),
        layout = CriteriaTreeLayout.Phone,
        metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Phone),
    )
}

@Preview
@Composable
private fun CriteriaTreeRowsColumnDarkPreview() = AppTheme(darkTheme = true) {
    CriteriaTreeRowsColumn(
        visibleRows = samplePreviewRows(),
        layout = CriteriaTreeLayout.Desktop,
        metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Desktop),
        activeDrag = ActiveCriteriaDrag.Sub(mainIndex = 0, subIndex = 0, criterionId = "range"),
        hoveredDropTargetKey = "main-exec",
    )
}

package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentSet

@Stable
internal class CriteriaTreeState(
    initialCollapsedIds: PersistentSet<String> = persistentSetOf(),
) {
    var collapsedIds: PersistentSet<String> by mutableStateOf(initialCollapsedIds)
    var activeDrag: ActiveCriteriaDrag? by mutableStateOf(null)
        private set
    var hoveredTarget: CriteriaDropTarget? by mutableStateOf(null)
        private set

    private val rowBounds = mutableMapOf<String, RowVerticalBounds>()
    private var dragStartCenterY: Float = 0f
    private var dragOffsetY: Float = 0f

    fun effectiveCollapsedIds(criteria: PersistentList<Criterion>): PersistentSet<String> =
        CriteriaTreeLookup.pruneCollapsedIds(collapsedIds, criteria)

    fun toggleExpanded(criterionId: String) {
        collapsedIds = if (criterionId in collapsedIds) {
            collapsedIds.removing(criterionId)
        } else {
            collapsedIds.adding(criterionId)
        }
    }

    fun expandAll() {
        collapsedIds = persistentSetOf()
    }

    fun collapseAll(criteria: PersistentList<Criterion>) {
        collapsedIds = CriteriaTreeLookup.collapseAllIds(criteria)
    }

    fun updateRowBounds(
        rowKey: String,
        bounds: RowVerticalBounds,
    ) {
        rowBounds[rowKey] = bounds
    }

    fun removeRowBounds(rowKey: String) {
        rowBounds.remove(rowKey)
    }

    fun beginDrag(
        rowKey: String,
        drag: ActiveCriteriaDrag,
    ) {
        activeDrag = drag
        dragStartCenterY = rowBounds[rowKey]?.centerY ?: 0f
        dragOffsetY = 0f
        hoveredTarget = null
    }

    fun updateDrag(
        deltaY: Float,
        visibleRows: ImmutableList<CriteriaTreeRow>,
        criteria: PersistentList<Criterion>,
    ) {
        val drag = activeDrag ?: return
        dragOffsetY += deltaY
        hoveredTarget = resolveCriteriaDropTarget(
            drag = drag,
            pointerY = dragStartCenterY + dragOffsetY,
            rows = visibleRows,
            criteria = criteria,
            boundsByKey = rowBounds,
        )
    }

    fun finishDrag(criteria: PersistentList<Criterion>): PersistentList<Criterion>? {
        val drag = activeDrag
        val target = hoveredTarget
        cancelDrag()
        if (drag == null || target == null) return null
        val result = applyCriteriaDrop(
            criteria = criteria,
            collapsedIds = collapsedIds,
            drag = drag,
            target = target,
        ) ?: return null
        collapsedIds = result.updatedCollapsedIds
        return result.updatedCriteria
    }

    fun cancelDrag() {
        activeDrag = null
        dragOffsetY = 0f
        hoveredTarget = null
    }

    fun clearStaleDragIfRemoved(visibleRows: ImmutableList<CriteriaTreeRow>) {
        val drag = activeDrag ?: return
        val stillVisible = visibleRows.any { row ->
            when (row) {
                is CriteriaTreeRow.Main -> drag is ActiveCriteriaDrag.Main && row.criterion.id == drag.criterionId
                is CriteriaTreeRow.Sub -> drag is ActiveCriteriaDrag.Sub && row.criterion.id == drag.criterionId
                is CriteriaTreeRow.AddSub -> false
            }
        }
        if (!stillVisible) {
            cancelDrag()
        }
    }

    companion object {
        val Saver: Saver<CriteriaTreeState, Any> = listSaver(
            save = { state -> state.collapsedIds.toList() },
            restore = { saved -> CriteriaTreeState(initialCollapsedIds = saved.toPersistentSet()) },
        )
    }
}

@Composable
internal fun rememberCriteriaTreeState(
    initialCollapsedIds: PersistentSet<String> = persistentSetOf(),
): CriteriaTreeState = rememberSaveable(saver = CriteriaTreeState.Saver) {
    CriteriaTreeState(initialCollapsedIds = initialCollapsedIds)
}

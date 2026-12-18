package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlin.math.abs

internal fun resolveCriteriaDropTarget(
    drag: ActiveCriteriaDrag,
    pointerY: Float,
    rows: ImmutableList<CriteriaTreeRow>,
    criteria: PersistentList<Criterion>,
    boundsByKey: Map<String, RowVerticalBounds>,
): CriteriaDropTarget? {
    val hoveredRow = findHoveredRow(pointerY, rows, boundsByKey) ?: return null
    return when (drag) {
        is ActiveCriteriaDrag.Main -> resolveMainDropTarget(drag.criterionId, hoveredRow, criteria)
        is ActiveCriteriaDrag.Sub -> resolveSubDropTarget(drag.criterionId, hoveredRow, criteria)
    }
}

private fun findHoveredRow(
    pointerY: Float,
    rows: ImmutableList<CriteriaTreeRow>,
    boundsByKey: Map<String, RowVerticalBounds>,
): CriteriaTreeRow? {
    val positionedRows = rows
        .mapNotNull { row -> boundsByKey[row.key]?.let { bounds -> PositionedCriteriaRow(row, bounds) } }
        .sortedBy { it.bounds.top }
    if (positionedRows.isEmpty()) return null

    return when {
        pointerY < positionedRows.first().bounds.top -> positionedRows.first().row
        pointerY > positionedRows.last().bounds.bottom -> positionedRows.last().row
        else -> positionedRows.firstOrNull { (_, bounds) ->
            pointerY >= bounds.top && pointerY <= bounds.bottom
        }?.row ?: positionedRows.minBy { (_, bounds) -> abs(pointerY - bounds.centerY) }.row
    }
}

private fun resolveMainDropTarget(
    dragCriterionId: String,
    hoveredRow: CriteriaTreeRow,
    criteria: PersistentList<Criterion>,
): CriteriaDropTarget? {
    val currentMainIndex = criteria.indexOfFirst { it.id == dragCriterionId }
    val targetMainIndex = hoveredRow.mainIndex
    if (currentMainIndex < 0 || targetMainIndex == currentMainIndex || targetMainIndex !in criteria.indices) {
        return null
    }
    return CriteriaDropTarget.MoveMain(
        toMainIndex = targetMainIndex,
        highlightRowKey = "main-${criteria[targetMainIndex].id}",
    )
}

private fun resolveSubDropTarget(
    dragCriterionId: String,
    hoveredRow: CriteriaTreeRow,
    criteria: PersistentList<Criterion>,
): CriteriaDropTarget? {
    val location = CriteriaTreeLookup.findSubLocation(criteria, dragCriterionId) ?: return null
    return when (hoveredRow) {
        is CriteriaTreeRow.Main -> resolveSubOverMain(hoveredRow, location, criteria)
        is CriteriaTreeRow.Sub -> resolveSubOverSub(hoveredRow, location, criteria)
        is CriteriaTreeRow.AddSub -> resolveSubOverAddSub(hoveredRow, location, criteria)
    }
}

private fun resolveSubOverMain(
    hoveredRow: CriteriaTreeRow.Main,
    location: SubCriterionLocation,
    criteria: PersistentList<Criterion>,
): CriteriaDropTarget? {
    if (hoveredRow.mainIndex !in criteria.indices) return null
    if (hoveredRow.mainIndex == location.mainIndex && location.subIndex == 0) return null
    return CriteriaDropTarget.MoveSub(
        toMainIndex = hoveredRow.mainIndex,
        toSubIndex = 0,
        highlightRowKey = hoveredRow.key,
    )
}

private fun resolveSubOverSub(
    hoveredRow: CriteriaTreeRow.Sub,
    location: SubCriterionLocation,
    criteria: PersistentList<Criterion>,
): CriteriaDropTarget? {
    if (hoveredRow.mainIndex !in criteria.indices) return null
    if (hoveredRow.mainIndex == location.mainIndex && hoveredRow.subIndex == location.subIndex) return null
    return CriteriaDropTarget.MoveSub(
        toMainIndex = hoveredRow.mainIndex,
        toSubIndex = hoveredRow.subIndex,
        highlightRowKey = hoveredRow.key,
    )
}

private fun resolveSubOverAddSub(
    hoveredRow: CriteriaTreeRow.AddSub,
    location: SubCriterionLocation,
    criteria: PersistentList<Criterion>,
): CriteriaDropTarget? {
    val targetMain = criteria.getOrNull(hoveredRow.mainIndex) ?: return null
    if (hoveredRow.mainIndex != location.mainIndex) {
        return CriteriaDropTarget.MoveSub(
            toMainIndex = hoveredRow.mainIndex,
            toSubIndex = targetMain.subCriteria.size,
            highlightRowKey = hoveredRow.key,
        )
    }
    val endIndex = (targetMain.subCriteria.size - 1).coerceAtLeast(0)
    if (location.subIndex == endIndex) return null
    return CriteriaDropTarget.MoveSub(
        toMainIndex = hoveredRow.mainIndex,
        toSubIndex = endIndex,
        highlightRowKey = hoveredRow.key,
    )
}

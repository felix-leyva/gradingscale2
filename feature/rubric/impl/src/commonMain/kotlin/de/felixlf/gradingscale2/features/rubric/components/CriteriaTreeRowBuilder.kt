package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toImmutableList

internal fun buildVisibleCriteriaRows(
    criteria: PersistentList<Criterion>,
    collapsedIds: PersistentSet<String>,
): ImmutableList<CriteriaTreeRow> = criteria
    .flatMapIndexed { mainIndex, main ->
        buildMainSectionRows(
            mainIndex = mainIndex,
            totalMainCount = criteria.size,
            main = main,
            collapsedIds = collapsedIds,
        )
    }
    .toImmutableList()

private fun buildMainSectionRows(
    mainIndex: Int,
    totalMainCount: Int,
    main: Criterion,
    collapsedIds: PersistentSet<String>,
): List<CriteriaTreeRow> {
    val hasSubs = main.subCriteria.isNotEmpty()
    val isExpanded = !hasSubs || main.id !in collapsedIds
    val mainRow = CriteriaTreeRow.Main(
        mainIndex = mainIndex,
        totalMainCount = totalMainCount,
        criterion = main,
        isExpanded = isExpanded,
    )
    if (hasSubs && !isExpanded) return listOf(mainRow)

    val subRows = main.subCriteria.mapIndexed { subIndex, sub ->
        CriteriaTreeRow.Sub(
            mainIndex = mainIndex,
            subIndex = subIndex,
            totalSubCount = main.subCriteria.size,
            parentId = main.id,
            criterion = sub,
        )
    }
    val addSubRow = CriteriaTreeRow.AddSub(
        mainIndex = mainIndex,
        parentId = main.id,
        parentName = main.name,
        hasSubCriteria = hasSubs,
    )
    return listOf(mainRow) + subRows + addSubRow
}

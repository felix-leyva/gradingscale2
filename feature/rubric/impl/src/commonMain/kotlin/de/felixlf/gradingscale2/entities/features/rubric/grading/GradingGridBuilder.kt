package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Pure items → desktop grid, so orientation, order and cell mapping are unit-tested without Compose. Values are only
 * copied from the phone items, which carry RubricResult's numbers, so grid, calculation table and result agree.
 */
internal object GradingGridBuilder {
    /**
     * [criteria] are GradeStudentUIStateBuilder's items in rubric order; the levels come from the first leaf's options
     * (every leaf shares Levels.forRubric). Null when there is no leaf. Swapped: columns = leaves in rubric order, rows =
     * levels best first, cell(row i, column j) = leaf j's option i, and no group rows.
     */
    fun build(criteria: ImmutableList<GradingCriterionItem>, axesSwapped: Boolean): GradingGrid? {
        val firstLeaf = criteria.firstNotNullOfOrNull { it.leaves.firstOrNull() } ?: return null
        val levels = firstLeaf.options.map(::levelHeader).toImmutableList()
        val leafRows = criteria.flatMap { main -> main.leaves.map { leaf -> leafRow(main, leaf) } }
        return if (axesSwapped) {
            GradingGrid(
                axesSwapped = true,
                columns = leafRows.map { it.header }.toImmutableList(),
                rows = levels.mapIndexed { index, level -> levelRow(level, leafRows, index) }.toImmutableList(),
            )
        } else {
            GradingGrid(
                axesSwapped = false,
                columns = levels,
                rows = criteria.flatMap(::criterionRows).toImmutableList(),
            )
        }
    }

    /** A main with subs gets its group row first; a directly graded main is a single leaf row. */
    private fun criterionRows(main: GradingCriterionItem): List<GradingGridRow> {
        val leaves = main.leaves.map { leaf -> leafRow(main, leaf) }
        return if (main.isGradedDirectly) leaves else listOf(groupRow(main)) + leaves
    }

    private fun groupRow(main: GradingCriterionItem) = GradingGridRow.Group(
        key = main.criterionId,
        name = main.name,
        weightText = main.weightText,
        gradedCount = main.gradedCount,
        totalCount = main.totalCount,
        subtotalPercentText = main.subtotalPercentText,
        subtotalGradeName = main.subtotalGradeName,
        damagedCount = main.damagedCount,
        levelGoneCount = main.levelGoneCount,
    )

    private fun leafRow(main: GradingCriterionItem, leaf: GradingLeafItem) = GradingGridRow.Cells(
        header = GradingGridHeader.Leaf(
            key = leaf.criterionId,
            name = leaf.name,
            parentName = main.name.takeUnless { main.isGradedDirectly },
            weightInParentText = leaf.weightText.takeUnless { main.isGradedDirectly },
            shareText = leaf.shareText,
            canClear = leaf.canClear,
            isDamaged = leaf.isDamaged,
            isLevelGone = leaf.isLevelGone,
            quickPercent = leaf.quickPercent,
        ),
        cells = leaf.options.map { option -> cell(leaf.criterionId, option) }.toImmutableList(),
    )

    private fun levelRow(level: GradingGridHeader.Level, leafRows: List<GradingGridRow.Cells>, levelIndex: Int) =
        GradingGridRow.Cells(header = level, cells = leafRows.map { it.cells[levelIndex] }.toImmutableList())

    private fun levelHeader(option: GradingLevelOption) = GradingGridHeader.Level(
        key = option.levelKey,
        badgeText = option.badgeText,
        fullName = option.levelName.takeUnless { it == option.badgeText },
        startPercent = option.startPercent,
        endPercent = option.endPercent,
    )

    private fun cell(criterionId: String, option: GradingLevelOption) = GradingGridCell(
        criterionId = criterionId,
        levelKey = option.levelKey,
        text = option.text,
        isFallback = option.isFallback,
        isGradeLevel = option.isGradeLevel,
        isSelected = option.isSelected,
        enteredPercentText = option.enteredPercentText,
    )
}

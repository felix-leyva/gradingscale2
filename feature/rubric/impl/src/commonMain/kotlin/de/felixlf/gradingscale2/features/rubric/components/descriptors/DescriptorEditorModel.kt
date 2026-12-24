package de.felixlf.gradingscale2.features.rubric.components.descriptors

import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Phone and desktop share one model so counts, order and thresholds can never disagree between layouts. */
internal data class DescriptorEditorModel(
    val columns: ImmutableList<DescriptorLevelColumn>,
    val groups: ImmutableList<DescriptorCriterionGroup>,
) {
    private val leaves: ImmutableList<DescriptorLeafRow> = groups.flatMap { it.leaves }.toImmutableList()

    /** Selects the "grade"/"level" wording ("one text per grade", "one column per grade"). */
    val isGradeMode: Boolean = columns.isNotEmpty() && columns.all { it.rampIndex == null }
    val leafOrder: ImmutableList<String> = leaves.map { it.criterionId }.toImmutableList()
    val writtenTotal: Int = leaves.sumOf { it.writtenCount }
    val cellTotal: Int = leaves.size * columns.size

    /** > 7 levels → fixed-width cells + horizontal scroll (design: editor, grading and wizard all switch at 7). */
    val scrollsHorizontally: Boolean = scrollsHorizontally(columns.size)

    /** > 8 levels → 10 dp bars instead of 18 dp, so 16 levels (16×10 + 15×3 = 205 dp) fit a phone row (RubricTree). */
    val usesCompactBars: Boolean = columns.size > MAX_WIDE_BAR_LEVELS

    fun leafById(criterionId: String): DescriptorLeafRow? = leaves.firstOrNull { it.criterionId == criterionId }

    /** A host focus request ("Fill in") is only honoured for a cell that is still shown; otherwise it is dropped. */
    fun containsCell(cell: DescriptorCell): Boolean =
        leafById(cell.criterionId) != null && columns.any { it.levelKey == cell.levelKey }

    /** "Next criterion" wraps to the first leaf after the last (design: (i + 1) % n); null for an unknown id. */
    fun nextLeafId(criterionId: String): String? {
        val index = leafOrder.indexOf(criterionId)
        return if (index < 0) null else leafOrder[(index + 1) % leafOrder.size]
    }

    companion object {
        private const val MAX_FILL_COLUMNS = 7
        private const val MAX_WIDE_BAR_LEVELS = 8

        fun scrollsHorizontally(levelCount: Int): Boolean = levelCount > MAX_FILL_COLUMNS
    }
}

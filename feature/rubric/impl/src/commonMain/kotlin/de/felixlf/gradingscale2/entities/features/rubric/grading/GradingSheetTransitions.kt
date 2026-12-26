package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.GradingOrder
import de.felixlf.gradingscale2.utils.gradedPercentText

/** What the board's sheet does after a choice, an exact value or a clear; pure so the rules are unit-tested. */
internal object GradingSheetTransitions {
    /**
     * Level(c) open: auto-advance moves to the first ungraded leaf ([GradingOrder.nextAfterChoosing]) with an empty
     * field, or closes when everything is graded; without auto-advance it closes. Another sheet, or a choice on a
     * different leaf (#23's grid), leaves the sheet as it is.
     */
    fun afterChoice(
        sheet: GradingSheet?,
        criterionId: String,
        autoAdvance: Boolean,
        rubric: Rubric,
        expectedGraded: Set<String>,
    ): GradingSheet? {
        if (!sheet.isLevelOf(criterionId)) return sheet
        if (!autoAdvance) return null
        return GradingOrder.nextAfterChoosing(rubric, expectedGraded, criterionId)?.let { GradingSheet.Level(it, percentText = "") }
    }

    /** Closes Level(c) only (board clearGrade). */
    fun afterClear(sheet: GradingSheet?, criterionId: String): GradingSheet? = if (sheet.isLevelOf(criterionId)) null else sheet

    /**
     * The stored exact value as [gradedPercentText] ("88", "72.5", "91.99"), else "". Uses the result rule rather than
     * a plain cut so a parsed "91.99" (0.9198999999999999) is prefilled as "91.99", not "91.98": parsing the prefill
     * gives the stored fraction back, so pressing Set again changes nothing. A damaged value is not offered again.
     */
    fun prefill(grade: CriterionGrade?): String = grade?.takeUnless { it.isDamaged }?.exactPercent?.gradedPercentText().orEmpty()

    private fun GradingSheet?.isLevelOf(criterionId: String): Boolean = (this as? GradingSheet.Level)?.criterionId == criterionId
}

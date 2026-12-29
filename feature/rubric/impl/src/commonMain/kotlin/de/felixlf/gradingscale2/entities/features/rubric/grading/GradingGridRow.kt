package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableList

/** One line of the grid below the header row. */
internal sealed interface GradingGridRow {
    val key: String

    /** A main criterion with subs (board group row); directly graded mains have none. Only with criteria in rows. */
    data class Group(
        override val key: String,
        val name: String,
        val weightText: String,
        val gradedCount: Int,
        val totalCount: Int,
        /** Complete only: "90" (gradedPercentText) and the grade name; else the UI shows "2 of 3 graded" / "Not graded yet". */
        val subtotalPercentText: String?,
        val subtotalGradeName: String?,
        val damagedCount: Int = 0,
        val levelGoneCount: Int = 0,
    ) : GradingGridRow

    /** A sticky row header and one cell per column. */
    data class Cells(val header: GradingGridHeader, val cells: ImmutableList<GradingGridCell>) : GradingGridRow {
        override val key: String = header.key
    }
}

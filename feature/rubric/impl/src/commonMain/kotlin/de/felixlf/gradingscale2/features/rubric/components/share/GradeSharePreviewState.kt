package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown

/** One row of the sheet/dialog preview matrix: a breakdown plus what is highlighted in it. */
internal data class GradeSharePreviewState(
    val breakdown: GradeShareBreakdown,
    val selection: GradeShareSelection,
)

package de.felixlf.gradingscale2.oldapp

import kotlinx.collections.immutable.ImmutableList

/** The old database's rows, each list in the order they were stored. */
internal data class OldAppRows(
    val scales: ImmutableList<OldScale>,
    val grades: ImmutableList<OldGrade>,
    val weightedGrades: ImmutableList<OldWeightedGrade>,
)

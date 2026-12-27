package de.felixlf.gradingscale2.oldapp

import kotlinx.collections.immutable.ImmutableList

/** What gets written: only values the app's models accept, with ids that are unique. */
internal data class OldAppImportPlan(
    val scales: ImmutableList<ImportedScale>,
    val weightedGrades: ImmutableList<OldWeightedGrade>,
    val repairedValues: Int,
)

package de.felixlf.gradingscale2.entities.features.export

/** How many of the things a teacher knows by name are stored. */
data class ExportSummary(
    val rubrics: Int,
    val classes: Int,
    val students: Int,
    val evaluations: Int,
)

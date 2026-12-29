package de.felixlf.gradingscale2.entities.features.gradeexport

/** [rubricName] null = the rubric is gone; [doneCount] null = nothing can be calculated. */
internal data class ClassExportItem(
    val evaluationId: String,
    val name: String,
    val rubricName: String?,
    val doneCount: Int?,
    val studentCount: Int,
    val isSelected: Boolean,
)

package de.felixlf.gradingscale2.entities.features.rubric.evaluations

/** One rubric of the "New evaluation" form. [subject] tells two rubrics with the same name apart. */
internal data class EvaluationRubricOption(
    val rubricId: String,
    val name: String,
    val subject: String? = null,
) {
    val isNameMissing: Boolean = name.isBlank()
}

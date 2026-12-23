package de.felixlf.gradingscale2.entities.features.rubric.evaluations

/** One chip of the class filter. [className] is set for a class only and can be blank. */
internal data class EvaluationFilterOption(
    val filter: EvaluationFilter,
    val className: String = "",
    val isSelected: Boolean = false,
) {
    val key: String = EvaluationFilterCodec.encode(filter).orEmpty()
}

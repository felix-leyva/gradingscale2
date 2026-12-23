package de.felixlf.gradingscale2.entities.features.rubric.evaluations

/** The filter as a text, because Android saves only simple values. An unknown text means All. */
internal object EvaluationFilterCodec {
    private const val ARCHIVED = "archived"
    private const val CLASS_PREFIX = "class:"

    fun encode(filter: EvaluationFilter): String? = when (filter) {
        EvaluationFilter.All -> null
        EvaluationFilter.Archived -> ARCHIVED
        is EvaluationFilter.OfClass -> CLASS_PREFIX + filter.classId
    }

    fun decode(saved: String?): EvaluationFilter = when {
        saved == ARCHIVED -> EvaluationFilter.Archived
        saved != null && saved.startsWith(CLASS_PREFIX) -> EvaluationFilter.OfClass(saved.removePrefix(CLASS_PREFIX))
        else -> EvaluationFilter.All
    }
}

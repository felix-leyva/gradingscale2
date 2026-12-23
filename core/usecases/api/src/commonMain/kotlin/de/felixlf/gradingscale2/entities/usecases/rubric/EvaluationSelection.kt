package de.felixlf.gradingscale2.entities.usecases.rubric

/** Limits the evaluations before their grades are read, so a class page never loads the grades of all classes. */
sealed interface EvaluationSelection {
    data object All : EvaluationSelection

    data class OfClass(val classId: String) : EvaluationSelection

    /** Temporary: only for the list that is still opened for one rubric. */
    data class OfRubric(val rubricId: String) : EvaluationSelection
}

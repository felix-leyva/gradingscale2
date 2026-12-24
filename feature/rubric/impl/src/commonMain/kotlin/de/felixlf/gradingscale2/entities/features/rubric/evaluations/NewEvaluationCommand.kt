package de.felixlf.gradingscale2.entities.features.rubric.evaluations

internal sealed interface NewEvaluationCommand {
    /** [rubricId] = the form is for this rubric; null = the teacher chooses one. */
    data class Load(val rubricId: String?) : NewEvaluationCommand

    /**
     * [name] raw: the UIModel trims it, blank is allowed (spec §5.6). [chosenRubricId] counts only when the form is not
     * for one rubric.
     */
    data class Create(val name: String, val classId: String, val chosenRubricId: String? = null) : NewEvaluationCommand
}

package de.felixlf.gradingscale2.entities.features.rubric.wizard

/** The next session plus at most one effect for the UIModel to run (save, event). */
internal data class ReduceResult(
    val session: CreateRubricSession,
    val effect: WizardEffect? = null,
)

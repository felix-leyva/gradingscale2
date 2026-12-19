package de.felixlf.gradingscale2.entities.features.rubric.wizard

/** Step rules in one place so the phone footer and the desktop rail can never disagree (OQ-8). */
internal object WizardStepNavigator {
    fun next(step: WizardStep): WizardStep? = WizardStep.entries.getOrNull(step.ordinal + 1)

    fun previous(step: WizardStep): WizardStep? = WizardStep.entries.getOrNull(step.ordinal - 1)

    /**
     * Back is always allowed. Forward past Basics needs a grading scale (Levels/Descriptors cannot render without one);
     * forward past Levels needs valid levels — the ticket's single user-facing blocker.
     */
    fun canEnter(
        target: WizardStep,
        current: WizardStep,
        hasGradeScale: Boolean,
        levelsValid: Boolean,
    ): Boolean = when {
        target <= current -> true
        !hasGradeScale -> false
        else -> target <= WizardStep.Levels || levelsValid
    }
}

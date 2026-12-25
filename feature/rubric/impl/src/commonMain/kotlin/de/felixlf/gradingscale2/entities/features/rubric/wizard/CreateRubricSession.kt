package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.RubricDraft

/** Local wizard state in ONE MutableStateFlow so a draft edit and a step change can never interleave. */
internal data class CreateRubricSession(
    val draft: RubricDraft,
    val step: WizardStep,
    val isLeaveDialogOpen: Boolean,
    val isSaving: Boolean,
    /** Saved or discarded: only the closing event is still on its way to the route. */
    val isFinished: Boolean,
    /**
     * The scale this rubric is written for, set as soon as something is entered, because the last selected scale changes
     * with every scale the teacher looks at in Grades List. A copy and not only the id: the descriptors of a deleted
     * scale can only be carried over while its grades are known.
     */
    val fixedScale: GradeScale?,
    /**
     * The scale the descriptors are still written on, while the picked one has no levels yet: with more than 7 grades
     * they are only suggested after the pick, or after the 8th grade was added. Null as soon as the descriptors are
     * carried over.
     */
    val carryOverFrom: GradeScale?,
) {
    /** × / back on an untouched wizard closes at once: nothing to lose (OQ-6). Ignores the auto-suggestion. */
    val isPristine: Boolean = draft.isUntouched

    /** Null while the wizard only proposes a scale. A picked scale always has its id in the draft. */
    val ownScaleId: String? = draft.rubric.gradeScaleId.ifEmpty { null } ?: fixedScale?.id

    /** Keeps [scale] once something is entered, and refreshes the copy when the scale was changed; null changes nothing. */
    fun withFixedScale(scale: GradeScale?): CreateRubricSession =
        if (scale == null || (isPristine && fixedScale == null)) this else copy(fixedScale = scale)

    fun levelsValid(scale: GradeScale?): Boolean = scale?.let { draft.levels.canProceed(it) } ?: false

    /**
     * True when [scale], the own one with other grades, turns one level per grade into custom levels or back. Never after the
     * teacher chose a mode, and without a descriptor there is nothing to move.
     */
    fun changesModeWith(scale: GradeScale): Boolean = fixedScale != null &&
        draft.rubric.descriptors.isNotEmpty() &&
        draft.levels.resolvedMode(fixedScale) != draft.levels.resolvedMode(scale)

    /**
     * Null while there is nothing to lose, so a wizard already finished when Android saves does not come back. While
     * [isSaving] it is kept, as the write can still fail: if the write succeeds after that and then the process ends,
     * the wizard comes back and the rubric can be saved a second time.
     */
    fun toSnapshot(): WizardSnapshot? = if (isPristine || isFinished) null else WizardSnapshot(draft, step, fixedScale, carryOverFrom)

    companion object {
        val Initial: CreateRubricSession = CreateRubricSession(
            draft = RubricDraft.Empty,
            step = WizardStep.Basics,
            isLeaveDialogOpen = false,
            isSaving = false,
            isFinished = false,
            fixedScale = null,
            carryOverFrom = null,
        )

        fun from(snapshot: WizardSnapshot?): CreateRubricSession =
            if (snapshot == null) {
                Initial
            } else {
                Initial.copy(
                    draft = snapshot.draft,
                    step = snapshot.step,
                    fixedScale = snapshot.fixedScale,
                    carryOverFrom = snapshot.carryOverFrom,
                )
            }
    }
}

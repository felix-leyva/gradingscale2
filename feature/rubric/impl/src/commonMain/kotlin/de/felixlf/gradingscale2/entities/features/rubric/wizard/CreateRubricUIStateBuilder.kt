package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Maps the session plus the loaded scales to the screen state; `scales == null` means "still loading". */
internal object CreateRubricUIStateBuilder {
    fun build(
        session: CreateRubricSession,
        scales: ImmutableList<GradeScale>?,
        lastSelectedId: String?,
    ): CreateRubricUIState {
        val draft = session.draft
        val gradeScale = scales?.let { GradeScaleResolver.resolve(it, session.ownScaleId, session.fixedScale, lastSelectedId) }
        return CreateRubricUIState(
            isLoading = scales == null,
            step = session.step,
            name = draft.rubric.name,
            subject = draft.rubric.subject.orEmpty(),
            gradeScales = scales ?: persistentListOf(),
            gradeScale = gradeScale,
            isGradeScaleDeleted = scales != null && gradeScale == null && session.ownScaleId != null,
            criteria = draft.rubric.criteria,
            levelsDraft = draft.levels,
            levels = gradeScale?.let(draft::activeLevels) ?: persistentListOf(),
            descriptors = draft.rubric.descriptors,
            emptyDescriptorCells = gradeScale?.let(draft::emptyDescriptorCells) ?: persistentListOf(),
            isLeaveDialogOpen = session.isLeaveDialogOpen,
            isSaving = session.isSaving,
        )
    }
}

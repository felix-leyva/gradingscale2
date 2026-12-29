package de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog

import de.felixlf.gradingscale2.entities.usecases.rubric.RubricsUsingScale

/** What the question before a deletion knows about the graded rubrics on the scale. */
internal sealed interface DeleteGradeScaleUIState {
    /** The teacher waits: nobody should delete before the names are there. */
    data object Loading : DeleteGradeScaleUIState

    /** Must not look like "no rubric uses it", but a broken rubric must not make a scale undeletable either. */
    data object CannotTell : DeleteGradeScaleUIState

    data class Known(val rubrics: RubricsUsingScale) : DeleteGradeScaleUIState {
        val hidesResults: Boolean = rubrics.withLevelsOfScale.isNotEmpty() || rubrics.withOwnLevels.isNotEmpty()
    }
}

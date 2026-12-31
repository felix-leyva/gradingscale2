package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.RubricDraft

/** Local editor state in ONE flow (wizard pattern), so an edit and a busy / leave flag never interleave. */
internal data class EditRubricSession(
    val draft: RubricDraft,
    /** True while Duplicate, Use for evaluation or Back flushes, and from a deletion on; every command but Load is ignored meanwhile. */
    val isBusy: Boolean = false,
    /** Set when a leave flush failed; reset by any accepted edit and by any successful write. */
    val leaveFailed: Boolean = false,
    /**
     * The last live state of the scale, because its levels are needed when it is deleted while the editor is open. Used
     * only when its id is draft.rubric.gradeScaleId.
     */
    val lastScale: GradeScale? = null,
)

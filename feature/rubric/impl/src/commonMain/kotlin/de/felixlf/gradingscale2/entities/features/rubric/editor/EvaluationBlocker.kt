package de.felixlf.gradingscale2.entities.features.rubric.editor

/** Why a rubric cannot get an evaluation: grading it could store nothing. */
internal enum class EvaluationBlocker {
    NoGradeScale,

    /** The scale was deleted, and no other one can be chosen, because grades already use it. */
    LockedScaleDeleted,
    NoValidLevels,
}

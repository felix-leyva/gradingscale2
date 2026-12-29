package de.felixlf.gradingscale2.db.convergence

/** What a teacher's change may take away besides the thing it is about. */
internal enum class LossReason {
    /** Nothing: grades that go nevertheless are lost. */
    NONE,
    GRADE_CLEARED,

    /** Another rubric for the evaluation, or fewer criteria in the rubric. */
    RUBRIC_CHANGED,
    PUPIL_TAKEN_OUT,
}

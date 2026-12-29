package de.felixlf.gradingscale2.entities.daos

/** How [GradeScaleDao.restoreGradeScale] ended. Only [Restored] wrote anything. */
enum class RestoreGradeScaleResult {
    Restored,

    /** The id of the scale or of one of its grades is stored, also if that scale is too damaged to be read. */
    IdTaken,
    Failed,
}

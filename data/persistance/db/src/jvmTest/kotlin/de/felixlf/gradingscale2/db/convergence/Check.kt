package de.felixlf.gradingscale2.db.convergence

/** What has to be true at the end of a run, so that a test can say which part of the check caught something. */
internal enum class Check {
    /** Nothing threw, and nobody had to be stopped. */
    NO_EXCEPTION,

    /** Sync stops by itself when nobody works. */
    REST,
    LAST_ROUND_DONE,

    /** `syncable` holds only what the teacher is told about, and nothing after "OK to all". */
    NOTHING_WAITS,
    NO_OPEN_BATCH,
    NOTHING_PARKED,
    SYNC_STATE,
    SAME_TABLES,
    SAME_AS_SERVER,

    /** No grade that the teacher had replaced is back. */
    NO_OLD_GRADE,

    /** Whatever is gone was taken away by a teacher, or is on the list of grades set aside. */
    NOTHING_LOST,

    /** A rubric that was deleted and is back has all its criteria, levels and texts. */
    RETURNED_WHOLE,

    /** Only an evaluation brings a rubric back: one that was elsewhere at the deletion, or that a teacher made or changed later. */
    DELETED_STAYS,
    RUBRICS_LOAD,
    ROSTER_IS_CLASS,

    /** Every grade is on a leaf criterion of the rubric of its evaluation, and its pupil on the roster. */
    GRADES_FIT_RUBRIC,
    FOREIGN_KEYS,

    /** A "one per grade" rubric whose scale is gone has a copy of the levels. */
    LEVELS_KEPT,

    /** A new edit of each device still arrives on all others. */
    STILL_IN_SYNC,

    /** The outcome that a scripted case is about. */
    CASE_OUTCOME,
}

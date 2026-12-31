package de.felixlf.gradingscale2.entities.sync.store

/** `sync_notice.kind`. The names are stored and used by the SQL: never rename one. */
internal enum class NoticeKind {
    DELETED_ELSEWHERE,
    GRADES_SET_ASIDE,
    CLASS_IS_BACK,
    RUBRIC_COMBINED,
    LEVELS_GONE,
    SCALE_GONE,
    RUBRIC_IS_BACK,
}

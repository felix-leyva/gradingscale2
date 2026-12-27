package de.felixlf.gradingscale2.entities.sync.store

/**
 * Why a row is in `sync_parked`. The names are stored: never rename one. The [KnownRow] of a parked server row stays as it
 * was, except for [NEWER_SCHEMA].
 */
enum class ParkReason {
    MISSING_PARENT,
    UNDECODABLE,
    REFUSED,

    /** A local grade whose criterion is gone, not a server row. */
    LOST_CRITERION,

    /**
     * A row that waits for the last page of its pull: a tombstone, because deletions come after the upserts of all pages, a
     * rubric that would take grades along, and a grade whose criterion may come with such a rubric. After a complete pull three
     * kinds can be left: the grades of a deleted scale, while SQLite refuses to delete the scale, the tombstone of an unsent
     * grade, while a version of its rubric is parked, and those of a class and its members, while an evaluation of it is.
     */
    IN_USE,

    /**
     * `s` is higher than this app's, but the content could be read. If the row was applied, its [KnownRow] is written as
     * usual. The entry stays until this app knows that `s`, also when the row is later skipped.
     */
    NEWER_SCHEMA,
}

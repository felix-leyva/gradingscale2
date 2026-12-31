package de.felixlf.gradingscale2.entities.sync.store

/** Where a thing that sync brought back had been deleted, as far as this device knows. Stored in notices: never rename one. */
enum class DeletedWhere {
    /** Not sent yet, so certain. The device of the notice uses the thing. */
    HERE,

    /** On the device of the notice. This one uses the thing. */
    ELSEWHERE,

    /** `sync_row` does not know who sent a tombstone. The device of the notice uses the thing. */
    UNKNOWN,
}

package de.felixlf.gradingscale2.entities.sync.store

/** `sync_notice`, as the engine writes it. The screens read it through `SyncNotices`. */
interface NoticeBook {
    /**
     * One notice per kind and subject: it replaces the stored one under a new id and counts as unseen, so an OK for the old text
     * cannot hide the new one. [deviceId] is the `by` of the server row that caused it.
     *
     * A [NewNotice.RubricCombined] also keeps the parts of the stored one, because the teacher has not seen them yet. If the two
     * came from different devices, it names none. A [NewNotice.LevelsGone] does the same with its level keys, without those
     * that the rubric has again.
     *
     * Call it in the savepoint of the row, so that a refused row leaves no notice. Throws for a subject whose key the server
     * format cannot express.
     */
    suspend fun put(notice: NewNotice, deviceId: String?)

    /**
     * Drops what has stopped being true, so that a notice which is on no list, and so has no OK, cannot later tell the teacher's
     * own change as another device's.
     *
     * Of each [NewNotice.LevelsGone] the level keys that its rubric has again, and the notice if the rubric is gone, no key is
     * left or no grade lacks its level. One whose rubric cannot be read or whose scale is not stored is kept.
     *
     * A [NewNotice.ScaleGone] whose rubric is gone or names another scale, or whose scale is stored. One whose rubric has no
     * evaluation is kept, because one may still arrive.
     *
     * A [NewNotice.RubricIsBack] whose rubric is gone or has no evaluation, or one made weeks later would be named as the reason.
     *
     * Call it after the last page of a pull, when every row has had its chance to arrive.
     */
    suspend fun settle()
}

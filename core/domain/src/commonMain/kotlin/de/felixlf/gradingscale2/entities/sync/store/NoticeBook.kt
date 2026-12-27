package de.felixlf.gradingscale2.entities.sync.store

/** `sync_notice`, as the engine writes it. The screens read it through `SyncNotices`. */
interface NoticeBook {
    /**
     * One notice per kind and subject: it replaces the stored one under a new id and counts as unseen, so an OK for the old text
     * cannot hide the new one. [deviceId] is the `by` of the server row that caused it.
     *
     * A [NewNotice.RubricCombined] also keeps the parts of the stored one, because the teacher has not seen them yet. If the two
     * came from different devices, it names none.
     *
     * Call it in the savepoint of the row, so that a refused row leaves no notice. Throws for a subject whose key the server
     * format cannot express.
     */
    suspend fun put(notice: NewNotice, deviceId: String?)
}

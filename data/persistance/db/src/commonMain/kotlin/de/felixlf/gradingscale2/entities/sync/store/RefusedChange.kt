package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice

/** A `FAILED` entry with the names of now, comparable. */
internal data class RefusedChange(
    val key: RowKey,
    val name: String?,
    val evaluationName: String?,
    val isDeletion: Boolean,
    val code: String,
) {
    fun toSyncNotice(): SyncNotice = SyncNotice.NotAccepted(key, name, evaluationName, isDeletion, code)

    override fun toString() = "RefusedChange(${key.collection}, $code)"
}

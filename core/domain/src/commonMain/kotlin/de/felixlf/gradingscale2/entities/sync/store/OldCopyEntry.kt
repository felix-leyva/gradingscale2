package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase

/**
 * An unsent change of an old copy (#117). [sentRev] and [sentHash]: what this device last put into a batch for the row; both are
 * null if nothing, and only the hash is null for a deletion. [hash]: the content of the row when the copy was found, null if it was
 * deleted or damaged then. [base]: that content for a rubric, as [SyncBase.of] has it, else null. Not a data class: [base] holds
 * names.
 */
class OldCopyEntry(
    val key: RowKey,
    val sentRev: Long?,
    val sentHash: String?,
    val hash: String?,
    val base: String?,
) {
    /** Whether the server's version is the one that this device sent itself. [hash]: null for a deletion. */
    fun isVersionSent(rev: Long, hash: String?): Boolean = sentRev == rev && sentHash == hash

    /**
     * Whether the row, now [row], was still there when the copy was found. The teacher has deleted it since if it has a `PENDING`
     * entry too, else it went with its parent.
     */
    fun isGoneSince(row: LocalRow): Boolean = row == LocalRow.Gone && hash != null
}

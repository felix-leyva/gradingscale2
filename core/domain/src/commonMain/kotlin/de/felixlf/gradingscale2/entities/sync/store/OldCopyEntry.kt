package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase

/**
 * An unsent change of an old copy (#117). [sentRev] and [sentHash]: what this device last put into a batch for the row; both are
 * null if nothing, and only the hash is null for a deletion. [base]: a stored rubric as it was when
 * the copy was found, as [SyncBase.of] has it, else null. Not a data class: [base] holds names.
 */
class OldCopyEntry(
    val key: RowKey,
    val sentRev: Long?,
    val sentHash: String?,
    val base: String?,
)

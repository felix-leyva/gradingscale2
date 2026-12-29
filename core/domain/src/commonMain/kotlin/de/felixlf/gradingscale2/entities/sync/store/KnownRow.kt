package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase

/**
 * What the server is known to have. [hash] is null for a tombstone or unreadable content, [base] is [SyncBase.of] the
 * server's content. After [KnownRows.forgetRevisions] [rev] is 0, and the rest is what the server had before. Not a data
 * class: [base] holds names.
 */
class KnownRow(
    val key: RowKey,
    val rev: Long,
    val isDeleted: Boolean,
    val hash: String?,
    val base: String?,
)

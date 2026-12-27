package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey

/** A row whose entry a deletion ends, as it was before the deletion. */
internal class UnsentRow(
    val key: RowKey,
    val version: LocalVersion,
)

package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/** The rows of a batch so far, within the limits of §6.5. */
internal class BatchDraft private constructor(
    private val deviceId: String,
    private val maxRows: Int,
    private val bytes: Int,
    val rows: PersistentList<BatchRow>,
    val keys: PersistentSet<RowKey>,
) {
    val isFull: Boolean = rows.size >= maxRows

    constructor(deviceId: String, maxRows: Int = MAX_ROWS) :
        this(deviceId, maxRows, bytes = 0, rows = persistentListOf(), keys = persistentSetOf())

    /** Null if there is no room. A row that is too large for any batch goes alone. */
    fun plus(row: BatchRow): BatchDraft? {
        val newBytes = bytes + SyncBatchEncoder.sizeOf(row.write, deviceId)
        val hasRoom = rows.isEmpty() || (!isFull && newBytes <= MAX_BYTES)
        return if (hasRoom) BatchDraft(deviceId, maxRows, newBytes, rows.adding(row), keys.adding(row.frozen.key)) else null
    }

    companion object {
        const val MAX_ROWS = 500

        /** Of the rows alone; the ack adds a few hundred. */
        const val MAX_BYTES = 1_000_000
    }
}

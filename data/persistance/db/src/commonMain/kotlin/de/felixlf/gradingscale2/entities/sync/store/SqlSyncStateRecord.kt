package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SyncQueries
import de.felixlf.gradingscale2.SyncStoreQueries

internal class SqlSyncStateRecord(
    private val queries: SyncStoreQueries,
    private val syncQueries: SyncQueries,
) : SyncStateRecord {
    override suspend fun read(): SyncState {
        val stored = queries.selectState().awaitAsOneOrNull() ?: throw FailedTransaction(LOST_ROW)
        return SyncState(
            uid = stored.uid,
            deviceId = stored.device_id,
            epoch = stored.epoch,
            nextSeq = stored.next_seq,
            cursor = stored.cursor,
            isCapturing = stored.capture != 0L,
        )
    }

    override suspend fun setCapture(isOn: Boolean) = requireOneRow(syncQueries.setCapture(if (isOn) 1L else 0L))

    override suspend fun setNextSeq(seq: Long) = requireOneRow(queries.setNextSeq(seq))

    override suspend fun setEpoch(epoch: Long) = requireOneRow(queries.setEpoch(epoch))

    override suspend fun setCursor(updatedAt: Long) = requireOneRow(queries.setCursor(updatedAt))

    private fun requireOneRow(changedRows: Long) = failTransactionUnless(changedRows == 1L) { LOST_ROW }

    private companion object {
        const val LOST_ROW = "sync_state has lost its row"
    }
}

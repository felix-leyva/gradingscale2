package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsOne
import de.felixlf.gradingscale2.SyncQueries
import de.felixlf.gradingscale2.SyncStoreQueries

internal class SqlSyncStateRecord(
    private val queries: SyncStoreQueries,
    private val syncQueries: SyncQueries,
) : SyncStateRecord {
    override suspend fun read(): SyncState = queries.selectState().awaitAsOne().let {
        SyncState(
            uid = it.uid,
            deviceId = it.device_id,
            epoch = it.epoch,
            nextSeq = it.next_seq,
            cursor = it.cursor,
            isCapturing = it.capture != 0L,
        )
    }

    override suspend fun setCapture(isOn: Boolean) = requireOneRow(syncQueries.setCapture(if (isOn) 1L else 0L))

    override suspend fun setNextSeq(seq: Long) = requireOneRow(queries.setNextSeq(seq))

    override suspend fun setEpoch(epoch: Long) = requireOneRow(queries.setEpoch(epoch))

    override suspend fun setCursor(updatedAt: Long) = requireOneRow(queries.setCursor(updatedAt))

    private fun requireOneRow(changedRows: Long) = check(changedRows == 1L) { "sync_state has lost its row" }
}

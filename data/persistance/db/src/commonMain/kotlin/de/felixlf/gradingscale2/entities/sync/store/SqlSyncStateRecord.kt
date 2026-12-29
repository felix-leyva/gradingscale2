package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.SyncQueries
import de.felixlf.gradingscale2.SyncStoreQueries
import de.felixlf.gradingscale2.entities.sync.requireSyncDeviceId

internal class SqlSyncStateRecord(
    private val queries: SyncStoreQueries,
    private val syncQueries: SyncQueries,
) : SyncStateRecord {
    override suspend fun read(): SyncState {
        val stored = queries.selectState().awaitAsOneOrNull() ?: throw FailedTransaction(LOST_ROW)
        return SyncState(
            uid = stored.uid,
            deviceId = stored.device_id,
            accountEmail = stored.account_email,
            epoch = stored.epoch,
            nextSeq = stored.next_seq,
            cursor = stored.cursor,
            isCapturing = stored.capture != 0L,
            isFirstSyncDone = stored.first_sync_done != 0L,
            installationId = stored.installation_id,
            resync = stored.resync?.let { Resync(ResyncReason.valueOf(it), stored.resync_epoch) },
        )
    }

    override suspend fun setCapture(isOn: Boolean) = requireOneRow(syncQueries.setCapture(if (isOn) 1L else 0L))

    override suspend fun setNextSeq(seq: Long) = requireOneRow(queries.setNextSeq(seq))

    override suspend fun setEpoch(epoch: Long) = requireOneRow(queries.setEpoch(epoch))

    override suspend fun setCursor(updatedAt: Long) = requireOneRow(queries.setCursor(updatedAt))

    override suspend fun adopt(owner: NewOwner) = requireOneRow(
        changedRows = queries.adoptOwner(
            uid = owner.uid,
            deviceId = owner.deviceId,
            email = owner.email,
            installationId = owner.installationId,
        ),
        problem = "The data has an owner, or $LOST_ROW",
    )

    override suspend fun beginOldCopy(deviceId: String, installationId: String) {
        requireSyncDeviceId(deviceId)
        requireOneRow(
            changedRows = queries.beginOldCopy(deviceId = deviceId, installationId = installationId, reason = ResyncReason.OLD_COPY.name),
            problem = NOT_RESETTABLE,
        )
    }

    override suspend fun beginOtherEpoch(epoch: Long) = requireOneRow(
        changedRows = queries.beginOtherEpoch(reason = ResyncReason.OTHER_EPOCH.name, epoch = epoch),
        problem = NOT_RESETTABLE,
    )

    override suspend fun endResync() =
        requireOneRow(queries.endResync(), problem = "No full download without a known epoch, or $LOST_ROW")

    override suspend fun setFirstSyncDone() =
        requireOneRow(queries.setFirstSyncDone(), problem = "The data has no owner, or $LOST_ROW")

    private fun requireOneRow(changedRows: Long, problem: String = LOST_ROW) =
        failTransactionUnless(changedRows == 1L) { problem }

    private companion object {
        const val LOST_ROW = "sync_state has lost its row"
        const val NOT_RESETTABLE = "The data has no owner, a batch is in flight, or $LOST_ROW"
    }
}

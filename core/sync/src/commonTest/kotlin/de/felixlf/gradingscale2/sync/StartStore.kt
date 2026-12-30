package de.felixlf.gradingscale2.sync

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.sync.store.KnownDevices
import de.felixlf.gradingscale2.entities.sync.store.KnownRows
import de.felixlf.gradingscale2.entities.sync.store.LocalChanges
import de.felixlf.gradingscale2.entities.sync.store.LocalData
import de.felixlf.gradingscale2.entities.sync.store.LocalRowWriter
import de.felixlf.gradingscale2.entities.sync.store.LocalRows
import de.felixlf.gradingscale2.entities.sync.store.NewOwner
import de.felixlf.gradingscale2.entities.sync.store.NoticeBook
import de.felixlf.gradingscale2.entities.sync.store.Outbox
import de.felixlf.gradingscale2.entities.sync.store.ParkedRows
import de.felixlf.gradingscale2.entities.sync.store.Resync
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrades
import de.felixlf.gradingscale2.entities.sync.store.StoredRelations
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.store.SyncStateRecord
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Only `sync_state`, for what happens before the first round. A transaction that asks for more fails, as with a database that
 * cannot be read: rounds are tested against real SQL in `:data:persistance:db`.
 */
internal class StartStore(var stored: SyncState = NO_OWNER) : SyncStore {
    /** Each step of a reset, in order. */
    val log = mutableListOf<String>()
    var isBusy = false

    /** Runs before the block of each transaction, like a write of somebody else that came first. */
    var beforeTransaction: () -> Unit = {}

    private val record = object : SyncStateRecord {
        override suspend fun read(): SyncState = stored

        override suspend fun beginOldCopy(deviceId: String, installationId: String) {
            log += "reset"
            stored = stored.copy(
                deviceId = deviceId,
                installationId = installationId,
                epoch = null,
                resync = Resync(ResyncReason.OLD_COPY, stored.epoch),
            )
        }

        override suspend fun setCapture(isOn: Boolean) = error(NOT_HERE)

        override suspend fun setNextSeq(seq: Long) = error(NOT_HERE)

        override suspend fun setEpoch(epoch: Long) = error(NOT_HERE)

        override suspend fun setCursor(updatedAt: Long) = error(NOT_HERE)

        override suspend fun adopt(owner: NewOwner) = error(NOT_HERE)

        override suspend fun beginOtherEpoch(epoch: Long) = error(NOT_HERE)

        override suspend fun endResync() = error(NOT_HERE)

        override suspend fun setFirstSyncDone() = error(NOT_HERE)
    }

    private val transaction = object : SyncTransaction {
        override val state = record
        override val changes: LocalChanges = object : LocalChanges by ReadingTransaction(pending = emptyList()).changes {
            override suspend fun setAsOldCopy() {
                log += "changes"
            }
        }
        override val localRows: LocalRows get() = error(NOT_HERE)
        override val rowWriter: LocalRowWriter get() = error(NOT_HERE)
        override val knownRows: KnownRows get() = error(NOT_HERE)
        override val parkedRows: ParkedRows get() = error(NOT_HERE)
        override val setAsideGrades: SetAsideGrades get() = error(NOT_HERE)
        override val notices: NoticeBook get() = error(NOT_HERE)
        override val devices: KnownDevices get() = error(NOT_HERE)
        override val relations: StoredRelations get() = error(NOT_HERE)
        override val outbox: Outbox get() = error(NOT_HERE)
        override val localData: LocalData get() = error(NOT_HERE)

        override suspend fun <T> savepoint(block: suspend SyncTransaction.() -> T): Option<T> = error(NOT_HERE)
    }

    override suspend fun <T> transaction(block: suspend SyncTransaction.() -> T): Option<T> {
        beforeTransaction()
        return try {
            if (isBusy) None else Some(transaction.block())
        } catch (_: IllegalStateException) {
            None
        }
    }

    companion object {
        private const val NOT_HERE = "not here"

        val NO_OWNER = SyncState(
            uid = null,
            deviceId = null,
            accountEmail = null,
            epoch = null,
            nextSeq = 1,
            cursor = 0,
            isCapturing = false,
            isFirstSyncDone = false,
            installationId = null,
            resync = null,
        )

        val OWNED = NO_OWNER.copy(uid = "a", deviceId = "device-a", epoch = 4, isCapturing = true, installationId = "here")
    }
}

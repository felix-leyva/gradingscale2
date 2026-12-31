package de.felixlf.gradingscale2.sync

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.KnownDevices
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.KnownRows
import de.felixlf.gradingscale2.entities.sync.store.LocalChanges
import de.felixlf.gradingscale2.entities.sync.store.LocalData
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRowWriter
import de.felixlf.gradingscale2.entities.sync.store.LocalRows
import de.felixlf.gradingscale2.entities.sync.store.NoticeBook
import de.felixlf.gradingscale2.entities.sync.store.OldCopyEntry
import de.felixlf.gradingscale2.entities.sync.store.Outbox
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import de.felixlf.gradingscale2.entities.sync.store.ParkedRows
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrades
import de.felixlf.gradingscale2.entities.sync.store.StoredRelations
import de.felixlf.gradingscale2.entities.sync.store.SyncStateRecord
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * What the builder reads, and a log of what it ends. No fake store: whatever depends on triggers, transactions or the
 * outbox is tested against real SQL in `:data:persistance:db`, and is an error here.
 */
internal class ReadingTransaction(
    private val pending: List<RowKey>,
    present: List<SyncItem> = emptyList(),
    private val damaged: Set<RowKey> = emptySet(),
    known: List<KnownRow> = emptyList(),
    private val failedKeys: Set<RowKey> = emptySet(),
    private val heldKeys: Set<String> = emptySet(),
    private val heldTombstoneKeys: Set<String> = emptySet(),
    private val oldCopies: List<OldCopyEntry> = emptyList(),
) : SyncTransaction {
    private val items = present.associateBy { it.key }
    private val serverRows = known.associateBy { it.key }
    val readKeys = mutableListOf<RowKey>()

    /** Keys whose [KnownRow] was asked for. */
    val lookedUpKeys = mutableListOf<RowKey>()
    val dropped = mutableListOf<RowKey>()

    /** `student id: code`. */
    val failed = mutableListOf<String>()

    override val localRows = object : LocalRows {
        override suspend fun read(key: RowKey): LocalRow {
            readKeys += key
            return if (key in damaged) LocalRow.Damaged else items[key]?.let { LocalRow.Present(it) } ?: LocalRow.Gone
        }

        override suspend fun gradeScale(id: String) = error("not read")
    }

    override val changes = object : LocalChanges {
        override suspend fun pending(): ImmutableList<RowKey> = pending.toImmutableList()

        override suspend fun drop(key: RowKey) {
            dropped += key
        }

        override suspend fun settle(key: RowKey, status: SyncableStatus, error: String?) {
            failed += "${key.components.first()}: $status $error"
        }

        override suspend fun mark(key: RowKey) = error("not read")

        override suspend fun unsent(key: RowKey): SyncableStatus? = when (key) {
            in pending -> SyncableStatus.PENDING
            in failedKeys -> SyncableStatus.FAILED
            else -> null
        }

        override suspend fun failed(error: String, collection: SyncCollectionType) = error("not read")

        override suspend fun hasFailed() = error("not read")

        override suspend fun setAsOldCopy() = error("not read")

        override suspend fun ofOldCopy() = error("not read")

        override suspend fun oldCopy(key: RowKey): OldCopyEntry? = oldCopies.firstOrNull { it.key == key }

        override suspend fun dropOldCopy(key: RowKey) = error("not read")

        override suspend fun settleOldCopy(key: RowKey) = error("not read")
    }

    override val knownRows = object : KnownRows {
        override suspend fun find(key: RowKey): KnownRow? {
            lookedUpKeys += key
            return serverRows[key]
        }

        override suspend fun put(row: KnownRow) = error("not read")

        override suspend fun forgetRevisions() = error("not read")

        override suspend fun withoutRevision() = error("not read")

        override suspend fun remove(key: RowKey) = error("not read")
    }

    override val parkedRows = object : ParkedRows {
        override suspend fun all() = error("not read")

        override suspend fun park(row: ParkedRow) = error("not read")

        override suspend fun remove(rowKey: String) = error("not read")

        override suspend fun removeAll() = error("not read")

        override suspend fun heldKeys(): ImmutableSet<String> = heldKeys.toImmutableSet()

        override suspend fun heldTombstoneKeys(): ImmutableSet<String> = heldTombstoneKeys.toImmutableSet()
    }

    override val rowWriter: LocalRowWriter get() = error("not read")
    override val setAsideGrades: SetAsideGrades get() = error("not read")
    override val notices: NoticeBook get() = error("not read")
    override val devices: KnownDevices get() = error("not read")
    override val relations: StoredRelations get() = error("not read")
    override val outbox: Outbox get() = error("not read")
    override val state: SyncStateRecord get() = error("not read")
    override val localData: LocalData get() = error("not read")

    override suspend fun <T> savepoint(block: suspend SyncTransaction.() -> T): Option<T> = error("not read")
}

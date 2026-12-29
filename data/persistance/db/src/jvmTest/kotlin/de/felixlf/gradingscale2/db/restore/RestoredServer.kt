package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.ServerAccount
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.sync.RoundResult
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.assertEquals

// What a device of `PullTestDevice.syncedTest` finds after a restore: it knew the samples at `rev` 3 and epoch 1.

/**
 * As the script leaves the account: every row raised, [changed] instead of the samples, a tombstone for [deleted], in the
 * order of the script and in parts of [rowsPerPart], each with a time of its own.
 */
internal fun PullTestDevice.restore(
    changed: List<SyncItem> = emptyList(),
    deleted: List<RowKey> = emptyList(),
    epoch: Long = 2,
    rowsPerPart: Int = 5,
) {
    val changedByKey = changed.associateBy { it.key }
    val samples = SyncRowSamples.all.associateBy { it.key }
    val living = SyncRowSamples.all.map { changedByKey[it.key] ?: it }.filterNot { it.key in deleted }
    val (gradesGone, othersGone) = deleted.partition { it.collection == SyncCollectionType.CriterionGrades }
    val inOrder = othersGone.sortedByDescending { it.collection }
    val writes: List<() -> Unit> = gradesGone.map { key -> { account.delete(key, nextRev(key)) } } +
        living.map { item -> { account.put(item, nextRev(item.key)) } } +
        inOrder.map { key -> { account.delete(key, nextRev(key), kept = samples[key] as? SyncItem.SchoolClass) } }
    writes.chunked(rowsPerPart).forEach { part -> account.batch { part.forEach { it() } } }
    account.setEpoch(epoch)
}

internal fun PullTestDevice.nextRev(key: RowKey): Long = (serverRow(key)?.getValue("rev")?.jsonPrimitive?.long ?: 0) + 1

internal fun PullTestDevice.serverRow(key: RowKey): JsonObject? =
    account.server.read("users/${world.uid}/rows/${ServerAccount.encoded(key)}") as? JsonObject

internal fun PullTestDevice.isAliveOnServer(key: RowKey): Boolean = serverRow(key)?.let { "deletedAt" !in it } ?: false

/** The account never had these rows, or lost all trace of them. */
internal fun PullTestDevice.forgetOnServer(keys: Collection<RowKey>) =
    keys.forEach { account.server.write("users/${world.uid}/rows/${ServerAccount.encoded(it)}", JsonNull) }

/** As a bug of another app version would leave it, on a new revision. */
internal fun PullTestDevice.makeUnreadable(key: RowKey) = account.putRaw(ServerAccount.encoded(key)) { time ->
    JsonObject(account.row(key) + ServerAccount.envelope(nextRev(key), time) + ("v" to JsonPrimitive("?")))
}

/** Of the samples: [key] and everything below it. */
internal fun withChildren(key: RowKey): Set<RowKey> =
    SyncRowSamples.all.fold(setOf(key)) { found, item ->
        if (item.parents.any { it in found }) found + item.key else found
    }

internal suspend fun PullTestDevice.round(transport: SyncTransport = world.transport): RoundResult =
    world.roundWith(transport, rubricArrivals = { arrivals += it })

internal suspend fun PullTestDevice.assertRound(message: String = "") = assertEquals(RoundResult.Done, round(), message)

internal suspend fun PullTestDevice.epochAndResync(): Pair<Long?, String?> =
    world.inStore { state.read() }.let { it.epoch to it.resync?.reason?.name }

/** Nothing else than what the teacher was told about is left. */
internal suspend fun PullTestDevice.assertInSyncAfterNotice() {
    world.driver.sql("DELETE FROM syncable WHERE status = 'DISCARDED'")
    world.assertInSync()
}

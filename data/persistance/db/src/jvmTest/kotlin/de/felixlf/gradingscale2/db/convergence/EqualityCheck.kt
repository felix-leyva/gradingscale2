package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.ServerAccount
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.SyncedTable
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/** All devices have the same, and the same as the server. */
internal object EqualityCheck {
    private const val ALL_ROWS = 10_000

    /** Of each device to the first one, column by column. */
    fun differences(tables: Map<String, StoredTables>): List<ConvergenceProblem> {
        val (firstDevice, first) = tables.entries.first()
        return tables.entries.drop(1).flatMap { (device, other) ->
            SyncedTable.entries.filter { first.of(it) != other.of(it) }.map { table ->
                val onlyFirst = first.of(table) - other.of(table)
                val onlyOther = other.of(table) - first.of(table)
                ConvergenceProblem(Check.SAME_TABLES, "$table: only $firstDevice $onlyFirst, only $device $onlyOther")
            }
        }
    }

    suspend fun differencesToServer(world: SyncWorld, transport: SyncTransport): List<ConvergenceProblem> {
        val page = transport.pull(since = 0, until = Long.MAX_VALUE, limit = ALL_ROWS).getOrNull()
        if (page == null || page.nextSince != null || page.unreadable.isNotEmpty()) return listOf(problem(world, "server not readable"))
        val onServer = page.rows.filter { it.deletedAt == null }
            .associate { row -> row.rowKey to row.content.fold({ "$it" }, { item -> item?.let(ContentHash::of) }) }
        val stored = StoredTables.of(world).keys.associate { ServerAccount.encoded(it) to hashOf(world, it) }
        return (onServer.keys + stored.keys).filter { onServer[it] != stored[it] }.sorted()
            .map { problem(world, "$it: here ${stored[it] ?: "missing"}, server ${onServer[it] ?: "missing"}") }
    }

    private suspend fun hashOf(world: SyncWorld, key: RowKey): String = world.inStore {
        when (val row = localRows.read(key)) {
            is LocalRow.Present -> ContentHash.of(row.item)
            else -> "$row"
        }
    }

    private fun problem(world: SyncWorld, detail: String) = ConvergenceProblem(Check.SAME_AS_SERVER, "${world.deviceId} $detail")
}

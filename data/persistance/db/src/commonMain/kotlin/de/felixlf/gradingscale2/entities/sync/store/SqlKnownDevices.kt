package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.SelectDevices
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice

internal class SqlKnownDevices(private val queries: SyncNoticeQueries) : KnownDevices {
    override suspend fun replaceAll(devices: List<AccountDevice>) {
        val stored = queries.selectDevices().awaitAsList()
        val ownId = stored.firstOrNull(SelectDevices::is_own)?.id
        if (stored.map { it.toAccountDevice() }.comparable(ownId) == devices.comparable(ownId)) return
        queries.deleteDevices()
        devices.forEach { queries.insertDevice(it.id, it.name, it.kind?.wireName, it.lastSeen) }
    }

    private fun List<AccountDevice>.comparable(ownId: String?): Set<AccountDevice> =
        map { if (it.id == ownId) it.copy(lastSeen = 0) else it }.toSet()
}

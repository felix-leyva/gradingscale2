package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRows
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Which rubrics one page changes: what was stored before a write is compared with what is stored at the end of the page. So a
 * write that was undone tells nothing, and neither does one of the same content.
 */
internal class RubricArrivalWatch(private val localRows: LocalRows) {
    private val beforeWrites = mutableMapOf<RowKey, Before>()

    /** False for most pages, which have nothing to compare. */
    val hasWrites: Boolean get() = beforeWrites.isNotEmpty()

    /** Call it before a write of the rubric [key]. [deviceId] wrote the server's row that asks for it. */
    suspend fun beforeWrite(key: RowKey, deviceId: String) {
        val content = contentOf(key)
        val first = beforeWrites[key]
        // The device of the first write that changes something: one that was undone left the content as it was.
        if (first == null || first.content == content) beforeWrites[key] = Before(content, deviceId)
    }

    /** A rubric that was not stored before is left out: no screen can have it open. */
    suspend fun arrivals(): ImmutableList<RubricArrival> = beforeWrites.mapNotNull { (key, before) ->
        val content = contentOf(key)
        if (before.content == null || content == null || content == before.content) return@mapNotNull null
        RubricArrival(rubricId = key.components.first(), deviceId = before.deviceId)
    }.toImmutableList()

    /** Without the place in the list and the source, which no screen of the rubric shows. Null: not stored, or damaged. */
    private suspend fun contentOf(key: RowKey): String? {
        val rubric = (localRows.read(key) as? LocalRow.Present)?.item as? SyncItem.Rubric ?: return null
        return ContentHash.of(SyncItem.Rubric(rubric.rubric, sortKey = 0))
    }

    private class Before(val content: String?, val deviceId: String)
}

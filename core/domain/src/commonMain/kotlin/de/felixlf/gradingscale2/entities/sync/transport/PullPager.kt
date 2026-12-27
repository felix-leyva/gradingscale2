package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.ServerRow
import de.felixlf.gradingscale2.entities.sync.SyncRowDecoder
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Turns the server's answer to "rows ordered by `updatedAt`" into a page. All rows of one batch share their
 * `updatedAt` and the query has no key to continue from, so a page which holds only one time is asked again with
 * twice the limit; otherwise paging would not advance. Everything is judged before decoding, so that a row nobody can
 * read does not make a full page look like the last one.
 */
object PullPager {
    /** [query] answers with the first n rows of the range, as the object the server sends, or `null`. */
    suspend fun page(
        limit: Int,
        query: suspend (limit: Int) -> Either<TransportError, JsonElement>,
    ): Either<TransportError, PullPage> = either {
        require(limit > 0) { "A page needs a limit" }
        var asked = limit
        var rows = rowsOf(query(asked).bind()) ?: raise(TransportError.BadAnswer)
        while (rows.size >= asked && rows.values.map(::updatedAt).distinct().size == 1) {
            asked *= 2
            rows = rowsOf(query(asked).bind()) ?: raise(TransportError.BadAnswer)
        }
        val newestUpdatedAt = rows.values.mapNotNull(::updatedAt).maxOrNull()
        val nextSince = if (rows.size >= asked) newestUpdatedAt else null
        decode(rows, nextSince, newestUpdatedAt)
    }

    private fun rowsOf(answer: JsonElement): JsonObject? = when (answer) {
        JsonNull -> JsonObject(emptyMap())
        is JsonObject -> answer
        else -> null
    }

    private fun updatedAt(row: JsonElement): Long? = wholeNumber(row, "updatedAt")

    private fun wholeNumber(row: JsonElement, field: String): Long? = ((row as? JsonObject)?.get(field) as? JsonPrimitive)?.longOrNull

    private fun decode(rows: JsonObject, nextSince: Long?, newestUpdatedAt: Long?): PullPage {
        val decoded = rows.entries
            .sortedWith(compareBy<Map.Entry<String, JsonElement>> { updatedAt(it.value) }.thenBy { it.key })
            .map { (key, row) -> SyncRowDecoder.decode(key, row).mapLeft { UnreadableRow(key, it, wholeNumber(row, "rev"), row) } }
        return PullPage(
            rows = decoded.mapNotNull<Either<UnreadableRow, ServerRow>, ServerRow> { it.getOrNull() }.toImmutableList(),
            unreadable = decoded.mapNotNull { it.leftOrNull() }.toImmutableList(),
            nextSince = nextSince,
            newestUpdatedAt = newestUpdatedAt,
        )
    }
}

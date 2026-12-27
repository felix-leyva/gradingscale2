package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.DecodeProblem
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class PullPagerTest {
    private val asked = mutableListOf<Int>()

    private companion object {
        const val PUPIL_NAME = "Ada Example"
    }

    private fun row(updatedAt: Long) = buildJsonObject {
        put("c", "students")
        put("s", 1)
        put("rev", 1)
        put("updatedAt", updatedAt)
        put("by", "phone")
    }

    /** No schema, so the envelope cannot be read. */
    private fun broken(updatedAt: Long, rev: JsonElement? = JsonPrimitive(1)) = buildJsonObject {
        put("c", "students")
        rev?.let { put("rev", it) }
        put("updatedAt", updatedAt)
        put("by", "phone")
        put("v", buildJsonObject { put("name", PUPIL_NAME) })
    }

    /** Answers like the server: the first rows of the range, in no particular order in the object. */
    private fun server(vararg rows: Pair<String, Long>): suspend (Int) -> Either<TransportError, JsonElement> = { limit ->
        asked += limit
        val first = rows.sortedBy { it.second }.take(limit).reversed()
        JsonObject(first.associate { (id, at) -> "students~$id" to row(at) }).right()
    }

    private suspend fun page(limit: Int, query: suspend (Int) -> Either<TransportError, JsonElement>) =
        PullPager.page(limit, query).getOrNull()!!

    @Test
    fun anEmptyNodeIsAnEmptyLastPage() = runTest {
        val page = page(2) { JsonNull.right() }

        assertEquals(emptyList(), page.rows)
        assertNull(page.nextSince)
        assertNull(page.newestUpdatedAt)
    }

    @Test
    fun aPageWhichIsNotFullIsTheLastOne() = runTest {
        val page = page(3, server("b" to 2, "a" to 1))

        assertEquals(listOf("students~a", "students~b"), page.rows.map { it.rowKey })
        assertNull(page.nextSince)
        assertEquals(listOf(3), asked)
    }

    @Test
    fun aFullPageGoesOnAtItsLatestTime() = runTest {
        val page = page(3, server("c" to 7, "a" to 5, "b" to 5, "d" to 9))

        assertEquals(listOf("students~a", "students~b", "students~c"), page.rows.map { it.rowKey })
        assertEquals(7, page.nextSince)
        assertEquals(7, page.newestUpdatedAt)
        assertEquals(listOf(3), asked)
    }

    @Test
    fun aPageOfOneTimeIsAskedAgainUntilItShowsAnotherTime() = runTest {
        val page = page(2, server("a" to 5, "b" to 5, "c" to 5, "d" to 5, "e" to 5, "f" to 8, "g" to 9))

        assertEquals(listOf(2, 4, 8), asked)
        assertEquals(7, page.rows.size)
        assertNull(page.nextSince)
    }

    @Test
    fun aDoubledPageWhichIsStillFullHasANextPage() = runTest {
        val page = page(2, server("a" to 5, "b" to 5, "c" to 5, "d" to 6, "e" to 9))

        assertEquals(listOf(2, 4), asked)
        assertEquals(4, page.rows.size)
        assertEquals(6, page.nextSince)
    }

    @Test
    fun theNewestTimeCountsRowsNobodyCanRead() = runTest {
        val answer = JsonObject(
            mapOf(
                "students~c" to broken(updatedAt = 9),
                "students~a" to row(5),
                "students~d" to JsonPrimitive(1),
                "students~b" to row(7),
            ),
        )

        val page = page(10) { answer.right() }

        assertEquals(listOf("students~a", "students~b"), page.rows.map { it.rowKey })
        assertEquals(9, page.newestUpdatedAt)
        assertNull(page.nextSince)
    }

    @Test
    fun aRowWhichCannotBeReadKeepsItsSource() = runTest {
        val sources = mapOf(
            "students~a" to broken(updatedAt = 1),
            "students~b" to JsonPrimitive(PUPIL_NAME),
        )

        val page = page(10) { JsonObject(sources).right() }

        assertEquals(sources, page.unreadable.associate { it.rowKey to it.source })
        assertEquals(List(2) { DecodeProblem.BAD_ENVELOPE }, page.unreadable.map { it.problem })
        page.unreadable.forEach { assertFalse(PUPIL_NAME in it.toString(), "a pupil name is printed") }
    }

    @Test
    fun theRevisionOfABrokenRowIsReadOnItsOwn() = runTest {
        val revisions = listOf<Pair<JsonElement?, Long?>>(
            JsonPrimitive(7) to 7,
            JsonPrimitive("7") to 7,
            null to null,
            JsonNull to null,
            JsonPrimitive("seven") to null,
            JsonPrimitive(1.5) to null,
            JsonObject(emptyMap()) to null,
        )

        revisions.forEach { (written, read) ->
            val answer = JsonObject(mapOf("students~a" to broken(updatedAt = 1, rev = written)))

            val page = page(10) { answer.right() }

            assertEquals(read, page.unreadable.single().rev, "rev $written")
        }
    }

    @Test
    fun anErrorOrAnAnswerWhichIsNoObjectIsPassedOn() = runTest {
        assertEquals(TransportError.Refused.left(), PullPager.page(1) { TransportError.Refused.left() })
        assertEquals(TransportError.BadAnswer.left(), PullPager.page(1) { JsonPrimitive(1).right() })
    }

    @Test
    fun aPageNeedsALimit() = runTest {
        assertFailsWith<IllegalArgumentException> { PullPager.page(0) { JsonNull.right() } }
    }
}

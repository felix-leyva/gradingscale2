package de.felixlf.gradingscale2.entities.sync

import arrow.core.left
import arrow.core.right
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SyncBaseTest {
    private val withBase = listOf(
        SyncFixtures.rubricItem(),
        SyncFixtures.rubricItem(SyncFixtures.rubricOfDeletedScale, sourceShareId = null),
        SyncFixtures.schoolClass,
        SyncFixtures.schoolClass.copy(archived = true, name = "\"9b\" ~ Zoë"),
    )

    @Test
    fun a_rubric_and_a_class_come_back_as_they_were() = withBase.forEach { item ->
        assertEquals(item.right(), SyncBase.read(item.key, assertNotNull(SyncBase.of(item))), "$item")
    }

    /** A tombstone carries it to the server, which reads it like any row. */
    @Test
    fun the_base_is_the_whole_content_of_the_row() = withBase.forEach { item ->
        assertEquals(SyncFixtures.encoded(item).fields["v"], Json.parseToJsonElement(assertNotNull(SyncBase.of(item))))
    }

    @Test
    fun the_other_collections_have_none() {
        val collectionsWithBase = withBase.map { it.key.collection }
        val others = SyncFixtures.allItems.filterNot { it.key.collection in collectionsWithBase }
        assertEquals(SyncCollectionType.entries.size - 2, others.size)
        others.forEach { assertNull(SyncBase.of(it), "$it") }
        assertEquals(collectionsWithBase.toSet(), SyncCollectionType.entries.filter { SyncBase.isKept(it) }.toSet())
    }

    @Test
    fun a_broken_base_is_a_problem_not_an_exception() {
        val key = SyncFixtures.schoolClass.key
        listOf("", "{", "[]", "null", """{"id":"class-e1"}""").forEach {
            assertEquals(DecodeProblem.MALFORMED.left(), SyncBase.read(key, it), it)
        }
        val otherClass = SyncBase.of(SyncFixtures.schoolClass.copy(id = "class-e2"))
        assertEquals(DecodeProblem.KEY_MISMATCH.left(), SyncBase.read(key, assertNotNull(otherClass)))
    }

    @Test
    fun content_that_was_sent_gives_the_same_base() {
        SyncFixtures.allItems.forEach { item ->
            val content = assertNotNull(SyncFixtures.encoded(item).fields["v"] as? JsonObject)
            assertEquals(SyncBase.of(item), SyncBase.of(item.key.collection, content), "$item")
        }
        withBase.forEach { item ->
            assertEquals(SyncFixtures.encoded(item).fields["v"], SyncBase.content(assertNotNull(SyncBase.of(item))))
        }
        listOf("", "{", "[]", "null").forEach { assertNull(SyncBase.content(it), it) }
    }
}

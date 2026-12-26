package de.felixlf.gradingscale2.entities.sync

import arrow.core.left
import arrow.core.right
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RowKeyCodecTest {

    private fun studentKey(id: String) = RowKey(SyncCollectionType.Students, persistentListOf(id))

    private fun assertBothWays(id: String, encoded: String) {
        assertEquals("students~$encoded".right(), RowKeyCodec.encode(studentKey(id)))
        assertEquals(studentKey(id).right(), RowKeyCodec.decode("students~$encoded"))
    }

    @Test
    fun keeps_every_safe_character() {
        val safe = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        assertBothWays(safe, safe)
    }

    @Test
    fun escapes_what_the_server_or_the_format_refuses() {
        assertBothWays("e1/s0", "e1!2Fs0")
        assertBothWays("~!.\$#[] ", "!7E!21!2E!24!23!5B!5D!20")
        assertBothWays("@[`{:", "!40!5B!60!7B!3A")
        assertBothWays("\u0001\u007F", "!01!7F")
    }

    @Test
    fun escapes_each_utf8_byte() {
        assertBothWays("é", "!C3!A9")
        assertBothWays("€", "!E2!82!AC")
        assertBothWays("😀", "!F0!9F!98!80")
    }

    @Test
    fun writes_an_empty_id_as_a_mark_of_its_own() {
        assertBothWays("", "!")
        assertBothWays("!", "!21")
    }

    @Test
    fun joins_several_ids_with_a_separator_no_id_can_contain() {
        val key = RowKey(SyncCollectionType.CriterionGrades, persistentListOf("e~1", "", "c"))
        assertEquals("criterionGrades~e!7E1~!~c".right(), RowKeyCodec.encode(key))
        assertEquals(key.right(), RowKeyCodec.decode("criterionGrades~e!7E1~!~c"))
    }

    @Test
    fun round_trips_every_collection() {
        SyncCollectionType.entries.forEach { collection ->
            val key = RowKey(collection, List(collection.keySize) { "id/$it" }.toImmutableList())
            assertEquals(key.right(), RowKeyCodec.encode(key).map { RowKeyCodec.decode(it) }.getOrNull())
        }
    }

    @Test
    fun refuses_keys_over_768_bytes() {
        val longest = "a".repeat(768 - "students~".length)
        assertBothWays(longest, longest)
        assertEquals(KeyProblem.TOO_LONG.left(), RowKeyCodec.encode(studentKey(longest + "a")))
        assertEquals(KeyProblem.TOO_LONG.left(), RowKeyCodec.decode("students~${longest}a"))
    }

    @Test
    fun refuses_an_id_without_a_utf8_form() {
        assertEquals(KeyProblem.UNENCODABLE.left(), RowKeyCodec.encode(studentKey("a\uD800")))
    }

    @Test
    fun decodes_only_the_canonical_form() {
        listOf(
            "students",
            "students~",
            "students~a~b",
            "criterionGrades~a~b",
            "students~a/b",
            "students~é",
            "students~!2f",
            "students~!41",
            "students~!5F",
            "students~a!",
            "students~!2",
            "students~!GG",
            "students~!!",
            "students~!C3",
            "students~!FF",
        ).forEach { assertEquals(KeyProblem.MALFORMED.left(), RowKeyCodec.decode(it), it) }
    }

    @Test
    fun tells_an_unknown_collection_apart() {
        assertEquals(KeyProblem.UNKNOWN_COLLECTION.left(), RowKeyCodec.decode("weightedGrades~a"))
        assertEquals(KeyProblem.UNKNOWN_COLLECTION.left(), RowKeyCodec.decode("Students~a"))
    }

    @Test
    fun a_row_key_has_as_many_ids_as_its_collection() {
        assertFailsWith<IllegalArgumentException> { RowKey(SyncCollectionType.ClassMembers, persistentListOf("a")) }
    }

    @Test
    fun collections_are_listed_parents_first() {
        assertEquals(
            listOf(
                "gradeScales", "grades", "rubrics", "classes", "students", "classMembers", "evaluations", "rosterRows",
                "criterionGrades",
            ),
            SyncCollectionType.entries.map { it.wireName },
        )
    }
}

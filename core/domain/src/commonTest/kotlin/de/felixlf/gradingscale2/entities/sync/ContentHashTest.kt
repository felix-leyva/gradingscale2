package de.felixlf.gradingscale2.entities.sync

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ContentHashTest {

    private fun canonical(json: String) = ContentHash.canonical(Json.parseToJsonElement(json))

    @Test
    fun is_fnv1a_with_64_bits() {
        assertEquals("cbf29ce484222325", Fnv1a64.hex(""))
        assertEquals("af63dc4c8601ec8c", Fnv1a64.hex("a"))
        assertEquals("85944171f73967e8", Fnv1a64.hex("foobar"))
    }

    @Test
    fun ignores_how_a_number_is_printed() {
        assertEquals(canonical("""{"a":1}"""), canonical("""{"a":1.0}"""))
        assertEquals(canonical("""{"a":0}"""), canonical("""{"a":-0.0}"""))
        assertNotEquals(canonical("""{"a":0.81}"""), canonical("""{"a":0.8099999999999999}"""))
    }

    @Test
    fun sorts_keys_and_leaves_out_nulls_but_keeps_types_and_order_apart() {
        assertEquals(canonical("""{"a":"x","b":[1,true]}"""), canonical("""{"b":[1,true],"c":null,"a":"x"}"""))
        assertNotEquals(canonical("""{"a":[1,2]}"""), canonical("""{"a":[2,1]}"""))
        assertNotEquals(canonical("""{"a":"1"}"""), canonical("""{"a":1}"""))
        assertNotEquals(canonical("""{"a":""}"""), canonical("""{"a":null}"""))
        assertNotEquals(canonical("""{"a":"true"}"""), canonical("""{"a":true}"""))
        assertNotEquals(canonical("""{"a":"x\",\"b\":\"y"}"""), canonical("""{"a":"x","b":"y"}"""))
    }

    /** UTF-8 turns a lone surrogate into `?` on the JVM and into U+FFFD on Wasm. */
    @Test
    fun keeps_lone_surrogates_apart_from_their_utf8_replacements() {
        val names = listOf("a\uD83D", "a\uDE00", "a?", "a\uFFFD", "a\\ud83d", "a\uD83D\uDE00")

        assertEquals(names.size, names.map { ContentHash.of(SyncFixtures.student.copy(name = it)) }.toSet().size)
        assertEquals(""""a\ud83d"""", ContentHash.canonical(JsonPrimitive("a\uD83D")))
        assertEquals("\"a\uD83D\uDE00\"", ContentHash.canonical(JsonPrimitive("a\uD83D\uDE00")))
    }

    /** The database can hold such a value, and it is compared before the row is encoded and refused. */
    @Test
    fun hashes_a_row_the_encoder_refuses() {
        val items = listOf(Double.NaN, Double.POSITIVE_INFINITY, 1.0).map { SyncFixtures.gradeScale.copy(totalPoints = it) }

        assertEquals(items.size, items.map(ContentHash::of).toSet().size)
    }

    /** Pinned: a change here makes every device send every row again once. */
    @Test
    fun has_the_same_value_on_every_platform() {
        assertEquals(
            """{"id":"g-1","name":"1","percentage":n3fec000000000000,"scaleId":"de-1-6","sortKey":n4000000000000000}""",
            ContentHash.canonical(SyncContentCodec.tree(SyncFixtures.grade)),
        )
        assertEquals("9d2d4a52cd126534", ContentHash.of(SyncFixtures.grade))
        assertEquals("5ef4e3d34793f933", ContentHash.of(SyncFixtures.rubricItem()))
    }

    @Test
    fun changes_with_every_field() {
        val grade = SyncFixtures.criterionGrade
        val variants = listOf(
            grade,
            grade.copy(evaluationId = "e2"),
            grade.copy(studentId = "s2"),
            grade.copy(criterionId = "c2"),
            grade.copy(levelKey = "cl-2"),
            grade.copy(exactPercent = 0.82),
            grade.copy(exactPercent = null),
            grade.copy(exactPercent = 0.0),
        )

        assertEquals(variants.size, variants.map(ContentHash::of).toSet().size)
    }

    /** A row that only moved in its list, or got a source, has to be sent. */
    @Test
    fun changes_with_the_sort_key_and_the_source() {
        val rubric = SyncFixtures.rubricItem()
        val scale = SyncFixtures.gradeScale
        val variants = listOf(
            rubric,
            rubric.copy(sortKey = rubric.sortKey + 1),
            rubric.copy(sourceShareId = null),
            scale,
            scale.copy(sortKey = 2),
            scale.copy(sourceShareId = "share-9"),
        )

        assertEquals(variants.size, variants.map(ContentHash::of).toSet().size)
    }

    @Test
    fun changes_with_the_parts_of_a_rubric() {
        val rubric = SyncFixtures.rubric
        val variants = listOf(
            rubric,
            rubric.copy(name = "Written exam"),
            rubric.copy(subject = null),
            rubric.copy(isDraft = true),
            rubric.copy(criteria = rubric.criteria.reversed().toPersistentList()),
            rubric.copy(descriptors = persistentListOf()),
        )

        assertEquals(variants.size, variants.map { ContentHash.of(SyncFixtures.rubricItem(it)) }.toSet().size)
    }

    @Test
    fun is_the_same_for_the_same_rubric_in_any_descriptor_order() {
        val reordered = SyncFixtures.rubric.copy(descriptors = SyncFixtures.rubric.descriptors.reversed().toPersistentList())

        assertEquals(ContentHash.of(SyncFixtures.rubricItem()), ContentHash.of(SyncFixtures.rubricItem(reordered)))
    }
}

package de.felixlf.gradingscale2.entities.sync

import arrow.core.left
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncRowEncoderTest {

    private fun parentsOf(item: SyncItem): List<String?> {
        val fields = SyncFixtures.encoded(item).fields
        return listOf("p1", "p2", "p3").map { name -> fields.getValue(name).takeUnless { it is JsonNull }?.jsonPrimitive?.content }
    }

    private fun contentFieldsOf(item: SyncItem) = SyncFixtures.encoded(item).fields.getValue("v").jsonObject.keys

    @Test
    fun writes_the_whole_envelope_and_clears_an_old_tombstone() {
        SyncFixtures.allItems.forEach { item ->
            val fields = SyncFixtures.encoded(item).fields
            assertEquals(setOf("c", "s", "deletedAt", "p1", "p2", "p3", "v"), fields.keys)
            assertEquals(JsonNull, fields.getValue("deletedAt"))
            assertEquals(JsonPrimitive(item.key.collection.wireName), fields.getValue("c"))
            assertEquals(JsonPrimitive(1), fields.getValue("s"))
        }
    }

    @Test
    fun writes_every_field_of_every_collection() {
        assertEquals(
            listOf(
                setOf("id", "name", "totalPoints", "sortKey", "sourceShareId"),
                setOf("id", "name", "percentage", "scaleId", "sortKey"),
                setOf("id", "body", "sortKey", "sourceShareId"),
                setOf("id", "name", "archived", "sortKey"),
                setOf("id", "name", "sortKey"),
                setOf("classId", "studentId", "position"),
                setOf("id", "rubricId", "name", "classId", "sortKey"),
                setOf("evaluationId", "studentId", "position", "leftClass"),
                setOf("evaluationId", "studentId", "criterionId", "levelKey", "exactPercent"),
            ),
            SyncFixtures.allItems.map(::contentFieldsOf),
        )
    }

    @Test
    fun writes_nulls_and_empty_lists_out() {
        val content = SyncFixtures.encoded(SyncFixtures.criterionGrade.copy(exactPercent = null)).fields.getValue("v").jsonObject
        assertEquals(JsonNull, content.getValue("exactPercent"))

        val empty = SyncFixtures.rubric.copy(subject = null, criteria = persistentListOf(), descriptors = persistentListOf())
        val body = SyncFixtures.encoded(
            SyncFixtures.rubricItem(empty),
        ).fields.getValue("v").jsonObject.getValue("body").jsonPrimitive.content
        assertEquals(
            """{"name":"Oral exam","subject":null,"gradeScaleId":"de-1-6","levelMode":"CUSTOM",""" +
                """"levels":[{"id":"cl-1","name":"Excellent","startPercent":0.8},{"id":"cl-2","name":"Not yet","startPercent":0.0}],""" +
                """"criteria":[],"descriptors":[],"isDraft":false}""",
            body.replace("\"startPercent\":0}", "\"startPercent\":0.0}"),
        )
    }

    @Test
    fun names_the_parents_the_server_requires_to_be_alive() {
        assertEquals(
            listOf(
                listOf(null, null, null),
                listOf("gradeScales~de-1-6", null, null),
                listOf(null, null, null),
                listOf(null, null, null),
                listOf(null, null, null),
                listOf("classes~class-e1", "students~e1!2Fs0", null),
                listOf("rubrics~r-1", "classes~class-e1", null),
                listOf("evaluations~e1", "students~e1!2Fs0", null),
                listOf("rosterRows~e1~e1!2Fs0", "evaluations~e1", "students~e1!2Fs0"),
            ),
            SyncFixtures.allItems.map(::parentsOf),
        )
    }

    @Test
    fun refuses_values_the_models_refuse() {
        val duplicatedCriteria = SyncFixtures.rubric.copy(
            criteria = persistentListOf(Criterion("c", "A", 0.5), Criterion("c", "B", 0.5)),
        )
        listOf(
            SyncFixtures.gradeScale.copy(totalPoints = 0.0),
            SyncFixtures.gradeScale.copy(totalPoints = -1.0),
            SyncFixtures.gradeScale.copy(totalPoints = Double.POSITIVE_INFINITY),
            SyncFixtures.gradeScale.copy(totalPoints = Double.NaN),
            SyncFixtures.grade.copy(percentage = -0.01),
            SyncFixtures.grade.copy(percentage = 1.01),
            SyncFixtures.grade.copy(percentage = Double.NaN),
            SyncFixtures.criterionGrade.copy(exactPercent = -0.01),
            SyncFixtures.criterionGrade.copy(exactPercent = 1.01),
            SyncFixtures.criterionGrade.copy(exactPercent = Double.NaN),
            SyncFixtures.rubricItem(duplicatedCriteria),
        ).forEach { assertEquals(EncodeProblem.INVALID_VALUE.left(), SyncRowEncoder.encode(it), "$it") }
    }

    @Test
    fun accepts_the_bounds() {
        listOf(
            SyncFixtures.grade.copy(percentage = 0.0),
            SyncFixtures.grade.copy(percentage = 1.0),
            SyncFixtures.criterionGrade.copy(exactPercent = 0.0),
            SyncFixtures.criterionGrade.copy(exactPercent = 1.0),
            SyncFixtures.gradeScale.copy(totalPoints = 0.5),
        ).forEach { assertEquals(it.key.collection.wireName, SyncFixtures.encoded(it).key.substringBefore('~')) }
    }

    @Test
    fun reports_keys_the_server_cannot_hold() {
        assertEquals(EncodeProblem.KEY_TOO_LONG.left(), SyncRowEncoder.encode(SyncFixtures.student.copy(id = "a".repeat(800))))
        assertEquals(EncodeProblem.KEY_UNENCODABLE.left(), SyncRowEncoder.encode(SyncFixtures.student.copy(id = "\uDC00")))
    }

    @Test
    fun reports_a_parent_key_the_server_cannot_hold() {
        val item = SyncFixtures.grade.copy(scaleId = "a".repeat(800))

        assertEquals(EncodeProblem.KEY_TOO_LONG.left(), SyncRowEncoder.encode(item))
    }
}

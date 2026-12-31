package de.felixlf.gradingscale2.entities.sync

import arrow.core.left
import arrow.core.right
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncRowDecoderTest {

    private fun row(collection: String, content: String?, more: String = ""): String {
        val v = content?.let { ""","v":$it""" }.orEmpty()
        return """{"c":"$collection","s":1,"rev":4,"updatedAt":1782500000000,"by":"device-1"$more$v}"""
    }

    private fun decode(rowKey: String, json: String) = SyncRowDecoder.decode(rowKey, Json.parseToJsonElement(json))

    private fun contentOf(rowKey: String, json: String) = assertNotNull(decode(rowKey, json).getOrNull()).content

    private fun assertStudentProblem(problem: DecodeProblem, content: String) =
        assertEquals(problem.left(), contentOf("students~s", row("students", content)), content)

    private fun rubricRow(body: String): String {
        val escaped = body.replace("\\", "\\\\").replace("\"", "\\\"")
        return row("rubrics", """{"id":"r","body":"$escaped","sortKey":1}""")
    }

    private fun body(
        levelMode: String = "CUSTOM",
        levels: String = """[{"id":"l1","name":"Good","startPercent":0.5}]""",
        criteria: String = """[{"id":"c","name":"One","weight":1,"subCriteria":[]}]""",
        more: String = "",
    ) = """{"name":"R","gradeScaleId":"s","levelMode":"$levelMode","levels":$levels,"criteria":$criteria,""" +
        """"descriptors":[],"isDraft":false$more}"""

    @Test
    fun refuses_an_unreadable_envelope() {
        listOf(
            "[]",
            "1",
            "null",
            """{"s":1,"rev":4,"updatedAt":1,"by":"d"}""",
            """{"c":"students","rev":4,"updatedAt":1,"by":"d"}""",
            """{"c":"students","s":1,"updatedAt":1,"by":"d"}""",
            """{"c":"students","s":1,"rev":4,"by":"d"}""",
            """{"c":"students","s":1,"rev":4,"updatedAt":1}""",
            """{"c":"students","s":1,"rev":{},"updatedAt":1,"by":"d"}""",
            """{"c":"students","s":"x","rev":4,"updatedAt":1,"by":"d"}""",
        ).forEach { assertEquals(DecodeProblem.BAD_ENVELOPE.left(), decode("students~s", it), it) }
    }

    @Test
    fun refuses_missing_and_wrongly_typed_fields() {
        assertStudentProblem(DecodeProblem.MALFORMED, """{"id":"s","sortKey":1}""")
        assertStudentProblem(DecodeProblem.MALFORMED, """{"id":"s","name":"n"}""")
        assertStudentProblem(DecodeProblem.MALFORMED, """{"id":"s","name":"n","sortKey":null}""")
        assertStudentProblem(DecodeProblem.MALFORMED, """{"id":"s","name":"n","sortKey":1.5}""")
        assertStudentProblem(DecodeProblem.MALFORMED, """{"id":"s","name":7,"sortKey":1}""")
        assertStudentProblem(DecodeProblem.MALFORMED, """{"id":"s","name":null,"sortKey":1}""")
        assertStudentProblem(DecodeProblem.MALFORMED, """{"id":"s","name":{},"sortKey":1}""")
        assertStudentProblem(DecodeProblem.MALFORMED, """"s"""")
        assertStudentProblem(DecodeProblem.MALFORMED, "null")
        assertEquals(DecodeProblem.MALFORMED.left(), contentOf("students~s", row("students", content = null)))
    }

    @Test
    fun refuses_values_out_of_range() {
        fun grade(percentage: String) =
            row("grades", """{"id":"g","name":"1","percentage":$percentage,"scaleId":"s","sortKey":1}""")
        assertEquals(DecodeProblem.INVALID_VALUE.left(), contentOf("grades~g", grade("1.5")))
        assertEquals(DecodeProblem.MALFORMED.left(), contentOf("grades~g", grade("\"x\"")))
        assertEquals(
            DecodeProblem.INVALID_VALUE.left(),
            contentOf("gradeScales~s", row("gradeScales", """{"id":"s","name":"n","totalPoints":0,"sortKey":1}""")),
        )
    }

    @Test
    fun refuses_a_key_that_disagrees_with_the_row() {
        assertEquals(
            DecodeProblem.KEY_MISMATCH.left(),
            contentOf("students~s", row("classes", """{"id":"s","name":"n","sortKey":1}""")),
        )
        assertStudentProblem(DecodeProblem.KEY_MISMATCH, """{"id":"other","name":"n","sortKey":1}""")
        assertEquals(DecodeProblem.BAD_KEY.left(), contentOf("students~a/b", row("students", """{"id":"a/b","name":"n","sortKey":1}""")))
    }

    @Test
    fun keeps_the_envelope_of_rows_it_cannot_read() {
        val unknown = assertNotNull(decode("notes~n", row("notes", """{"id":"n"}""").replace(""""s":1""", """"s":7""")).getOrNull())
        assertEquals(DecodeProblem.UNKNOWN_COLLECTION.left(), unknown.content)
        assertEquals(ServerRow("notes~n", 7, 4, 1_782_500_000_000, null, "device-1", unknown.content, unknown.source), unknown)

        val newer = assertNotNull(decode("rubrics~r", rubricRow(body(levelMode = "BANDS")).replace(""""s":1""", """"s":2""")).getOrNull())
        assertEquals(DecodeProblem.INVALID_VALUE.left(), newer.content)
        assertEquals(2, newer.schema)
        assertEquals(4, newer.rev)
        assertEquals(1_782_500_000_000, newer.updatedAt)
    }

    @Test
    fun keeps_the_row_as_the_server_sent_it() {
        val content = """{"id":"s","name":"n","sortKey":1,"nickname":"later"}"""
        val rows = listOf(
            "students~s" to row("students", content, more = ""","later":{"a":[1]}"""),
            "students~s" to row("students", """{"id":"s"}"""),
            "notes~n" to row("notes", """{"id":"n"}"""),
        )

        rows.forEach { (rowKey, json) ->
            val read = assertNotNull(decode(rowKey, json).getOrNull())

            assertEquals(Json.parseToJsonElement(json), read.source, json)
            assertEquals(read.right(), SyncRowDecoder.decode(rowKey, read.source), "readable again from the source")
        }
    }

    @Test
    fun refuses_a_rubric_the_models_refuse() {
        listOf(
            body(levelMode = "BANDS"),
            body(criteria = """[{"id":"c","name":"One","weight":0.5,"subCriteria":[]}]"""),
            body(criteria = """[{"id":"c","name":"One","weight":1.5,"subCriteria":[]}]"""),
            body(
                criteria = """[{"id":"c","name":"A","weight":0.5,"subCriteria":[]},""" +
                    """{"id":"c","name":"B","weight":0.5,"subCriteria":[]}]""",
            ),
            body(levels = """[{"id":"l","name":"A","startPercent":0.5},{"id":"l","name":"B","startPercent":0}]"""),
        ).forEach { assertEquals(DecodeProblem.INVALID_VALUE.left(), contentOf("rubrics~r", rubricRow(it)), it) }
    }

    @Test
    fun refuses_a_rubric_body_that_is_not_the_expected_json() {
        val deeplyNested = "[".repeat(100_000) + "]".repeat(100_000)
        listOf("not json", "[]", "{}", """{"name":$deeplyNested}""", "")
            .forEach { assertEquals(DecodeProblem.MALFORMED.left(), contentOf("rubrics~r", rubricRow(it)), it.take(40)) }
    }

    @Test
    fun ignores_unknown_fields_at_every_level() {
        val extraBody = body(
            criteria = """[{"id":"c","name":"One","weight":1,"colour":1,"subCriteria":[""" +
                """{"id":"d","name":"Sub","weight":1,"subCriteria":[{"id":"e"}]}]}]""",
            more = ""","new":{"deep":[1]}""",
        )
        val json = rubricRow(extraBody).replace(""""v":{""", """"later":{"a":1},"v":{"extra":[null],""")

        val content = contentOf("rubrics~r", json)

        val rubric = (content.getOrNull() as SyncItem.Rubric).rubric
        assertEquals(listOf("c", "d"), rubric.allCriteria.map { it.id })
    }

    @Test
    fun reads_absent_optional_fields_as_null() {
        val grade = """{"evaluationId":"e","studentId":"s","criterionId":"c","levelKey":"l"}"""

        assertEquals(
            SyncItem.CriterionGrade("e", "s", "c", "l", exactPercent = null).right(),
            contentOf("criterionGrades~e~s~c", row("criterionGrades", grade)),
        )
    }

    @Test
    fun a_tombstone_has_no_content() {
        val tombstone = row("students", content = null, more = ""","deletedAt":1782500000001""")

        val read = assertNotNull(decode("students~s", tombstone).getOrNull())

        assertNull(read.content.getOrNull())
        assertTrue(read.content.isRight())
        assertEquals(1_782_500_000_001, read.deletedAt)
    }

    @Test
    fun a_tombstone_ignores_leftover_content() {
        val leftover = row("students", """{"name":1}""", more = ""","deletedAt":2""")

        assertEquals(null.right(), contentOf("students~s", leftover))
    }

    @Test
    fun a_class_tombstone_keeps_the_class() {
        val kept = row("classes", """{"id":"k","name":"9b","archived":false,"sortKey":7}""", more = ""","deletedAt":2""")

        assertEquals(SyncItem.SchoolClass("k", "9b", archived = false, sortKey = 7).right(), contentOf("classes~k", kept))
        assertEquals(null.right(), contentOf("classes~k", row("classes", content = null, more = ""","deletedAt":2""")))
        assertEquals(null.right(), contentOf("classes~k", row("classes", content = "null", more = ""","deletedAt":2""")))
    }

    /** A deletion is taken over whether or not its content can be read. */
    @Test
    fun a_rubric_tombstone_keeps_the_rubric_and_with_bad_content_it_is_still_a_tombstone() {
        val item = SyncFixtures.rubricItem(SyncFixtures.rubricOfDeletedScale, sourceShareId = null)
        val encoded = SyncFixtures.encoded(item)
        fun tombstone(content: String?) = row("rubrics", content, more = ""","deletedAt":2""")

        assertEquals(item.right(), contentOf(encoded.key, tombstone("${encoded.fields["v"]}")))
        listOf(null, "null").forEach { assertEquals(null.right(), contentOf(encoded.key, tombstone(it)), it) }
        listOf("{}", "5", """{"id":"r-2","body":"{","sortKey":1}""").forEach { bad ->
            val read = assertNotNull(decode(encoded.key, tombstone(bad)).getOrNull(), bad)
            assertEquals(DecodeProblem.MALFORMED.left(), read.content, bad)
            assertEquals(2, read.deletedAt, bad)
        }
    }

    @Test
    fun a_problem_never_quotes_the_row() {
        val secret = "Ada Example"
        val results = listOf(
            decode("students~s", row("students", """{"id":"s","name":["$secret"]}""")),
            decode("students~s", """{"c":"students","s":"$secret"}"""),
            decode("rubrics~r", rubricRow("""{"name":"$secret" oops""")),
            decode("notes~n", row("notes", """{"name":"$secret"}""")),
        )

        results.forEach { assertTrue(secret !in it.toString(), it.toString()) }
    }

    @Test
    fun one_row_is_decoded_from_an_object_of_rows() {
        val rows = Json.parseToJsonElement("""{"students~s":${row("students", """{"id":"s","name":"n","sortKey":1}""")}}""").jsonObject

        val read = rows.map { (rowKey, json) -> SyncRowDecoder.decode(rowKey, json).getOrNull()?.content }

        assertEquals(listOf(SyncItem.Student("s", "n", sortKey = 1).right()), read)
    }
}

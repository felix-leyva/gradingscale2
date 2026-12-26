package de.felixlf.gradingscale2.webmigration

import arrow.core.left
import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.testfixtures.RecordingDamagedDataReporter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Bad items always come before the good ones, and every name or text in them is "Secret". */
class LegacyWebReaderTest {

    private val reporter = RecordingDamagedDataReporter()
    private val sut = LegacyWebReader(reporter)

    private fun read(scales: String? = null, weighted: String? = null, rubrics: String? = null) =
        sut.read(LegacyWebText(gradeScales = scales, weightedGrades = weighted, rubrics = rubrics))

    private fun rows(scales: String? = null, weighted: String? = null, rubrics: String? = null): LegacyWebRows {
        val rows = assertNotNull(read(scales, weighted, rubrics).getOrNull())
        assertEquals(rows.skippedItems, reporter.reports.size, "every skipped item is reported")
        assertTrue(reporter.reports.none { "Secret" in it.reason || "Secret" in it.id }, "reports=${reporter.reports}")
        return rows
    }

    private fun reported(): List<Pair<DamagedDataKind, String>> = reporter.reports.map { it.kind to it.id }

    private fun scale(id: String, points: String = "10.0", grades: String = "") =
        """{"id":"$id","gradeScaleName":"Secret","totalPoints":$points,"grades":[$grades]}"""

    private fun grade(uuid: String, percentage: String = "0.5") =
        """{"namedGrade":"Secret","percentage":$percentage,"nameOfScale":"Secret","uuid":"$uuid"}"""

    private fun scales(vararg items: String) = """{"gradeScales":[${items.joinToString(",")}]}"""

    private fun criterion(id: String, weight: String = "1.0", subs: String = "") =
        """{"id":"$id","name":"Secret","weight":$weight,"subCriteria":[$subs]}"""

    private fun rubric(id: String, criteria: String = criterion("c-$id"), extra: String = "") =
        """{"id":"$id","name":"Secret","gradeScaleId":"gs","criteria":[$criteria]$extra}"""

    private fun evaluation(
        id: String,
        rubricId: String = "r1",
        classId: String = "k1",
        roster: String = """{"studentId":"s1"}""",
    ) =
        """{"id":"$id","rubricId":"$rubricId","name":"Secret","classId":"$classId","roster":[$roster]}"""

    private fun gradeOf(evaluationId: String, studentId: String, criterionId: String, level: String = "l", exact: String = "null") =
        """{"evaluationId":"$evaluationId","studentId":"$studentId",""" +
            """"criterionId":"$criterionId","levelKey":"$level","exactPercent":$exact}"""

    private fun document(
        rubrics: String = rubric("r1"),
        students: String = """{"id":"s1","name":"Secret"}""",
        classes: String = """{"id":"k1","name":"Secret","studentIds":["s1"]}""",
        evaluations: String = evaluation("e1"),
        grades: String = "",
    ) = """{"rubrics":[$rubrics],"students":[$students],"classes":[$classes],""" +
        """"evaluations":[$evaluations],"criterionGrades":[$grades]}"""

    @Test
    fun released_documents_are_read_completely_in_stored_order() {
        val rows = rows(LegacyWebFixtures.gradeScales, LegacyWebFixtures.weightedGrades, LegacyWebFixtures.rubrics)

        assertEquals(listOf("9", "0", "3"), rows.gradeScales.map { it.id })
        assertEquals(listOf("g-z", "g-a"), rows.gradeScales.first().grades.map { it.uuid })
        assertEquals(listOf("w-z", "w-a", "w-m"), rows.weightedGrades.map { it.uuid })
        assertEquals(listOf("s-z", "s-a", "s-m"), rows.students.map { it.id })
        assertEquals(listOf("k-z", "k-a"), rows.classes.map { it.id })
        assertEquals(listOf("r-z", "r-a"), rows.rubrics.map { it.id })
        assertEquals(listOf("e-z", "e-a"), rows.evaluations.map { it.id })
        assertEquals(listOf("s-z", "s-m", "s-a"), rows.evaluations.first().roster.map { it.studentId })
        assertEquals(4, rows.criterionGrades.size)
        assertEquals(0, rows.skippedItems)
        assertEquals(0, rows.damagedItems)
    }

    @Test
    fun missing_and_empty_documents_are_no_data() {
        listOf(
            LegacyWebText(null, null, null),
            LegacyWebText("", "", ""),
            LegacyWebText("""{"gradeScales":[]}""", """{"weightedGrades":[]}""", "{}"),
        ).forEach { text ->
            val rows = assertNotNull(sut.read(text).getOrNull(), "text=$text")
            val items = listOf(rows.gradeScales, rows.weightedGrades, rows.students, rows.classes, rows.rubrics, rows.evaluations)
            assertTrue(items.all { it.isEmpty() } && rows.criterionGrades.isEmpty(), "text=$text")
            assertEquals(0, rows.skippedItems)
        }
    }

    @Test
    fun a_document_that_cannot_be_split_into_its_lists_is_unreadable() {
        val valid = LegacyWebFixtures.released
        val broken = listOf(
            LegacyStore.GRADE_SCALES to listOf("""{"gradeScales":[""", "[]", """{"gradeScales":{}}""", "{}", "  "),
            LegacyStore.WEIGHTED_GRADES to listOf("""{"weightedGrades":[""", "[]", """{"weightedGrades":{}}""", "{}", "  "),
            LegacyStore.RUBRICS to listOf("""{"rubrics":[""", "[]", """{"students":{}}""", """{"rubrics":null}""", "  "),
        )

        broken.forEach { (store, texts) ->
            texts.forEach { text ->
                val result = sut.read(
                    LegacyWebText(
                        gradeScales = if (store == LegacyStore.GRADE_SCALES) text else valid.gradeScales,
                        weightedGrades = if (store == LegacyStore.WEIGHTED_GRADES) text else valid.weightedGrades,
                        rubrics = if (store == LegacyStore.RUBRICS) text else valid.rubrics,
                    ),
                )
                assertEquals(LegacyMigrationError.UnreadableStore(store).left(), result, "store=$store text=$text")
            }
        }
        assertTrue(reporter.reports.isEmpty())
    }

    @Test
    fun an_undecodable_scale_is_skipped_and_keeps_its_id_with_a_hidden_row() {
        val rows = rows(scales = scales("""{"id":"0","gradeScaleName":"Secret"}""", """{"gradeScaleName":"Secret"}""", scale("s-ok")))

        assertEquals(listOf("s-ok", "0"), rows.gradeScales.map { it.id })
        assertEquals(LegacyGradeScale("0", "", 0.0, emptyList()), rows.gradeScales.last())
        assertEquals(listOf(DamagedDataKind.GRADE_SCALE to "0", DamagedDataKind.GRADE_SCALE to "without id"), reported())
        assertEquals(2, rows.skippedItems)
    }

    @Test
    fun a_scale_with_a_number_rows_cannot_hold_is_skipped_whole() {
        val rows = rows(
            scales = scales(
                scale("nan", points = "NaN"),
                scale("huge", grades = grade("g-huge", "1e999")),
                scale("s-ok", grades = grade("g-ok")),
            ),
        )

        assertEquals(listOf("s-ok", "nan", "huge"), rows.gradeScales.map { it.id })
        assertEquals(listOf(listOf("g-ok"), emptyList(), emptyList()), rows.gradeScales.map { scale -> scale.grades.map { it.uuid } })
        assertEquals(2, rows.skippedItems)
    }

    @Test
    fun a_later_readable_scale_wins_over_the_hidden_row_of_its_id() {
        val rows = rows(scales = scales("""{"id":"a"}""", scale("a")))

        assertEquals(listOf(LegacyGradeScale("a", "Secret", 10.0, emptyList())), rows.gradeScales)
        assertEquals(1, rows.skippedItems)
    }

    @Test
    fun the_first_scale_of_an_id_and_the_first_grade_of_a_uuid_win() {
        val rows = rows(
            scales = scales(
                scale("a", grades = "${grade("g1")},${grade("g2")}"),
                scale("a", grades = grade("g9")),
                scale("b", grades = "${grade("g2")},${grade("g3")}"),
            ),
        )

        assertEquals(listOf("a" to listOf("g1", "g2"), "b" to listOf("g3")), rows.gradeScales.map { s -> s.id to s.grades.map { it.uuid } })
        assertEquals(listOf(DamagedDataKind.GRADE_SCALE to "a", DamagedDataKind.GRADE to "g2"), reported())
    }

    @Test
    fun weighted_grades_outside_their_range_or_twice_are_skipped() {
        fun weighted(uuid: String, percentage: String = "0.5", weight: String = "1.0") =
            """{"percentage":$percentage,"weight":$weight,"uuid":"$uuid"}"""
        val items = listOf(
            weighted("high", percentage = "1.01"),
            weighted("negative", weight = "-1.0"),
            weighted("nan", percentage = "\"NaN\""),
            weighted("zero", percentage = "0.0", weight = "0.0"),
            weighted("one", percentage = "1.0"),
            weighted("one", percentage = "0.2"),
        )

        val rows = rows(weighted = """{"weightedGrades":[${items.joinToString(",")}]}""")

        assertEquals(listOf("zero" to 0.0, "one" to 1.0), rows.weightedGrades.map { it.uuid to it.percentage })
        assertEquals(4, rows.skippedItems)
        assertTrue(reporter.reports.all { it.kind == DamagedDataKind.WEIGHTED_GRADE })
    }

    @Test
    fun a_rubric_that_rows_cannot_hold_is_skipped_whole_with_its_evaluations_and_grades() {
        val deep = criterion("c-main", subs = criterion("c-sub", subs = criterion("c-deep")))
        val rows = rows(
            rubrics = document(
                rubrics = listOf(
                    rubric("r-nan", criterion("c-nan", weight = "NaN")),
                    rubric("r-inf", criterion("c-main2", subs = criterion("c-inf", weight = "1e999"))),
                    rubric("r-deep", deep),
                    rubric("r1"),
                ).joinToString(","),
                evaluations = "${evaluation("e-nan", rubricId = "r-nan")},${evaluation("e1")}",
                grades = "${gradeOf("e-nan", "s1", "c-nan")},${gradeOf("e1", "s1", "c-r1")}",
            ),
        )

        assertEquals(listOf("r1"), rows.rubrics.map { it.id })
        assertEquals(listOf("e1"), rows.evaluations.map { it.id })
        assertEquals(listOf("e1"), rows.criterionGrades.map { it.evaluationId })
        assertEquals(5, rows.skippedItems)
    }

    @Test
    fun a_rubric_with_a_taken_or_blank_criterion_id_is_skipped_whole() {
        val rows = rows(
            rubrics = document(
                rubrics = listOf(
                    rubric("r1", criterion("shared", weight = "0.5") + "," + criterion("own", weight = "0.5")),
                    rubric("r-blank", criterion(" ")),
                    rubric("r-twice", criterion("x", subs = criterion("x"))),
                    rubric("r-thief", criterion("free") + "," + criterion("shared")),
                    rubric("r1", criterion("other")),
                    // "free" was not claimed by the skipped rubric.
                    rubric("r-ok", criterion("free")),
                ).joinToString(","),
            ),
        )

        assertEquals(listOf("r1", "r-ok"), rows.rubrics.map { it.id })
        assertEquals(listOf("r1", "r-blank", "r-twice", "r-thief").sorted(), reporter.reports.map { it.id }.sorted())
    }

    @Test
    fun a_descriptor_without_criterion_and_a_second_level_of_an_id_are_left_out() {
        val descriptors = """,
            "descriptors":[{"rubricId":"r1","criterionId":"gone","levelKey":"l","text":"Secret"},
                {"rubricId":"r1","criterionId":"c-r1","levelKey":"l","text":"Kept"}],
            "levelMode":{"type":"${LegacyLevelMode.CUSTOM}",
                "levels":[{"id":"l","name":"Top","startPercent":0.5},{"id":"l","name":"Secret","startPercent":0.0}]}"""

        val rows = rows(rubrics = document(rubrics = rubric("r1", extra = descriptors)))

        val rubric = rows.rubrics.single()
        assertEquals(listOf("Kept"), rubric.descriptors.map { it.text })
        assertEquals(listOf(CustomLevel("l", "Top", 0.5)), rubric.storedLevels())
        assertEquals(listOf(DamagedDataKind.RUBRIC to "r1", DamagedDataKind.RUBRIC to "r1"), reported())
        assertEquals(2, rows.skippedItems)
    }

    @Test
    fun students_classes_and_members_are_unique_and_known() {
        val rows = rows(
            rubrics = document(
                students = """{"id":"bad"},{"id":"s1","name":"Anna"},{"id":"s2","name":"Ben"},{"id":"s1","name":"Secret"}""",
                classes = """{"name":"Secret"},{"id":"k1","name":"9b","studentIds":["gone","s2","s1","s2"]},""" +
                    """{"id":"k1","name":"Secret","studentIds":[]}""",
            ),
        )

        assertEquals(listOf("s1" to "Anna", "s2" to "Ben"), rows.students.map { it.id to it.name })
        assertEquals(listOf("k1" to listOf("s2", "s1")), rows.classes.map { it.id to it.studentIds.toList() })
        assertEquals(6, rows.skippedItems)
    }

    @Test
    fun evaluations_need_their_rubric_and_class_and_roster_lines_their_student() {
        val rows = rows(
            rubrics = document(
                evaluations = listOf(
                    """{"id":"bad"}""",
                    evaluation("no-rubric", rubricId = "gone"),
                    evaluation("no-class", classId = "gone"),
                    evaluation("e1", roster = """{"studentId":"gone"},{"studentId":"s1","leftClass":true},{"studentId":"s1"}"""),
                    evaluation("e1"),
                ).joinToString(","),
            ),
        )

        val kept = rows.evaluations.single()
        assertEquals("e1", kept.id)
        assertEquals(listOf("s1" to true), kept.roster.map { it.studentId to it.leftClass })
        assertEquals(6, rows.skippedItems)
    }

    @Test
    fun a_criterion_grade_needs_a_readable_value_its_roster_line_and_its_criterion() {
        val rows = rows(
            rubrics = document(
                rubrics = "${rubric("r1")},${rubric("r2")}",
                students = """{"id":"s1","name":"Secret"},{"id":"s2","name":"Secret"}""",
                grades = listOf(
                    gradeOf("e1", "s1", "c-r1", "not-a-value", exact = "\"Secret\""),
                    gradeOf("e1", "s1", "c-r1", "not-a-value", exact = "{}"),
                    gradeOf("e1", "s2", "c-r1", "not-on-roster"),
                    gradeOf("gone", "s1", "c-r1", "no-evaluation"),
                    gradeOf("e1", "s1", "c-r2", "criterion-of-another-rubric"),
                    gradeOf("e1", "s1", "c-r1", "first", exact = "1.0"),
                    gradeOf("e1", "s1", "c-r1", "second"),
                ).joinToString(","),
            ),
        )

        assertEquals(listOf("first"), rows.criterionGrades.map { it.levelKey })
        assertEquals(6, rows.skippedItems)
        assertTrue(reporter.reports.all { it.kind == DamagedDataKind.CRITERION_GRADE })
    }

    /** The values as the web rubric store wrote them: unquoted literals, and 1e999 reads as infinity. */
    @Test
    fun a_damaged_criterion_grade_is_copied_and_only_nan_is_replaced_and_counted() {
        val stored = listOf("1.5", "-0.5", "Infinity", "-Infinity", "1e999", "NaN", "\"NaN\"", "0.5", "null")
        val criteria = stored.indices.joinToString(",") { criterion("c$it", weight = "${1.0 / stored.size}") }

        val rows = rows(
            rubrics = document(
                rubrics = rubric("r1", criteria),
                grades = stored.mapIndexed { index, exact -> gradeOf("e1", "s1", "c$index", exact = exact) }.joinToString(","),
            ),
        )

        val infinity = Double.POSITIVE_INFINITY
        assertEquals(listOf(1.5, -0.5, infinity, -infinity, infinity, -1.0, -1.0, 0.5, null), rows.criterionGrades.map { it.exactPercent })
        assertEquals(List(7) { true } + List(2) { false }, rows.criterionGrades.map { it.isDamaged })
        assertEquals(0, rows.skippedItems)
        assertEquals(2, rows.damagedItems)
    }

    @Test
    fun a_pre_classes_grade_whose_student_is_on_no_roster_is_counted() {
        val rows = rows(rubrics = LegacyWebFixtures.preClassesRubrics)

        assertEquals(10, rows.criterionGrades.size)
        assertEquals(6, rows.evaluations.size)
        assertEquals(1, rows.skippedItems)
    }

    /** Old data could hold one student id twice on an evaluation: the upgrade then makes the same global id twice. */
    @Test
    fun duplicates_made_by_the_pre_classes_upgrade_are_dropped() {
        val legacy = """{"id":"e1","rubricId":"r1","name":"Secret","groupName":"9b",
            "students":[{"id":"s1","name":"Anna"},{"id":"s1","name":"Ben"}]}"""

        val rows = rows(rubrics = document(students = "", classes = "", evaluations = legacy))

        assertEquals(listOf("e1/s1" to "Anna"), rows.students.map { it.id to it.name })
        assertEquals(listOf("e1/s1"), rows.classes.single().studentIds.toList())
        assertEquals(listOf("e1/s1"), rows.evaluations.single().roster.map { it.studentId })
        assertEquals(3, rows.skippedItems)
    }

    @Test
    fun damaged_rubrics_and_scales_are_copied_and_counted_as_damaged() {
        val unknownMode = """,
            "levelMode":{"type":"LaterMode","levels":[{"id":"l","name":"Top","startPercent":0.5}]}"""
        val rows = rows(
            scales = scales(scale("no-points", points = "0.0"), scale("bad-grade", grades = grade("g", "2.0")), scale("s-ok")),
            rubrics = document(
                rubrics = listOf(
                    rubric("r-half", criterion("c-half", weight = "0.5")),
                    rubric("r-mode", extra = unknownMode),
                    rubric("r1"),
                ).joinToString(","),
            ),
        )

        assertEquals(listOf("no-points", "bad-grade", "s-ok"), rows.gradeScales.map { it.id })
        assertEquals(listOf("r-half", "r-mode", "r1"), rows.rubrics.map { it.id })
        assertEquals("LaterMode", rows.rubrics[1].levelMode.type)
        assertEquals(listOf("l"), rows.rubrics[1].storedLevels().map { it.id })
        assertEquals(4, rows.damagedItems)
        assertEquals(0, rows.skippedItems)
    }

    @Test
    fun documents_that_the_app_wrote_back_with_damaged_items_are_read() {
        val rows = rows(scales = LegacyWebFixtures.damagedGradeScales, rubrics = LegacyWebFixtures.damagedRubrics)

        assertEquals(listOf("5", "1", "2"), rows.gradeScales.map { it.id })
        assertEquals(listOf("Fine", "Broken", ""), rows.gradeScales.map { it.gradeScaleName })
        assertEquals(listOf("r-fine"), rows.rubrics.map { it.id })
        assertEquals(1, rows.damagedItems)
        assertEquals(listOf(DamagedDataKind.GRADE_SCALE to "2", DamagedDataKind.RUBRIC to "r-nan"), reported())
    }
}

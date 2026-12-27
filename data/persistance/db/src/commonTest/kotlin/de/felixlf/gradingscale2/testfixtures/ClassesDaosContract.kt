package de.felixlf.gradingscale2.testfixtures

import app.cash.turbine.test
import app.cash.turbine.turbineScope
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeletedRosterEntry
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The behavioural contract of the classes DAOs (run by ClassesSqlDaosTest): roster sync, cascades and round trips.
 * Fixture: distractor class 9c (Dana) with evaluation e3
 * listed first, then class 9b (Anna, Ben) with evaluations e1 and e2.
 */
internal abstract class ClassesDaosContract {
    protected abstract suspend fun createDaos(): ClassesDaos

    private val anna = Student("anna", "Anna")
    private val ben = Student("ben", "Ben")
    private val cem = Student("cem", "Cem")
    private val dana = Student("dana", "Dana")

    private val rubric =
        Rubric("r1", "Oral", gradeScaleId = "de", criteria = persistentListOf(Criterion("c1", "One", 0.5), Criterion("c2", "Two", 0.5)))
    private val otherRubric = rubric.copy(id = "r2", criteria = persistentListOf(Criterion("r2-c1", "Other", 1.0)))

    private fun class9b(vararg students: Student) = SchoolClass("class-9b", "9b", studentIds = students.map { it.id }.toPersistentList())

    private fun grade(evaluationId: String, student: Student, criterionId: String = "c1") =
        CriterionGrade(evaluationId, student.id, criterionId, "$evaluationId-${student.id}-$criterionId")

    private fun withSeeded(block: suspend ClassesDaos.() -> Unit) = runTest {
        createDaos().use { daos ->
            assertTrue(daos.rubricDao.upsertRubric(rubric).isSome())
            assertTrue(daos.rubricDao.upsertRubric(otherRubric).isSome())
            assertTrue(daos.seedClass("class-9c", "9c", dana).isSome())
            assertTrue(daos.seedClass("class-9b", "9b", anna, ben).isSome())
            assertTrue(daos.evaluationDao.upsertEvaluation(Evaluation("e3", "r1", "Distractor", classId = "class-9c")).isSome())
            assertTrue(daos.evaluationDao.upsertEvaluation(Evaluation("e1", "r1", "E1", classId = "class-9b")).isSome())
            assertTrue(daos.evaluationDao.upsertEvaluation(Evaluation("e2", "r1", "E2", classId = "class-9b")).isSome())
            daos.block()
        }
    }

    private suspend fun ClassesDaos.roster(evaluationId: String): List<RosterStudent> =
        assertNotNull(evaluationDao.getEvaluationById(evaluationId).first()).students

    private suspend fun ClassesDaos.members(classId: String): List<String> =
        assertNotNull(classDao.getClassById(classId).first()).studentIds

    private fun current(vararg students: Student) = students.map { RosterStudent(it) }

    @Test
    fun insert_evaluation_materializes_roster_from_class() = withSeeded {
        val stored = assertNotNull(evaluationDao.getEvaluationById("e1").first())
        assertEquals(Evaluation("e1", "r1", "E1", "class-9b", "9b", current(anna, ben).toPersistentList()), stored)
        assertEquals(current(dana), roster("e3"))
        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e9", "r1", "Unknown class", classId = "missing")).isNone())
        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e9", "r1", "Blank class", classId = " ")).isNone())
        assertNull(evaluationDao.getEvaluationById("e9").first())
    }

    @Test
    fun add_student_adds_to_every_evaluation_of_the_class() = withSeeded {
        assertTrue(classDao.upsertClass(class9b(anna, ben, cem), listOf(cem)).isSome())

        assertEquals(current(anna, ben, cem), roster("e1"))
        assertEquals(current(anna, ben, cem), roster("e2"))
        assertEquals(current(dana), roster("e3"))
        assertEquals(listOf("anna", "ben", "cem"), members("class-9b"))
    }

    @Test
    fun remove_ungraded_student_deletes_roster_rows() = withSeeded {
        assertTrue(classDao.upsertClass(class9b(ben)).isSome())

        assertEquals(current(ben), roster("e1"))
        assertEquals(current(ben), roster("e2"))
        assertEquals(listOf(dana, anna, ben), studentDao.getAllStudents().first())
    }

    @Test
    fun remove_graded_student_keeps_row_as_left_class() = withSeeded {
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", ben)).isSome())

        assertTrue(classDao.upsertClass(class9b(anna)).isSome())

        assertEquals(listOf(RosterStudent(anna), RosterStudent(ben, leftClass = true)), roster("e1"))
        assertEquals(current(anna), roster("e2"))
        assertEquals(listOf(grade("e1", ben)), gradeDao.getGradesForEvaluation("e1").first())
    }

    @Test
    fun add_back_clears_left_class_and_joins_the_class_last_but_rosters_in_creation_order() = withSeeded {
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", ben)).isSome())
        assertTrue(classDao.upsertClass(class9b(anna)).isSome())
        assertTrue(classDao.upsertClass(class9b(anna, cem), listOf(cem)).isSome())

        assertTrue(classDao.upsertClass(class9b(anna, cem, ben)).isSome())

        assertEquals(current(anna, ben, cem), roster("e1"))
        assertEquals(current(anna, ben, cem), roster("e2"), "creation order, although Ben's row is the newest")
        assertEquals(listOf(grade("e1", ben)), gradeDao.getGradesForEvaluation("e1").first())
        assertEquals(listOf("anna", "cem", "ben"), members("class-9b"))
    }

    /** Rosters come oldest student first, like the class screen, so exact namesakes are in the same order everywhere. */
    @Test
    fun roster_isInCreationOrder() = withSeeded {
        assertTrue(studentDao.upsertStudents(listOf(cem)).isSome())
        assertTrue(seedClass("class-10a", "10a", cem, ben, anna).isSome())
        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e10", "r2", "Joined last to first", classId = "class-10a")).isSome())
        val expected = current(anna, ben, cem)

        assertEquals(listOf("cem", "ben", "anna"), members("class-10a"), "the class keeps the order of joining")
        assertEquals(expected, roster("e10"))
        assertEquals(expected, evaluationDao.getEvaluationsByRubricId("r2").first().single().students)
        assertEquals(expected, evaluationDao.getAllEvaluations().first().single { it.id == "e10" }.students)

        assertTrue(studentDao.upsertStudents(listOf(anna.copy(name = "Anna B."))).isSome())
        assertEquals(listOf("anna", "ben", "cem"), roster("e10").map { it.student.id }, "a rename keeps the place")
    }

    /** As when a teacher pastes a class list: all rows are written within the same few milliseconds. */
    @Test
    fun students_added_in_one_go_keep_their_order_also_namesakes() = withSeeded {
        val pasted = List(30) { index -> Student("p${index * 17 % 30}", if (index == 4 || index == 21) "Max" else "Name $index") }
        val imported = List(5) { index -> Student("i${index * 3 % 5}", "Imported") }

        assertTrue(classDao.upsertClass(SchoolClass("new", "New", studentIds = pasted.map { it.id }.toPersistentList()), pasted).isSome())
        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e-new", "r1", "New", classId = "new")).isSome())
        assertTrue(studentDao.upsertStudents(imported).isSome())

        assertEquals(listOf(dana, anna, ben) + pasted + imported, studentDao.getAllStudents().first())
        assertEquals(pasted.map { RosterStudent(it) }, roster("e-new"))
    }

    /** SQL rows are read by column position, and most columns are text: every field needs its own value here. */
    @Test
    fun everyRead_fillsEachFieldWithItsOwnColumn() = withSeeded {
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", ben)).isSome())
        assertTrue(classDao.upsertClass(class9b(anna).copy(archived = true)).isSome())
        val roster = persistentListOf(RosterStudent(anna), RosterStudent(ben, leftClass = true))
        val evaluation = Evaluation("e1", "r1", "E1", "class-9b", "9b", roster)

        assertEquals(evaluation, evaluationDao.getEvaluationById("e1").first())
        assertEquals(evaluation, evaluationDao.getEvaluationsByRubricId("r1").first().single { it.id == "e1" })
        assertEquals(evaluation, evaluationDao.getAllEvaluations().first().single { it.id == "e1" })

        val schoolClass = SchoolClass("class-9b", "9b", archived = true, studentIds = persistentListOf("anna"))
        assertEquals(schoolClass, classDao.getClassById("class-9b").first())
        assertEquals(schoolClass, classDao.getAllClasses().first().single { it.id == "class-9b" })
    }

    @Test
    fun evaluationWithoutStudents_isReturned() = withSeeded {
        assertTrue(seedClass("class-empty", "Empty").isSome())
        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e0", "r2", "Nobody", classId = "class-empty")).isSome())
        val expected = Evaluation("e0", "r2", "Nobody", "class-empty", "Empty")

        assertEquals(expected, evaluationDao.getEvaluationById("e0").first())
        assertEquals(listOf(expected), evaluationDao.getEvaluationsByRubricId("r2").first())
        assertEquals(expected, evaluationDao.getAllEvaluations().first().last())
    }

    @Test
    fun upsert_class_rejects_unknown_student_blank_or_duplicate_ids() = withSeeded {
        listOf(
            class9b(anna, ben).copy(studentIds = persistentListOf("anna", "ghost")),
            class9b(anna, ben).copy(studentIds = persistentListOf("anna", "")),
            class9b(anna, ben).copy(studentIds = persistentListOf("anna", "ben", "anna")),
            class9b(anna).copy(id = ""),
        ).forEach { invalid -> assertTrue(classDao.upsertClass(invalid).isNone(), "class=$invalid") }

        assertEquals(listOf("anna", "ben"), members("class-9b"))
        assertEquals(current(anna, ben), roster("e1"))
        assertEquals(listOf("class-9c", "class-9b"), classDao.getAllClasses().first().map { it.id })
    }

    @Test
    fun upsert_students_rejects_blank_or_duplicate_ids() = withSeeded {
        val before = studentDao.getAllStudents().first()
        assertTrue(studentDao.upsertStudents(listOf(Student("", "X"))).isNone())
        assertTrue(studentDao.upsertStudents(listOf(Student("z", "A"), Student("z", "B"))).isNone())
        assertTrue(studentDao.upsertStudents(listOf(anna.copy(name = "Renamed"), Student("", "X"))).isNone(), "nothing applied")

        assertEquals(before, studentDao.getAllStudents().first())
        assertNull(studentDao.getStudentById("z").first())
        assertEquals(current(anna, ben), roster("e1"))
    }

    @Test
    fun delete_class_refused_while_used_allowed_when_unused() = withSeeded {
        assertTrue(classDao.deleteClass("class-9b").isNone())
        assertEquals(listOf("anna", "ben"), members("class-9b"))

        assertTrue(seedClass("class-unused", "Unused", anna).isSome())
        assertTrue(classDao.deleteClass("class-unused").isSome())

        assertNull(classDao.getClassById("class-unused").first())
        assertEquals(anna, studentDao.getStudentById("anna").first())
        assertTrue(classDao.deleteClass("class-unused").isNone())
    }

    @Test
    fun restore_class_brings_back_name_archived_and_member_order_last_in_the_list() = withSeeded {
        val deleted = SchoolClass("class-old", "8a", archived = true, studentIds = persistentListOf("cem", "anna"))
        assertTrue(classDao.upsertClass(deleted, listOf(cem)).isSome())
        assertTrue(seedClass("class-club", "Club", dana).isSome())
        assertTrue(classDao.deleteClass("class-old").isSome())

        assertEquals(Some(Unit), classDao.restoreClass(deleted))

        assertEquals(deleted, classDao.getClassById("class-old").first())
        assertEquals(listOf("class-9c", "class-9b", "class-club", "class-old"), classDao.getAllClasses().first().map { it.id })
        assertEquals(current(anna, ben), roster("e1"))
    }

    @Test
    fun restore_class_leaves_out_members_that_no_longer_exist() = withSeeded {
        val deleted = SchoolClass("class-old", "8a", studentIds = persistentListOf("ghost", "ben", "anna"))

        assertEquals(Some(Unit), classDao.restoreClass(deleted))

        assertEquals(listOf("ben", "anna"), members("class-old"))
        assertNull(studentDao.getStudentById("ghost").first())
        assertEquals(Some(Unit), classDao.restoreClass(SchoolClass("class-gone", "7a", studentIds = persistentListOf("ghost"))))
        assertEquals(emptyList(), members("class-gone"))
    }

    /** The class came back before the Undo (sync, or a second Undo): the snapshot must not take its members away. */
    @Test
    fun restore_class_refused_writes_nothing_when_the_id_exists() = withSeeded {
        val classes = classDao.getAllClasses().first()

        val snapshot = SchoolClass("class-9b", "Old 9b", archived = true, studentIds = persistentListOf("dana"))

        assertTrue(classDao.restoreClass(snapshot).isNone())

        assertEquals(classes, classDao.getAllClasses().first())
        assertEquals(current(anna, ben), roster("e1"))
    }

    @Test
    fun restore_class_refused_for_blank_or_duplicate_ids() = withSeeded {
        val classes = classDao.getAllClasses().first()

        listOf(
            SchoolClass("", "Blank", studentIds = persistentListOf("anna")),
            SchoolClass("class-old", "8a", studentIds = persistentListOf("anna", "")),
            SchoolClass("class-old", "8a", studentIds = persistentListOf("anna", "ben", "anna")),
        ).forEach { invalid -> assertTrue(classDao.restoreClass(invalid).isNone(), "class=$invalid") }

        assertEquals(classes, classDao.getAllClasses().first())
    }

    @Test
    fun delete_student_cascades_memberships_rosters_and_grades() = withSeeded {
        assertTrue(seedClass("class-9c", "9c", dana, anna).isSome())
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", ben)).isSome())
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", anna)).isSome())
        assertTrue(gradeDao.upsertCriterionGrade(grade("e3", anna)).isSome())

        // Every observer re-emits once, straight to the final state: no first()-after-delete reads.
        turbineScope {
            val grades = gradeDao.getGradesForEvaluation("e1").testIn(this)
            val schoolClass = classDao.getClassById("class-9b").testIn(this)
            val evaluation = evaluationDao.getEvaluationById("e1").testIn(this)
            assertEquals(listOf(grade("e1", anna), grade("e1", ben)), grades.awaitItem())
            assertEquals(listOf("anna", "ben"), schoolClass.awaitItem()?.studentIds?.toList())
            assertEquals(current(anna, ben), evaluation.awaitItem()?.students?.toList())

            assertTrue(studentDao.deleteStudent("anna").isSome())

            assertEquals(listOf(grade("e1", ben)), grades.awaitItem())
            assertEquals(listOf("ben"), schoolClass.awaitItem()?.studentIds?.toList())
            assertEquals(current(ben), evaluation.awaitItem()?.students?.toList())
            listOf(grades, schoolClass, evaluation).forEach { it.cancelAndIgnoreRemainingEvents() }
        }

        assertEquals(current(ben), roster("e1"))
        assertEquals(current(dana), roster("e3"))
        assertEquals(listOf("ben"), members("class-9b"))
        assertEquals(listOf("dana"), members("class-9c"))
        assertTrue(gradeDao.getGradesForEvaluation("e3").first().isEmpty())
        assertNull(studentDao.getStudentById("anna").first())
        assertEquals(listOf(dana, ben), studentDao.getAllStudents().first())
        assertTrue(studentDao.deleteStudent("anna").isNone())
    }

    @Test
    fun upsert_class_with_new_students_is_atomic() = withSeeded {
        val dora = Student("dora", "Dora")
        assertTrue(classDao.upsertClass(class9b(anna, ben, cem, dora), listOf(cem, dora)).isSome())
        assertEquals(current(anna, ben, cem, dora), roster("e2"))
        assertEquals(cem, studentDao.getStudentById("cem").first())

        val eve = Student("eve", "Eve")
        val unchanged = class9b(anna, ben, cem, dora)
        assertTrue(
            classDao.upsertClass(unchanged.copy(studentIds = unchanged.studentIds.add("eve")), listOf(eve, Student("x", "X"))).isNone(),
        )
        assertTrue(classDao.upsertClass(unchanged.copy(studentIds = unchanged.studentIds.add("")), listOf(Student("", "Blank"))).isNone())
        assertTrue(
            classDao.upsertClass(
                unchanged.copy(studentIds = unchanged.studentIds.add("eve")),
                listOf(Student("anna", "Renamed"), eve),
            ).isNone(),
        )

        assertNull(studentDao.getStudentById("eve").first())
        assertEquals(anna, studentDao.getStudentById("anna").first())
        assertEquals(listOf("anna", "ben", "cem", "dora"), members("class-9b"))
        assertEquals(current(anna, ben, cem, dora), roster("e1"))
    }

    @Test
    fun add_members_appends_only_the_new_ids_and_rosters_follow() = withSeeded {
        assertEquals(Some(persistentListOf("cem")), classDao.addMembers("class-9b", listOf("anna", "cem"), listOf(cem)))

        assertEquals(listOf("anna", "ben", "cem"), members("class-9b"))
        assertEquals(current(anna, ben, cem), roster("e1"))
        assertEquals(current(anna, ben, cem), roster("e2"))
        assertEquals(current(dana), roster("e3"))
        assertEquals(Some(persistentListOf<String>()), classDao.addMembers("class-9b", listOf("ben"), emptyList()))
        assertEquals(listOf("anna", "ben", "cem"), members("class-9b"))
    }

    @Test
    fun add_members_refused_writes_nothing() = withSeeded {
        val eve = Student("eve", "Eve")
        val students = studentDao.getAllStudents().first()
        listOf(
            classDao.addMembers("missing", listOf("dana"), emptyList()),
            classDao.addMembers("missing", listOf("eve"), listOf(eve)),
            classDao.addMembers("class-9b", listOf("dana", "ghost"), emptyList()),
            classDao.addMembers("class-9b", listOf("dana", ""), emptyList()),
            classDao.addMembers("class-9b", listOf("dana", "dana"), emptyList()),
            classDao.addMembers("class-9b", listOf("dana"), listOf(eve)),
            classDao.addMembers("class-9b", listOf("eve", "anna"), listOf(eve, Student("anna", "Renamed"))),
            // Refused after eve was inserted, so it is rolled back.
            classDao.addMembers("class-9b", listOf("eve", "ghost"), listOf(eve)),
        ).forEachIndexed { index, result -> assertTrue(result.isNone(), "case $index") }

        assertEquals(listOf("anna", "ben"), members("class-9b"))
        assertEquals(students, studentDao.getAllStudents().first())
        assertEquals(current(anna, ben), roster("e1"))
    }

    @Test
    fun remove_members_keeps_the_others_and_graded_rows_and_add_brings_them_back() = withSeeded {
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", anna)).isSome())

        assertEquals(Some(persistentListOf("anna")), classDao.removeMembers("class-9b", listOf("ghost", "dana", "anna")))

        assertEquals(listOf("ben"), members("class-9b"))
        assertEquals(listOf("dana"), members("class-9c"))
        assertEquals(listOf(RosterStudent(anna, leftClass = true), RosterStudent(ben)), roster("e1"))
        assertEquals(current(ben), roster("e2"))
        assertEquals(Some(persistentListOf<String>()), classDao.removeMembers("class-9b", listOf("anna")))
        assertTrue(classDao.removeMembers("missing", listOf("ben")).isNone())

        assertEquals(Some(persistentListOf("anna")), classDao.addMembers("class-9b", listOf("anna"), emptyList()))

        assertEquals(listOf("ben", "anna"), members("class-9b"))
        assertEquals(current(anna, ben), roster("e1"))
        assertEquals(current(anna, ben), roster("e2"))
        assertEquals(listOf(grade("e1", anna)), gradeDao.getGradesForEvaluation("e1").first())
    }

    /** A new member goes after the highest position, not after the member count: positions have gaps after a removal. */
    @Test
    fun add_members_after_a_removal_still_appends_at_the_end() = withSeeded {
        assertTrue(classDao.addMembers("class-9b", listOf("dana"), emptyList()).isSome())
        assertTrue(classDao.removeMembers("class-9b", listOf("anna")).isSome())

        assertTrue(classDao.addMembers("class-9b", listOf("cem"), listOf(cem)).isSome())

        assertEquals(listOf("ben", "dana", "cem"), members("class-9b"))
    }

    @Test
    fun rename_and_archive_change_only_their_own_value() = withSeeded {
        assertTrue(classDao.setClassArchived("class-9b", true).isSome())
        assertTrue(classDao.renameClass("class-9b", "10b").isSome())

        val renamed = SchoolClass("class-9b", "10b", archived = true, studentIds = persistentListOf("anna", "ben"))
        assertEquals(renamed, classDao.getClassById("class-9b").first())
        assertEquals("9c", classDao.getClassById("class-9c").first()?.name)

        assertTrue(classDao.setClassArchived("class-9b", false).isSome())
        assertEquals(renamed.copy(archived = false), classDao.getClassById("class-9b").first())
        assertTrue(classDao.renameClass("missing", "X").isNone())
        assertTrue(classDao.setClassArchived("missing", true).isNone())
    }

    /** Clearing a grade is no class change: the leaver's row stays marked, so nothing disappears while grading. */
    @Test
    fun clearing_a_leavers_last_grade_keeps_their_row() = withSeeded {
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", ben)).isSome())
        assertTrue(classDao.upsertClass(class9b(anna)).isSome())

        assertTrue(gradeDao.deleteCriterionGrade("e1", "ben", "c1").isSome())

        assertEquals(listOf(RosterStudent(anna), RosterStudent(ben, leftClass = true)), roster("e1"))
        assertTrue(gradeDao.getGradesForEvaluation("e1").first().isEmpty())
    }

    @Test
    fun update_evaluation_keeps_roster_and_refuses_class_change() = withSeeded {
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", anna)).isSome())

        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e1", "r1", "Renamed", classId = "class-9b")).isSome())
        assertEquals("Renamed", evaluationDao.getEvaluationById("e1").first()?.name)
        assertEquals("9b", evaluationDao.getEvaluationById("e1").first()?.className)
        assertEquals("E2", evaluationDao.getEvaluationById("e2").first()?.name, "the class's other evaluations keep their names")
        assertEquals(current(anna, ben), roster("e1"))
        assertEquals(listOf(grade("e1", anna)), gradeDao.getGradesForEvaluation("e1").first())

        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e1", "r1", "Moved", classId = "class-9c")).isNone())
        assertEquals("class-9b", evaluationDao.getEvaluationById("e1").first()?.classId)

        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e1", "r2", "Switched", classId = "class-9b")).isSome())
        assertTrue(gradeDao.getGradesForEvaluation("e1").first().isEmpty())
        assertEquals(current(anna, ben), roster("e1"))
    }

    @Test
    fun rename_evaluation_changes_only_the_name_and_never_creates_one() = withSeeded {
        assertTrue(gradeDao.upsertCriterionGrade(grade("e1", ben)).isSome())
        assertTrue(classDao.upsertClass(class9b(anna)).isSome())
        val before = assertNotNull(evaluationDao.getEvaluationById("e1").first())
        val others = evaluationDao.getAllEvaluations().first().filterNot { it.id == "e1" }

        assertTrue(evaluationDao.renameEvaluation("e1", "Renamed").isSome())

        assertEquals(before.copy(name = "Renamed"), evaluationDao.getEvaluationById("e1").first(), "the leaver's row stays")
        assertEquals(listOf(grade("e1", ben)), gradeDao.getGradesForEvaluation("e1").first())
        assertEquals(others, evaluationDao.getAllEvaluations().first().filterNot { it.id == "e1" })
        assertTrue(evaluationDao.renameEvaluation("e1", "Renamed").isSome(), "the same name again is no failure")
        assertTrue(evaluationDao.renameEvaluation("e1", "").isSome())
        assertEquals("", evaluationDao.getEvaluationById("e1").first()?.name)

        assertTrue(evaluationDao.deleteEvaluation("e1").isSome())
        assertTrue(evaluationDao.renameEvaluation("e1", "Back again").isNone())
        assertTrue(evaluationDao.renameEvaluation("missing", "A").isNone())
        assertEquals(others, evaluationDao.getAllEvaluations().first())
    }

    @Test
    fun round_trip_students_classes_evaluations_grades() = withSeeded {
        assertTrue(
            classDao.upsertClass(
                SchoolClass("class-9b", "9b", archived = true, studentIds = persistentListOf("cem", "anna", "ben")),
                listOf(cem),
            ).isSome(),
        )
        val grades = listOf(grade("e1", anna, "c1"), grade("e1", anna, "c2"), grade("e1", cem))
        grades.forEach { assertTrue(gradeDao.upsertCriterionGrade(it).isSome()) }

        assertEquals(
            SchoolClass("class-9b", "9b", archived = true, studentIds = persistentListOf("cem", "anna", "ben")),
            classDao.getClassById("class-9b").first(),
        )
        assertEquals(listOf(dana, anna, ben, cem), studentDao.getAllStudents().first())
        assertEquals(current(anna, ben, cem), roster("e1"))

        evaluationDao.getEvaluationById("e1").test {
            assertEquals("Anna", awaitItem()?.students?.first()?.student?.name)
            assertTrue(studentDao.upsertStudents(listOf(Student("anna", "Anna B."))).isSome())
            assertEquals("Anna B.", awaitItem()?.students?.first()?.student?.name)
            assertTrue(
                classDao.upsertClass(SchoolClass("class-9b", "9b-renamed", studentIds = persistentListOf("cem", "anna", "ben"))).isSome(),
            )
            assertEquals("9b-renamed", awaitItem()?.className)
            cancelAndIgnoreRemainingEvents()
        }

        // Renames update rows in place: REPLACE would cascade and wipe grades, memberships and rosters.
        assertEquals(grades.sortedBy { it.studentId + it.criterionId }, gradeDao.getGradesForEvaluation("e1").first())
        assertEquals(listOf("cem", "anna", "ben"), members("class-9b"))
        assertEquals(false, classDao.getClassById("class-9b").first()?.archived)
        assertEquals(3, roster("e2").size)
    }

    /**
     * Anna: member of 9b (e1, e2) and the club; left 9c with grades in e3 (c1) and e5 (c2). Ben's and Dana's grades are
     * written first as distractors.
     */
    private suspend fun ClassesDaos.seedAnnaEverywhere() {
        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e5", "r1", "E5", classId = "class-9c")).isSome())
        assertTrue(seedClass("class-9c", "9c", dana, anna).isSome())
        assertTrue(seedClass("class-club", "Club", anna).isSome())
        listOf(grade("e1", ben), grade("e3", dana), grade("e1", anna), grade("e1", anna, "c2"), grade("e3", anna), grade("e5", anna, "c2"))
            .forEach { assertTrue(gradeDao.upsertCriterionGrade(it).isSome(), "grade=$it") }
        assertTrue(classDao.upsertClass(SchoolClass("class-9c", "9c", studentIds = persistentListOf("dana"))).isSome())
    }

    private val annaSnapshot = DeletedStudent(
        student = anna,
        classIds = persistentListOf("class-9b", "class-club"),
        rosterEntries = persistentListOf(
            DeletedRosterEntry("e3", leftClass = true),
            DeletedRosterEntry("e1", leftClass = false),
            DeletedRosterEntry("e2", leftClass = false),
            DeletedRosterEntry("e5", leftClass = true),
        ),
        grades = persistentListOf(grade("e1", anna), grade("e1", anna, "c2"), grade("e3", anna), grade("e5", anna, "c2")),
    )

    private suspend fun ClassesDaos.rosterSet(evaluationId: String): Set<RosterStudent> = roster(evaluationId).toSet()

    private suspend fun ClassesDaos.allGrades(vararg evaluationIds: String): Set<CriterionGrade> =
        gradeDao.getGradesForEvaluations(evaluationIds.toList()).first().toSet()

    @Test
    fun delete_student_returns_snapshot() = withSeeded {
        seedAnnaEverywhere()

        turbineScope {
            val grades = gradeDao.getGradesForEvaluation("e1").testIn(this)
            val schoolClass = classDao.getClassById("class-club").testIn(this)
            val leaverEvaluation = evaluationDao.getEvaluationById("e3").testIn(this)
            assertEquals(listOf(grade("e1", anna), grade("e1", anna, "c2"), grade("e1", ben)), grades.awaitItem())
            assertEquals(listOf("anna"), schoolClass.awaitItem()?.studentIds?.toList())
            assertEquals(
                listOf(RosterStudent(dana), RosterStudent(anna, leftClass = true)),
                leaverEvaluation.awaitItem()?.students?.toList(),
            )

            assertEquals(annaSnapshot, studentDao.deleteStudent("anna").getOrNull())

            assertEquals(listOf(grade("e1", ben)), grades.awaitItem())
            assertEquals(emptyList(), schoolClass.awaitItem()?.studentIds?.toList())
            assertEquals(current(dana), leaverEvaluation.awaitItem()?.students?.toList())
            listOf(grades, schoolClass, leaverEvaluation).forEach { it.cancelAndIgnoreRemainingEvents() }
        }

        assertEquals(setOf(grade("e1", ben), grade("e3", dana)), allGrades("e1", "e2", "e3", "e5"))
        assertEquals(listOf("ben"), members("class-9b"))
        assertEquals(listOf("dana"), members("class-9c"))
        assertTrue(studentDao.deleteStudent("anna").isNone())
        assertTrue(studentDao.deleteStudent("missing").isNone())
    }

    @Test
    fun restore_student_puts_everything_back() = withSeeded {
        seedAnnaEverywhere()
        val evaluationIds = listOf("e1", "e2", "e3", "e5")
        val rostersBefore = evaluationIds.associateWith { rosterSet(it) }
        val gradesBefore = allGrades(*evaluationIds.toTypedArray())
        val deleted = assertNotNull(studentDao.deleteStudent("anna").getOrNull())

        assertTrue(studentDao.restoreStudent(deleted).isSome())

        assertEquals(anna, studentDao.getStudentById("anna").first())
        assertEquals(listOf("ben", "anna"), members("class-9b"), "appended (OQ-12 B)")
        assertEquals(listOf("anna"), members("class-club"))
        assertEquals(listOf("dana"), members("class-9c"))
        assertEquals(rostersBefore, evaluationIds.associateWith { rosterSet(it) })
        assertEquals(gradesBefore, allGrades(*evaluationIds.toTypedArray()))
        assertEquals(annaSnapshot, studentDao.deleteStudent("anna").getOrNull(), "the restored state snapshots the same")

        assertTrue(studentDao.restoreStudent(deleted).isSome())
        val restored = evaluationIds.associateWith { rosterSet(it) }
        assertTrue(studentDao.restoreStudent(deleted).isNone(), "the id exists again")
        assertEquals(restored, evaluationIds.associateWith { rosterSet(it) })
        assertEquals(listOf("ben", "anna"), members("class-9b"))
        assertEquals(0, foreignKeyViolations())
    }

    @Test
    fun restore_student_skips_what_no_longer_exists() = withSeeded {
        seedAnnaEverywhere()
        val deleted = assertNotNull(studentDao.deleteStudent("anna").getOrNull())
        assertTrue(classDao.deleteClass("class-club").isSome())
        assertTrue(evaluationDao.deleteEvaluation("e2").isSome())
        assertTrue(rubricDao.upsertRubric(rubric.copy(criteria = persistentListOf(Criterion("c2", "Two", 1.0)))).isSome())
        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e4", "r1", "Created since", classId = "class-9b")).isSome())

        assertTrue(studentDao.restoreStudent(deleted).isSome())

        assertEquals(listOf("ben", "anna"), members("class-9b"))
        assertNull(classDao.getClassById("class-club").first())
        assertNull(evaluationDao.getEvaluationById("e2").first())
        assertEquals(setOf(RosterStudent(ben), RosterStudent(anna)), rosterSet("e1"))
        assertEquals(current(ben, anna), roster("e4"), "a new evaluation of the class gets a Not started row")
        assertEquals(
            setOf(grade("e1", anna, "c2"), grade("e5", anna, "c2")),
            allGrades("e1", "e3", "e4", "e5").filter {
                it.studentId == "anna"
            }.toSet(),
        )
        assertEquals(0, foreignKeyViolations())
    }

    @Test
    fun restore_drops_left_class_row_without_grades() = withSeeded {
        seedAnnaEverywhere()
        val deleted = assertNotNull(studentDao.deleteStudent("anna").getOrNull())
        assertTrue(rubricDao.upsertRubric(rubric.copy(criteria = persistentListOf(Criterion("c2", "Two", 1.0)))).isSome())

        assertTrue(studentDao.restoreStudent(deleted).isSome())

        assertEquals(current(dana), roster("e3"), "its only grade was on the removed criterion c1")
        assertEquals(listOf(RosterStudent(dana), RosterStudent(anna, leftClass = true)), roster("e5"))
        assertEquals(listOf(grade("e5", anna, "c2")), gradeDao.getGradesForEvaluation("e5").first())
        assertEquals(0, foreignKeyViolations())
    }

    /** NaN is left out: SQL stores it as NULL. */
    @Test
    fun a_damaged_grade_is_read_as_stored_and_survives_a_student_delete_and_restore() = withSeeded {
        val damaged = listOf(
            grade("e1", anna).copy(exactPercent = 1.5),
            grade("e1", anna, "c2").copy(exactPercent = -0.5),
            grade("e2", anna).copy(exactPercent = Double.POSITIVE_INFINITY),
        )
        val good = grade("e1", ben).copy(exactPercent = 0.5)
        (listOf(good) + damaged).forEach { assertTrue(gradeDao.upsertCriterionGrade(it).isSome()) }
        assertEquals((damaged + good).toSet(), allGrades("e1", "e2"))

        val deleted = assertNotNull(studentDao.deleteStudent("anna").getOrNull())
        assertEquals(setOf(good), allGrades("e1", "e2"))
        assertTrue(studentDao.restoreStudent(deleted).isSome())

        assertEquals((damaged + good).toSet(), allGrades("e1", "e2"))
    }
}

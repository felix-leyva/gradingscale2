package de.felixlf.gradingscale2.db

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOne
import app.cash.turbine.test
import arrow.core.None
import arrow.core.Some
import arrow.core.getOrElse
import arrow.core.left
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.ana
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.ben
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.captureTest
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.evaluation1
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.rubric1
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scale
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scaleA
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.entities.daos.RestoreGradeScaleResult
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.sharing.CopyScale
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareOrigin
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every writing DAO method marks exactly the rows it changed (#107). A new one needs its test here. */
internal class ChangeCaptureDaoTest {

    private val gradeA1 = Grade("Name a1", 0.9, "scale-a", "Scale scale-a", "a1")
    private val class1 = SchoolClass("k1", "9b", studentIds = persistentListOf("ana", "ben", "cem"))
    private val gina = Student("gina", "Gina")
    private val anasMarks = arrayOf(
        "students~ana",
        "classMembers~k1~ana",
        "rosterRows~e1~ana",
        "rosterRows~e3~ana",
        "criterionGrades~e1~ana~c1a",
        "criterionGrades~e1~ana~c2",
        "criterionGrades~e3~ana~d1a",
    )

    @Test
    fun createBuiltInGradeScales() = captureTest {
        val shipped = persistentListOf(scale("builtin-0", "builtin-0-0" to 0.5, "builtin-0-1" to 0.0), scale("builtin-1"))

        assertMarks("gradeScales~builtin-0", "grades~builtin-0-0", "grades~builtin-0-1", "gradeScales~builtin-1") {
            scaleDao.createBuiltInGradeScales(shipped).assertWritten()
        }
        assertMarks { scaleDao.createBuiltInGradeScales(shipped).assertWritten() }
    }

    /** A reused scale is not written, and the local origin table is not synced. */
    @Test
    fun insertSharedCopy() = captureTest {
        val shareId = checkNotNull(ShareId.parseOrNull("3q2-7wAAQJmZ8Q2qVb1aWg"))
        val origin = ShareOrigin(shareId, country = "DE", city = null, importedAt = 1)
        val copied = rubric1.copy(
            id = "r3",
            gradeScaleId = "scale-c",
            criteria = persistentListOf(Criterion("x1", "Content", 1.0)),
            descriptors = persistentListOf(Descriptor("r3", "x1", "l1", "Fluent")),
        )
        val withNewScale = SharedCopy(CopyScale.New(scale("scale-c", "n1" to 0.4), shareId), copied, origin)
        val reusing = SharedCopy(
            CopyScale.Reused("scale-a"),
            copied.copy(
                id = "r4",
                gradeScaleId = "scale-a",
                criteria = persistentListOf(Criterion("x2", "Content", 1.0)),
                descriptors = persistentListOf(),
            ),
            origin,
        )

        assertMarks("gradeScales~scale-c", "grades~n1", "rubrics~r3") { sharedCopyDao.insert(withNewScale).assertWritten() }
        assertMarks("rubrics~r4") { sharedCopyDao.insert(reusing).assertWritten() }
        assertMarks { assertEquals(None, sharedCopyDao.insert(withNewScale)) }
    }

    @Test
    fun upsertGradeScale() = captureTest {
        assertMarks("gradeScales~scale-c", "grades~n1") { scaleDao.upsertGradeScale(scale("scale-c", "n1" to 0.4)).assertWritten() }
        assertMarks { scaleDao.upsertGradeScale(scaleA).assertWritten() }
        assertMarks("gradeScales~scale-a") { scaleDao.upsertGradeScale(scaleA.copy(gradeScaleName = "New")).assertWritten() }
        assertMarks("gradeScales~scale-a", "grades~a1", "grades~a3", "grades~a4") {
            scaleDao.upsertGradeScale(scale("scale-a", "a1" to 0.8, "a2" to 0.5, "a4" to 0.0)).assertWritten()
        }
        assertMarks("grades~a1", "grades~a2", "grades~a4") { scaleDao.upsertGradeScale(scale("scale-a")).assertWritten() }
    }

    @Test
    fun deleteGradeScale() = captureTest {
        assertMarks { assertEquals(None, scaleDao.deleteGradeScale("unknown")) }
        assertMarks("gradeScales~scale-a", "grades~a1", "grades~a2", "grades~a3") { scaleDao.deleteGradeScale("scale-a").assertWritten() }
    }

    /** The copy of the levels goes with it, which changes the rubric. */
    @Test
    fun restoreGradeScale() = captureTest {
        assertMarks { assertEquals(RestoreGradeScaleResult.IdTaken, scaleDao.restoreGradeScale(scaleA)) }
        val copied = Rubric("r9", "Copied", gradeScaleId = "scale-c", criteria = rubric1.criteria.renamed(), deletedScaleLevels = levelsOfC)
        val withoutCopy = copied.copy(id = "r8", criteria = copied.criteria.renamed(), deletedScaleLevels = persistentListOf())
        listOf(copied, withoutCopy).forEach { daos.rubricDao.upsertRubric(it).assertWritten() }

        assertMarks("gradeScales~scale-c", "grades~n1", "grades~n2", "rubrics~r9") {
            assertEquals(RestoreGradeScaleResult.Restored, scaleDao.restoreGradeScale(scale("scale-c", "n1" to 0.4, "n2" to 0.0)))
        }
    }

    private val levelsOfC = persistentListOf(CustomLevel("n1", "Name n1", 0.4), CustomLevel("n2", "Name n2", 0.0))

    private fun List<Criterion>.renamed(): PersistentList<Criterion> =
        map { it.copy(id = "${it.id}x", subCriteria = it.subCriteria.renamed()) }.toPersistentList()

    @Test
    fun upsertGrade() = captureTest {
        assertMarks { assertEquals(Some(1L), gradesDao.upsertGrade(gradeA1)) }
        assertMarks("grades~a1") { assertEquals(Some(1L), gradesDao.upsertGrade(gradeA1.copy(percentage = 0.95))) }
        assertMarks("grades~a1") { gradesDao.upsertGrade(gradeA1.copy(idOfGradeScale = "scale-b")).assertWritten() }
        assertMarks("grades~n1") { gradesDao.upsertGrade(gradeA1.copy(uuid = "n1")).assertWritten() }
    }

    @Test
    fun deleteGrade() = captureTest {
        assertMarks { assertEquals(None, gradesDao.deleteGrade("unknown")) }
        assertMarks("grades~a2") { gradesDao.deleteGrade("a2").assertWritten() }
    }

    /** Its levels and descriptors are written again, so a save without a change marks the rubric too, but nothing else. */
    @Test
    fun upsertRubric_unchanged_edited_or_new_marks_the_rubric_only() = captureTest {
        assertMarks("rubrics~r1") { daos.rubricDao.upsertRubric(rubric1).assertWritten() }
        assertMarks("rubrics~r1") { daos.rubricDao.upsertRubric(rubric1.copy(name = "New", isDraft = true)).assertWritten() }
        val copy = rubric1.copy(id = "r3", criteria = persistentListOf(Criterion("n1", "All", 1.0)), descriptors = persistentListOf())
        assertMarks("rubrics~r3") { daos.rubricDao.upsertRubric(copy).assertWritten() }
    }

    @Test
    fun upsertRubric_without_a_criterion_marks_its_grades() = captureTest {
        val withoutStyle = rubric1.copy(criteria = persistentListOf(rubric1.criteria.first().copy(weight = 1.0)))

        assertMarks("rubrics~r1", "criterionGrades~e1~ana~c2", "criterionGrades~e1~fred~c2", "criterionGrades~e2~ben~c2") {
            daos.rubricDao.upsertRubric(withoutStyle).assertWritten()
        }
    }

    @Test
    fun upsertRubric_with_a_leaf_that_becomes_a_parent_marks_its_grades() = captureTest {
        val (content, style) = rubric1.criteria
        val divided = style.copy(subCriteria = persistentListOf(Criterion("c2a", "Words", 0.5), Criterion("c2b", "Tone", 0.5)))

        assertMarks("rubrics~r1", "criterionGrades~e1~ana~c2", "criterionGrades~e1~fred~c2", "criterionGrades~e2~ben~c2") {
            daos.rubricDao.upsertRubric(rubric1.copy(criteria = persistentListOf(content, divided))).assertWritten()
        }
    }

    @Test
    fun deleteRubric() = captureTest {
        storeUnusedRubric()
        assertMarks { daos.rubricDao.deleteRubric("unknown").assertWritten() }
        assertMarks("rubrics~$UNUSED_RUBRIC") { daos.rubricDao.deleteRubric(UNUSED_RUBRIC).assertWritten() }
    }

    private suspend fun CaptureWorld.storeUnusedRubric() {
        val criteria = persistentListOf(Criterion("u1", "All", 1.0, persistentListOf(Criterion("u1a", "One", 1.0))))
        val descriptors = persistentListOf(Descriptor(UNUSED_RUBRIC, "u1a", "l1", "Text"))
        daos.rubricDao.upsertRubric(rubric1.copy(id = UNUSED_RUBRIC, criteria = criteria, descriptors = descriptors)).assertWritten()
    }

    @Test
    fun descriptor_writes_mark_their_rubric() = captureTest {
        val onStyle = Descriptor("r1", "c2", "l1", "Lively")
        val onVoice = Descriptor("r2", "d1b", "m1", "Steady")

        assertMarks("rubrics~r1") { daos.rubricDao.upsertDescriptor(onStyle).assertWritten() }
        assertMarks("rubrics~r1", "rubrics~r2") {
            daos.rubricDao.upsertDescriptors(listOf(onStyle.copy(text = "New"), onVoice)).assertWritten()
        }
        assertMarks { daos.rubricDao.upsertDescriptors(emptyList()).assertWritten() }
        assertMarks("rubrics~r1") { daos.rubricDao.deleteDescriptorsForCriterion("r1", "c2").assertWritten() }
        assertMarks { daos.rubricDao.deleteDescriptorsForCriterion("r1", "c2").assertWritten() }
    }

    @Test
    fun upsertEvaluation() = captureTest {
        assertMarks("evaluations~e4", "rosterRows~e4~ben", "rosterRows~e4~dana") {
            daos.evaluationDao.upsertEvaluation(Evaluation("e4", "r2", "New", classId = "k2")).assertWritten()
        }
        assertMarks { daos.evaluationDao.upsertEvaluation(evaluation1).assertWritten() }
        assertMarks("evaluations~e1") { daos.evaluationDao.upsertEvaluation(evaluation1.copy(name = "New")).assertWritten() }
        assertMarks(
            "evaluations~e1",
            "criterionGrades~e1~ana~c1a",
            "criterionGrades~e1~ana~c2",
            "criterionGrades~e1~ben~c1b",
            "criterionGrades~e1~fred~c2",
        ) { daos.evaluationDao.upsertEvaluation(evaluation1.copy(rubricId = "r2")).assertWritten() }
    }

    @Test
    fun renameEvaluation() = captureTest {
        assertMarks("evaluations~e2") { daos.evaluationDao.renameEvaluation("e2", "New").assertWritten() }
        assertMarks { daos.evaluationDao.renameEvaluation("e2", "New").assertWritten() }
        assertMarks { assertEquals(None, daos.evaluationDao.renameEvaluation("unknown", "New")) }
    }

    @Test
    fun deleteEvaluation() = captureTest {
        assertMarks("evaluations~e2", "rosterRows~e2~ben", "rosterRows~e2~dana", "criterionGrades~e2~ben~c2") {
            daos.evaluationDao.deleteEvaluation("e2").assertWritten()
        }
    }

    /** REPLACE writes the row again, so entering the same grade marks it too; the content hash (#111) sorts that out. */
    @Test
    fun upsertCriterionGrade() = captureTest {
        assertMarks("criterionGrades~e1~cem~c2") {
            daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "cem", "c2", "l1")).assertWritten()
        }
        assertMarks("criterionGrades~e1~ana~c2") {
            daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ana", "c2", "l1", 0.8)).assertWritten()
        }
        assertMarks("criterionGrades~e1~ana~c2") {
            daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ana", "c2", "l1", 0.8)).assertWritten()
        }
    }

    @Test
    fun deleteCriterionGrade() = captureTest {
        assertMarks("criterionGrades~e1~ana~c2") { daos.gradeDao.deleteCriterionGrade("e1", "ana", "c2").assertWritten() }
        assertMarks { daos.gradeDao.deleteCriterionGrade("e1", "ana", "c2").assertWritten() }
    }

    @Test
    fun deleteGradesForCriteria() = captureTest {
        assertMarks("criterionGrades~e1~ana~c1a", "criterionGrades~e1~ben~c1b") {
            daos.gradeDao.deleteGradesForCriteria(listOf("c1a", "c1b", "d1b")).assertWritten()
        }
        assertMarks { daos.gradeDao.deleteGradesForCriteria(emptyList()).assertWritten() }
    }

    @Test
    fun deleteGradesForStudent() = captureTest {
        assertMarks("criterionGrades~e1~ana~c1a", "criterionGrades~e1~ana~c2") {
            daos.gradeDao.deleteGradesForStudent("e1", "ana").assertWritten()
        }
    }

    @Test
    fun deleteGradesForEvaluation() = captureTest {
        assertMarks("criterionGrades~e2~ben~c2") { daos.gradeDao.deleteGradesForEvaluation("e2").assertWritten() }
    }

    @Test
    fun upsertStudents() = captureTest {
        assertMarks("students~ben", "students~gina") {
            daos.studentDao.upsertStudents(listOf(ana, ben.copy(name = "Ben B."), gina)).assertWritten()
        }
    }

    @Test
    fun deleteStudent() = captureTest {
        assertMarks { assertEquals(None, daos.studentDao.deleteStudent("unknown")) }
        assertMarks(*anasMarks) { daos.studentDao.deleteStudent("ana").assertWritten() }
    }

    @Test
    fun restoreStudent() = captureTest {
        val deletedAna = daos.studentDao.deleteStudent("ana").getOrElse { error("not deleted") }
        val deletedFred = daos.studentDao.deleteStudent("fred").getOrElse { error("not deleted") }

        assertMarks(*anasMarks) { daos.studentDao.restoreStudent(deletedAna).assertWritten() }
        assertMarks("students~fred", "rosterRows~e1~fred", "criterionGrades~e1~fred~c2") {
            daos.studentDao.restoreStudent(deletedFred).assertWritten()
        }
        assertMarks { assertEquals(None, daos.studentDao.restoreStudent(deletedAna)) }
    }

    @Test
    fun upsertClass_details_and_new_class() = captureTest {
        assertMarks { daos.classDao.upsertClass(class1).assertWritten() }
        assertMarks("classes~k1") { daos.classDao.upsertClass(class1.copy(name = "10b")).assertWritten() }
        assertMarks("classes~k3", "classMembers~k3~eve") {
            daos.classDao.upsertClass(SchoolClass("k3", "7a", studentIds = persistentListOf("eve"))).assertWritten()
        }
    }

    @Test
    fun upsertClass_with_more_members() = captureTest {
        assertMarks(
            "classMembers~k1~eve",
            "rosterRows~e1~eve",
            "rosterRows~e3~eve",
            "students~gina",
            "classMembers~k1~gina",
            "rosterRows~e1~gina",
            "rosterRows~e3~gina",
        ) {
            daos.classDao.upsertClass(
                class1.copy(studentIds = class1.studentIds.addAll(listOf("eve", "gina"))),
                listOf(gina),
            ).assertWritten()
        }
    }

    /** Ben has a grade in e1 only: there his row changes, in e3 it goes. Cem moves up. */
    @Test
    fun upsertClass_without_a_graded_member() = captureTest {
        assertMarks("classMembers~k1~ben", "rosterRows~e1~ben", "rosterRows~e3~ben", "classMembers~k1~cem") {
            daos.classDao.upsertClass(class1.copy(studentIds = persistentListOf("ana", "cem"))).assertWritten()
        }
    }

    @Test
    fun upsertClass_without_an_ungraded_member() = captureTest {
        assertMarks("classMembers~k1~cem", "rosterRows~e1~cem", "rosterRows~e3~cem") {
            daos.classDao.upsertClass(class1.copy(studentIds = persistentListOf("ana", "ben"))).assertWritten()
        }
    }

    @Test
    fun upsertClass_in_another_order_marks_who_moved() = captureTest {
        assertMarks("classMembers~k1~ana", "classMembers~k1~cem") {
            daos.classDao.upsertClass(class1.copy(studentIds = persistentListOf("cem", "ben", "ana"))).assertWritten()
        }
    }

    /** Fred comes back to his row in e1 and gets a new one in e3; Ana is a member already. */
    @Test
    fun addMembers() = captureTest {
        assertMarks(
            "classMembers~k1~fred",
            "rosterRows~e1~fred",
            "rosterRows~e3~fred",
            "students~gina",
            "classMembers~k1~gina",
            "rosterRows~e1~gina",
            "rosterRows~e3~gina",
        ) { daos.classDao.addMembers("k1", listOf("ana", "fred", "gina"), listOf(gina)).assertWritten() }
        assertMarks { daos.classDao.addMembers("k1", listOf("ana", "fred"), emptyList()).assertWritten() }
    }

    /** The positions behind Ana stay, so Ben and Cem are not marked. Dana is no member. */
    @Test
    fun removeMembers() = captureTest {
        assertMarks("classMembers~k1~ana", "rosterRows~e1~ana", "rosterRows~e3~ana") {
            daos.classDao.removeMembers("k1", listOf("dana", "ana")).assertWritten()
        }
        assertMarks { daos.classDao.removeMembers("k1", listOf("dana", "ana")).assertWritten() }
    }

    @Test
    fun renameClass() = captureTest {
        assertMarks("classes~k1") { daos.classDao.renameClass("k1", "10b").assertWritten() }
        assertMarks { daos.classDao.renameClass("k1", "10b").assertWritten() }
    }

    @Test
    fun setClassArchived() = captureTest {
        assertMarks("classes~k2") { daos.classDao.setClassArchived("k2", true).assertWritten() }
        assertMarks { daos.classDao.setClassArchived("k2", true).assertWritten() }
    }

    @Test
    fun deleteClass() = captureTest {
        assertMarks("classes~k0", "classMembers~k0~cem", "classMembers~k0~dana") { daos.classDao.deleteClass("k0").assertWritten() }
    }

    @Test
    fun weighted_grades_are_not_synced() = captureTest {
        listOf("w1", "w2").forEach { id ->
            assertMarks { weightedDao.upsertWeightedGrade(WeightedGrade(percentage = 0.9, weight = 2.0, uuid = id)).assertWritten() }
        }
        assertMarks { weightedDao.deleteWeightedGrade("w1").assertWritten() }
    }

    @Test
    fun a_refused_write_marks_nothing() = captureTest {
        val stored = driver.dump()
        assertMarks { assertEquals(None, daos.classDao.deleteClass("k1")) }
        assertMarks { assertEquals(DeleteRubricError.UsedByEvaluations(2).left(), daos.rubricDao.deleteRubric("r1")) }
        assertMarks { assertEquals(None, gradesDao.upsertGrade(gradeA1.copy(idOfGradeScale = "unknown"))) }
        assertMarks {
            assertEquals(
                None,
                daos.classDao.upsertClass(class1.copy(studentIds = persistentListOf("gina", "unknown")), listOf(gina)),
            )
        }
        assertMarks { assertEquals(None, daos.classDao.addMembers("k1", listOf("gina", "unknown"), listOf(gina))) }
        val onParent = Descriptor("r1", "c1", "l1", "Not a leaf")
        assertMarks { assertEquals(None, daos.rubricDao.upsertDescriptors(listOf(onParent.copy(criterionId = "c2"), onParent))) }
        assertEquals(stored, driver.dump())
    }

    /** The marks of the statements before the failure go with them. */
    @Test
    fun a_write_that_fails_halfway_marks_nothing() = captureTest {
        storeUnusedRubric()
        val stored = driver.dump()
        val writes = mapOf<String, suspend () -> Any>(
            "DELETE FROM student WHERE" to { daos.studentDao.deleteStudent("ana") },
            "INSERT INTO evaluation_student" to { daos.classDao.addMembers("k1", listOf("eve"), emptyList()) },
            "INSERT INTO grade (" to { scaleDao.upsertGradeScale(scale("scale-a", "a1" to 0.8, "a4" to 0.0)) },
            "INSERT INTO class_student" to { daos.classDao.upsertClass(SchoolClass("k9", "8a", studentIds = persistentListOf("eve"))) },
        )
        writes.forEach { (failOn, write) ->
            driver.failOn = failOn
            assertMarks { assertEquals(None, write(), failOn) }
            driver.failOn = null
            assertEquals(stored, driver.dump(), failOn)
        }
        driver.failOn = "DELETE FROM rubric WHERE"
        assertMarks { assertEquals(DeleteRubricError.WriteFailed.left(), daos.rubricDao.deleteRubric(UNUSED_RUBRIC)) }
        driver.failOn = null
        assertEquals(stored, driver.dump())
    }

    /** The engine waits on such a flow (#115). The delete reaches most rows only through its own statements and cascades. */
    @Test
    fun a_change_wakes_an_observer_of_syncable() = captureTest {
        setCapture(true)
        val count = Query(-1, arrayOf("syncable"), driver, "SELECT COUNT(*) FROM syncable") { it.getLong(0)!! }

        count.asFlow().mapToOne(SqlTestDispatchers.io).test {
            assertEquals(0L, awaitItem())
            daos.classDao.renameClass("k1", "10b").assertWritten()
            assertEquals(1L, awaitItem())
            daos.studentDao.deleteStudent("ana").assertWritten()
            assertEquals(1L + anasMarks.size, awaitItem())
        }
    }

    private companion object {
        /** Beside the data of [CaptureWorld], where every rubric has an evaluation. */
        const val UNUSED_RUBRIC = "r9"
    }
}

package de.felixlf.gradingscale2.entities.usecases.classes

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.noScaleRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.zoe
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GetClassUseCaseTest {

    private val club = schoolClass("class-club", "Spanish club", anna, zoe)
    private val eightA = schoolClass("class-8a", "8a", anna, archived = true)
    private val nineB = schoolClass("class-9b", "9b", lena, mia, anna, jonas)
    private val tenA = schoolClass("class-10a", "10a")
    private val nineBRoster = arrayOf(RosterStudent(lena), RosterStudent(mia), RosterStudent(anna), RosterStudent(jonas))

    private fun seed(harness: ClassesTestHarness) {
        harness.state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric, noScaleRubric),
            students = persistentListOf(zoe, lena, mia, anna, jonas),
            classes = persistentListOf(club, eightA, nineB, tenA),
            evaluations = persistentListOf(
                evaluation("e0", club.id, RosterStudent(anna), RosterStudent(zoe)),
                evaluation("e1", nineB.id, *nineBRoster),
                evaluation("e2", nineB.id, *nineBRoster, rubricId = noScaleRubric.id),
                evaluation("e3", nineB.id, *nineBRoster, rubricId = "deleted-rubric"),
            ),
            grades = persistentListOf(
                grade("e0", zoe),
                grade("e0", zoe, "c2"),
                grade("e1", anna),
                grade("e1", anna, "c2"),
                grade("e1", lena),
                grade("e1", lena, "c2"),
                grade("e1", jonas),
            ),
        )
    }

    @Test
    fun class_details_members_and_evaluations() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)

        harness.getClass(nineB.id).test {
            val details = assertNotNull(awaitItem())
            assertEquals(nineB, details.schoolClass)
            assertEquals(listOf(anna, jonas, lena, mia), details.members.map { it.student })
            assertEquals(
                StudentWithClasses(
                    anna,
                    persistentListOf(
                        ClassRef("class-8a", "8a", true),
                        ClassRef("class-9b", "9b", false),
                        ClassRef("class-club", "Spanish club", false),
                    ),
                ),
                details.members[0],
            )
            assertEquals(listOf("e1", "e2", "e3"), details.evaluations.map { it.evaluation.id })
            val (oral, noScale, noRubric) = details.evaluations
            assertEquals(ClassEvaluation(harness.storedEvaluation("e1"), "Oral exam, year 9", completedCount = 2), oral)
            assertEquals(4, oral.rosterCount)
            assertEquals(ClassEvaluation(harness.storedEvaluation("e2"), "Essay", completedCount = null), noScale)
            assertEquals(ClassEvaluation(harness.storedEvaluation("e3"), null, completedCount = null), noRubric)
            assertEquals(3, details.evaluationCount)
            assertEquals(true, details.isUsed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Lena left with grades and counts; Mia left without any, so the card counts neither her nor her row. */
    @Test
    fun class_card_roster_count_hides_ungraded_leavers() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)
        val leavers = listOf(lena, mia).map { RosterStudent(it, leftClass = true) }
        val roster = (leavers + RosterStudent(anna) + RosterStudent(jonas)).toTypedArray()
        harness.state.snapshot.update {
            it.copy(
                evaluations = persistentListOf(
                    evaluation("e1", nineB.id, *roster),
                    evaluation("e2", nineB.id, *roster, rubricId = noScaleRubric.id),
                    evaluation("e4", nineB.id, RosterStudent(mia, leftClass = true)),
                ),
            )
        }

        harness.getClass(nineB.id).test {
            val (known, unknown, onlyHidden) = assertNotNull(awaitItem()).evaluations
            assertEquals(2 to 3, known.completedCount to known.rosterCount, "Anna and Lena done, Jonas in progress")
            assertEquals(null to 4, unknown.completedCount to unknown.rosterCount, "no scale: every row counts")
            assertEquals(0 to 0, onlyHidden.completedCount to onlyHidden.rosterCount)
            assertEquals(4, known.evaluation.students.size, "hidden, not deleted")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun unknown_class_is_null_and_a_deleted_class_emits_null() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)
        harness.getClass("missing").test {
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        harness.getClass(tenA.id).test {
            assertNotNull(awaitItem())
            assertEquals(tenA, harness.deleteClass(tenA.id).getOrNull())
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun new_class_without_evaluations_emits() = runTest {
        val harness = ClassesTestHarness(this)
        seed(harness)

        harness.getClass(tenA.id).test {
            assertEquals(ClassDetails(tenA, persistentListOf(), persistentListOf()), awaitItem())

            val created = Evaluation(id = "e9", rubricId = "r1", name = "New", classId = tenA.id)
            assertEquals("e9", harness.evaluationRepository.upsertEvaluation(created).getOrNull())
            val withEvaluation = assertNotNull(awaitUntil { it?.evaluations?.isNotEmpty() == true })
            assertEquals(listOf(ClassEvaluation(harness.storedEvaluation("e9"), "Oral exam, year 9", 0)), withEvaluation.evaluations)
            assertEquals(0, withEvaluation.evaluations.single().rosterCount)
            assertEquals(false, ClassDetails(tenA, persistentListOf(), persistentListOf()).isUsed)
            cancelAndIgnoreRemainingEvents()
        }
    }
}

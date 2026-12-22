package de.felixlf.gradingscale2.entities.usecases.classes

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.zoe
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GetClassesUseCaseTest {

    private val club = schoolClass("class-club", "Zoe club", zoe)
    private val nineB = schoolClass("class-9b", "9b", lena, anna, jonas)
    private val eightA = schoolClass("class-8a", "8a", mia, archived = true)
    private val tenA = schoolClass("class-10a", "10a")

    @Test
    fun classes_with_counts_sorted() = runTest {
        val harness = ClassesTestHarness(this)
        harness.state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(oralRubric),
            students = persistentListOf(zoe, lena, anna, jonas, mia),
            classes = persistentListOf(club, nineB, eightA, tenA),
            evaluations = persistentListOf(
                evaluation("e0", club.id, RosterStudent(zoe)),
                evaluation("e1", nineB.id, RosterStudent(lena), RosterStudent(anna), RosterStudent(jonas)),
                evaluation("e2", nineB.id, RosterStudent(lena), RosterStudent(anna), RosterStudent(jonas)),
            ),
        )

        harness.getClasses().test {
            val summaries = awaitItem()
            assertEquals(listOf("8a", "9b", "10a", "Zoe club"), summaries.map { it.schoolClass.name })
            val (archived, used, empty, single) = summaries
            assertEquals(ClassSummary(eightA, persistentListOf(mia), evaluationCount = 0), archived)
            assertTrue(archived.schoolClass.archived)
            assertEquals(false, archived.isUsed)
            assertEquals(1, archived.studentCount)
            assertEquals(listOf(anna, jonas, lena), used.students)
            assertEquals(3, used.studentCount)
            assertEquals(2, used.evaluationCount)
            assertTrue(used.isUsed)
            assertEquals(ClassSummary(tenA, persistentListOf(), evaluationCount = 0), empty)
            assertEquals(0, empty.studentCount)
            assertEquals(1, single.evaluationCount)

            assertTrue(harness.addMembers(tenA.id, listOf(mia.id), listOf("Ben")).isSome())
            val updated = awaitUntil { list -> list[2].studentCount == 2 }
            assertEquals(listOf("Ben", "Mia Schulz"), updated[2].students.map { it.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The older namesake first, as on the class screen, whatever the order in which they joined the class. */
    @Test
    fun summaries_namesakesInCreationOrder() = runTest {
        val older = Student("a1", "Anna Becker")
        val newer = Student("a2", "Anna Becker")
        val harness = ClassesTestHarness(this)
        harness.state.snapshot.value = FakeRubricSnapshot(
            students = persistentListOf(zoe, older, mia, newer),
            classes = persistentListOf(schoolClass("class-9b", "9b", newer, zoe, older)),
        )

        harness.getClasses().test {
            assertEquals(listOf(older, newer, zoe), awaitItem().single().students)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun no_classes_emits_empty_list() = runTest {
        ClassesTestHarness(this).getClasses().test {
            assertEquals(emptyList(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}

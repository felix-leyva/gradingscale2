package de.felixlf.gradingscale2.entities.usecases.classes

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.zoe
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GetStudentsUseCaseTest {

    @Test
    fun students_with_classes() = runTest {
        val harness = ClassesTestHarness(this)
        val newerAnna = Student("anna-2", "Anna Becker")
        harness.state.snapshot.value = FakeRubricSnapshot(
            students = persistentListOf(zoe, anna, lena, newerAnna),
            classes = persistentListOf(
                schoolClass("class-club", "Spanish club", anna),
                schoolClass("class-10a", "10a", anna, lena),
                schoolClass("class-9b", "9b", anna, archived = true),
            ),
        )

        harness.getStudents().test {
            assertEquals(
                listOf(
                    StudentWithClasses(
                        anna,
                        persistentListOf(
                            ClassRef("class-9b", "9b", true),
                            ClassRef("class-10a", "10a", false),
                            ClassRef("class-club", "Spanish club", false),
                        ),
                    ),
                    StudentWithClasses(newerAnna, persistentListOf()),
                    StudentWithClasses(lena, persistentListOf(ClassRef("class-10a", "10a", false))),
                    StudentWithClasses(zoe, persistentListOf()),
                ),
                awaitItem(),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun no_students_emits_empty_list() = runTest {
        ClassesTestHarness(this).getStudents().test {
            assertEquals(emptyList(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}

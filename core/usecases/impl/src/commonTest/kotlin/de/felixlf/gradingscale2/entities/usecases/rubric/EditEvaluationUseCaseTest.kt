package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeClassRoster
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.FakeSchoolClassDao
import de.felixlf.gradingscale2.entities.repositories.FakeStudentDao
import de.felixlf.gradingscale2.entities.repositories.FakeTransitionalEvaluationClassDao
import de.felixlf.gradingscale2.entities.repositories.GatedSchoolClassDao
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.StudentRepositoryImpl
import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The transitional bridge (#22 deletes it): every old edit becomes exactly one class-level DAO write. Fixture: distractor
 * class "Other" (Anna) with e0, then class 9b (Anna, Jonas) with e1 and its sibling e2.
 */
class EditEvaluationUseCaseTest {

    private val state = FakeRubricStateHolder()
    private var generatedIds = 0
    private var readHangs = false
    private var writeDelayMillis = 0L

    /** Real repository over the fake DAOs, with a read that can hang and a write that can be slow. */
    private val delegate = EvaluationRepositoryImpl(FakeEvaluationDao(state), FakeTransitionalEvaluationClassDao(state))
    private val repository = object : EvaluationRepository by delegate {
        override fun getEvaluationById(id: String): Flow<Evaluation?> =
            if (readHangs) flow { awaitCancellation() } else delegate.getEvaluationById(id)

        override suspend fun removeRosterStudent(evaluationId: String, studentId: String): Option<Unit> {
            delay(writeDelayMillis)
            return delegate.removeRosterStudent(evaluationId, studentId)
        }
    }
    private val classDao = GatedSchoolClassDao(FakeSchoolClassDao(state))
    private val classRepository = SchoolClassRepositoryImpl(classDao)
    private val sut = EditEvaluationUseCaseImpl(
        evaluationRepository = repository,
        studentRepository = StudentRepositoryImpl(FakeStudentDao(state)),
        schoolClassRepository = classRepository,
        idGenerator = RubricIdGenerator { "gen-${++generatedIds}" },
    )

    private val rubric = Rubric("r1", "Oral exam", gradeScaleId = "de", criteria = persistentListOf(Criterion("c1", "Speaking", 1.0)))
    private val anna = Student("s1", "Anna Becker")
    private val jonas = Student("s2", "Jonas Weber")
    private val dana = Student("s3", "Dana Ungraded")

    private fun grade(evaluationId: String, studentId: String) =
        CriterionGrade(evaluationId = evaluationId, studentId = studentId, criterionId = "c1", levelKey = "de-1")

    private fun evaluation(id: String, classId: String, vararg roster: RosterStudent) =
        Evaluation(id = id, rubricId = "r1", name = "Spanish oral exam", classId = classId, students = persistentListOf(*roster))

    private fun seed() {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(rubric),
            students = persistentListOf(anna, jonas, dana),
            classes = persistentListOf(
                SchoolClass("class-0", "Other", studentIds = persistentListOf("s1")),
                SchoolClass("class-9b", "9b", studentIds = persistentListOf("s1", "s2")),
            ),
            evaluations = persistentListOf(
                evaluation("e0", "class-0", RosterStudent(anna)),
                evaluation("e1", "class-9b", RosterStudent(anna), RosterStudent(jonas)),
                evaluation("e2", "class-9b", RosterStudent(anna), RosterStudent(jonas)),
            ),
            grades = persistentListOf(grade("e0", "s1"), grade("e1", "s1"), grade("e1", "s2"), grade("e2", "s1")),
        )
    }

    private fun stored(id: String): Evaluation {
        val snapshot = state.snapshot.value
        return FakeClassRoster.join(snapshot, snapshot.evaluations.single { it.id == id })
    }

    private fun rosterIds(id: String) = stored(id).students.map { it.student.id }

    private fun members(classId: String) = state.snapshot.value.classes.single { it.id == classId }.studentIds

    @Test
    fun add_students_is_one_class_write_reaching_every_evaluation_of_the_class() = runTest {
        seed()
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.AddStudents(persistentListOf("Lena Hoffmann", "Paul Schneider"))))

        assertEquals(listOf("upsertClass"), state.writes)
        assertEquals(listOf("s1", "s2", "gen-1", "gen-2"), rosterIds("e1"))
        assertEquals(listOf("s1", "s2", "gen-1", "gen-2"), rosterIds("e2"))
        assertEquals(listOf("s1"), rosterIds("e0"))
        assertEquals(Student("gen-2", "Paul Schneider"), stored("e2").students[3].student)
        assertEquals(2, generatedIds)
    }

    @Test
    fun rename_student_is_one_student_write_shown_everywhere() = runTest {
        seed()
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RenameStudent("s1", " Anna B. ")))

        assertEquals(listOf("upsertStudents"), state.writes)
        assertEquals("Anna B.", stored("e1").students[0].student.name)
        assertEquals("Anna B.", stored("e0").students[0].student.name)
    }

    @Test
    fun rename_is_one_details_write_renaming_the_shared_class() = runTest {
        seed()
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.Rename(" Spanish oral exam II ", " 9c ")))

        assertEquals(listOf("updateDetails"), state.writes)
        assertEquals("Spanish oral exam II", stored("e1").name)
        assertEquals("9c", stored("e1").className)
        assertEquals("9c", stored("e2").className)
        assertEquals("Spanish oral exam", stored("e2").name)
        assertEquals("Other", stored("e0").className)
    }

    @Test
    fun remove_member_deletes_only_this_evaluations_grades_and_leaves_the_class() = runTest {
        seed()
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RemoveStudent("s1")))

        assertEquals(listOf("removeRosterStudent"), state.writes)
        assertEquals(listOf("s2"), rosterIds("e1"))
        assertEquals(listOf(grade("e0", "s1"), grade("e1", "s2"), grade("e2", "s1")), state.snapshot.value.grades)
        assertEquals(listOf(RosterStudent(anna, leftClass = true), RosterStudent(jonas)), stored("e2").students)
        assertEquals(listOf("s2"), members("class-9b"))
        assertEquals(listOf("s1"), rosterIds("e0"))
    }

    @Test
    fun remove_leaver_without_grades_drops_the_row() = runTest {
        seed()
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RemoveStudent("s1")))
        state.snapshot.value = state.snapshot.value.copy(grades = persistentListOf(grade("e0", "s1")))
        assertEquals(RosterStudent(anna, leftClass = true), stored("e2").students[0])

        assertEquals(Some(Unit), sut("e2", EvaluationEdit.RemoveStudent("s1")))

        assertEquals(listOf("s2"), rosterIds("e2"))
        assertEquals(listOf("s2"), members("class-9b"))
    }

    @Test
    fun restore_student_re_adds_them_to_the_class_and_every_evaluation_of_it() = runTest {
        seed()
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RestoreStudent(dana, index = 0)))

        assertEquals(listOf("upsertClass"), state.writes)
        assertEquals(listOf("s1", "s2", "s3"), members("class-9b"))
        assertEquals(listOf("s1", "s2", "s3"), rosterIds("e1"))
        assertEquals(listOf("s1", "s2", "s3"), rosterIds("e2"))
    }

    @Test
    fun unchanged_edits_write_nothing() = runTest {
        seed()
        val before = state.snapshot.value
        state.shouldFail = true // a write would fail: Some proves none was attempted
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RenameStudent("gone", "X")))
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RenameStudent("s1", " Anna Becker ")))
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.AddStudents(persistentListOf())))
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.Rename(" Spanish oral exam ", "9b")))
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RemoveStudent("gone")))
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RestoreStudent(anna, index = 0)))

        assertTrue(state.writes.isEmpty())
        assertSame(before, state.snapshot.value)
        assertEquals(0, generatedIds)
    }

    @Test
    fun none_when_missing_or_the_write_fails_with_nothing_applied() = runTest {
        seed()
        assertEquals(None, sut("missing", EvaluationEdit.Rename("A", "B")))

        state.shouldFail = true
        val before = state.snapshot.value
        assertEquals(None, sut("e1", EvaluationEdit.RemoveStudent("s2")))
        assertEquals(None, sut("e1", EvaluationEdit.AddStudents(persistentListOf("Lena"))))
        assertEquals(None, sut("e1", EvaluationEdit.Rename("A", "B")))
        assertSame(before, state.snapshot.value)
    }

    @Test
    fun read_that_never_answers_is_None_after_the_read_limit() = runTest {
        seed()
        readHangs = true
        val result = async { sut("e1", EvaluationEdit.RemoveStudent("s2")) }
        advanceTimeBy(EditEvaluationUseCase.READ_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(result.isCompleted)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(None, result.await())
        assertEquals(listOf("s1", "s2"), rosterIds("e1"))
    }

    @Test
    fun slow_write_past_the_read_limit_is_still_Some() = runTest {
        seed()
        writeDelayMillis = EditEvaluationUseCase.READ_TIMEOUT_MILLIS * 2
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RemoveStudent("s2")))
        assertEquals(listOf("s1"), rosterIds("e1"))
        assertEquals(EditEvaluationUseCase.READ_TIMEOUT_MILLIS * 2, testScheduler.currentTime)
    }

    @Test
    fun add_students_and_a_concurrent_class_rename_both_survive() = runTest {
        seed()
        classDao.holdNextWrite()

        val add = async { sut("e1", EvaluationEdit.AddStudents(persistentListOf("Lena Hoffmann"))) }
        runCurrent()
        val rename = async { classRepository.updateClass("class-9b", emptyList()) { it.copy(name = "9c") } }
        runCurrent()
        assertFalse(rename.isCompleted)
        assertTrue(state.writes.isEmpty(), "the add is held inside its write, the rename waits for the class lock")

        classDao.release()

        assertEquals(Some(Unit), add.await())
        assertTrue(rename.await().isSome())
        assertEquals(listOf("s1", "s2", "gen-1"), members("class-9b"))
        assertEquals("9c", state.snapshot.value.classes.single { it.id == "class-9b" }.name)
        assertEquals(listOf("s1", "s2", "gen-1"), rosterIds("e2"))
        assertEquals(listOf("upsertClass", "upsertClass"), state.writes)
    }
}

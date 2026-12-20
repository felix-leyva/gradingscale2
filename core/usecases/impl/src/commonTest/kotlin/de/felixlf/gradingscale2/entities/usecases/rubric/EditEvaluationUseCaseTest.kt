package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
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

class EditEvaluationUseCaseTest {

    private val state = FakeRubricStateHolder()
    private var generatedIds = 0
    private var readHangs = false
    private var writeDelayMillis = 0L

    /** Real repository over the fake DAO, with a read that can hang and a write that can be slow. */
    private val delegate = EvaluationRepositoryImpl(FakeEvaluationDao(state))
    private val repository = object : EvaluationRepository by delegate {
        override fun getEvaluationById(id: String): Flow<Evaluation?> =
            if (readHangs) flow { awaitCancellation() } else delegate.getEvaluationById(id)

        override suspend fun upsertEvaluation(evaluation: Evaluation): Option<String> {
            delay(writeDelayMillis)
            return delegate.upsertEvaluation(evaluation)
        }
    }
    private val sut = EditEvaluationUseCaseImpl(
        evaluationRepository = repository,
        idGenerator = RubricIdGenerator { "gen-${++generatedIds}" },
    )

    private val rubric = Rubric("r1", "Oral exam", gradeScaleId = "de", criteria = persistentListOf(Criterion("c1", "Speaking", 1.0)))
    private val anna = Student("s1", "Anna Becker")
    private val jonas = Student("s2", "Jonas Weber")
    private val distractor = Evaluation(id = "e0", rubricId = "r1", name = "Other class", students = persistentListOf(anna))
    private val evaluation = Evaluation(id = "e1", rubricId = "r1", name = "Spanish oral exam", groupName = "9b", students = persistentListOf(anna, jonas))

    private fun grade(evaluationId: String, studentId: String) =
        CriterionGrade(evaluationId = evaluationId, studentId = studentId, criterionId = "c1", levelKey = "de-1")

    private fun seed() {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(rubric),
            evaluations = persistentListOf(distractor, evaluation),
            grades = persistentListOf(grade("e0", "s1"), grade("e1", "s1"), grade("e1", "s2")),
        )
    }

    private fun stored(id: String = "e1") = state.snapshot.value.evaluations.single { it.id == id }

    @Test
    fun editEvaluation_writesTheStoredEvaluation() = runTest {
        seed()
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.AddStudents(persistentListOf("Lena Hoffmann", "Paul Schneider"))))
        assertEquals(listOf(anna, jonas, Student("gen-1", "Lena Hoffmann"), Student("gen-2", "Paul Schneider")), stored().students)
        assertEquals(distractor, stored("e0"))

        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RenameStudent("gen-1", " Lena Hoffmann-Weber ")))
        assertEquals(Student("gen-1", "Lena Hoffmann-Weber"), stored().students[2])

        assertEquals(Some(Unit), sut("e1", EvaluationEdit.Rename(" Spanish oral exam II ", " 9c ")))
        assertEquals("Spanish oral exam II", stored().name)
        assertEquals("9c", stored().groupName)

        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RemoveStudent("s1")))
        assertEquals(listOf("s2", "gen-1", "gen-2"), stored().students.map { it.id })
        assertEquals(listOf(grade("e0", "s1"), grade("e1", "s2")), state.snapshot.value.grades)

        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RestoreStudent(anna, 0)))
        assertEquals(listOf("s1", "s2", "gen-1", "gen-2"), stored().students.map { it.id })
        assertEquals(2, generatedIds)
    }

    @Test
    fun editEvaluation_unchangedEdit_writesNothing() = runTest {
        seed()
        val before = state.snapshot.value
        state.shouldFail = true // a write would fail: Some proves none was attempted
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RenameStudent("gone", "X")))
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.AddStudents(persistentListOf())))
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.Rename("Spanish oral exam", "9b")))
        assertSame(before, state.snapshot.value)
        assertEquals(0, generatedIds)
    }

    @Test
    fun editEvaluation_none_whenMissingOrWriteFails() = runTest {
        seed()
        assertEquals(None, sut("missing", EvaluationEdit.Rename("A", "B")))

        state.shouldFail = true
        assertEquals(None, sut("e1", EvaluationEdit.RemoveStudent("s2")))
        assertEquals(listOf(anna, jonas), stored().students)
    }

    @Test
    fun editEvaluation_readThatNeverAnswers_isNoneAfterTheReadLimit() = runTest {
        seed()
        readHangs = true
        val result = async { sut("e1", EvaluationEdit.RemoveStudent("s2")) }
        advanceTimeBy(EditEvaluationUseCase.READ_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertFalse(result.isCompleted)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(None, result.await())
        assertEquals(listOf(anna, jonas), stored().students)
    }

    @Test
    fun editEvaluation_slowWritePastTheReadLimit_isStillSome() = runTest {
        seed()
        writeDelayMillis = EditEvaluationUseCase.READ_TIMEOUT_MILLIS * 2
        assertEquals(Some(Unit), sut("e1", EvaluationEdit.RemoveStudent("s2")))
        assertEquals(listOf(anna), stored().students)
        assertEquals(EditEvaluationUseCase.READ_TIMEOUT_MILLIS * 2, testScheduler.currentTime)
    }
}

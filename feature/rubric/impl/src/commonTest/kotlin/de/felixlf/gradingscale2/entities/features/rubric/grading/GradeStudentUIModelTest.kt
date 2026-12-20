package de.felixlf.gradingscale2.entities.features.rubric.grading

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GradeStudentUIModelTest {
    private val stored = MutableStateFlow<Evaluation?>(evaluation)
    private var subscriptions = 0

    private fun TestScope.createSut() = GradeStudentUIModelImpl(
        scope = backgroundScope,
        getEvaluation = { id ->
            subscriptions++
            if (id == evaluation.id) stored else flowOf(null)
        },
    )

    @Test
    fun grading_showsEvaluationAndTheRequestedStudent() = runTest {
        val sut = createSut()
        sut.uiState.test {
            assertEquals(GradeStudentUIState.Loading, awaitItem())
            // Anna, Jonas are distractors before Lena.
            sut.sendCommand(GradeStudentCommand.Load(evaluation.id, "s3"))
            val loaded = awaitItem()
            assertEquals(GradeStudentUIState(isLoading = false, evaluationName = "Spanish oral exam", studentName = "Lena Hoffmann"), loaded)
            assertFalse(loaded.isEvaluationNameMissing)

            stored.value = evaluation.copy(name = " ")
            assertTrue(awaitItem().isEvaluationNameMissing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun grading_unknownStudent_orNoStudents_hasNoStudentName() = runTest {
        val sut = createSut()
        backgroundScope.launch { sut.uiState.collect {} }
        sut.sendCommand(GradeStudentCommand.Load(evaluation.id, "gone"))
        runCurrent()
        assertNull(sut.uiState.value.studentName)
        assertFalse(sut.uiState.value.isMissing)

        sut.sendCommand(GradeStudentCommand.Load(evaluation.id, "s1"))
        runCurrent()
        assertEquals("Anna Becker", sut.uiState.value.studentName)
        stored.value = evaluation.copy(students = persistentListOf())
        runCurrent()
        assertNull(sut.uiState.value.studentName)
    }

    @Test
    fun grading_deletedEvaluation_isMissing() = runTest {
        val sut = createSut()
        backgroundScope.launch { sut.uiState.collect {} }
        sut.sendCommand(GradeStudentCommand.Load(evaluation.id, "s1"))
        runCurrent()
        stored.value = null
        runCurrent()
        assertTrue(sut.uiState.value.isMissing)
        assertFalse(sut.uiState.value.isLoading)
        assertNull(sut.uiState.value.studentName)
    }

    @Test
    fun grading_repeatedLoadWithSameIds_doesNotResubscribe() = runTest {
        val sut = createSut()
        backgroundScope.launch { sut.uiState.collect {} }
        sut.sendCommand(GradeStudentCommand.Load(evaluation.id, "s1"))
        runCurrent()
        sut.sendCommand(GradeStudentCommand.Load(evaluation.id, "s1"))
        runCurrent()
        assertEquals(1, subscriptions)
    }
}

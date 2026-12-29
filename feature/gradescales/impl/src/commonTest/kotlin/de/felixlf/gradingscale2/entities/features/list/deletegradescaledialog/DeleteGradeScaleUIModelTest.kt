package de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUsingScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricsUsingScale
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteGradeScaleUIModelTest {
    private val none = RubricsUsingScale(persistentListOf(), persistentListOf())
    private val oralExam = RubricsUsingScale(persistentListOf("Oral exam"), persistentListOf())

    private fun TestScope.createSut(answers: GetRubricsUsingScaleUseCase) =
        DeleteGradeScaleUIModel(scope = backgroundScope, getRubricsUsingScale = answers)

    @Test
    fun names_ofTheRubricsOnThisScale() = runTest {
        val sut = createSut { id -> flowOf(if (id == "scale-2") oralExam else none) }
        sut.uiState.test {
            assertEquals(DeleteGradeScaleUIState.Loading, awaitItem())
            sut.sendCommand(DeleteGradeScaleCommand.Load("scale-2"))
            assertEquals(DeleteGradeScaleUIState.Known(oralExam), awaitItem())
        }
    }

    @Test
    fun aSlowRead_waits_thenCannotTell_andALateAnswerStillCounts() = runTest {
        val answers = MutableSharedFlow<RubricsUsingScale>()
        val sut = createSut { answers }
        sut.sendCommand(DeleteGradeScaleCommand.Load("scale-1"))
        sut.uiState.test {
            assertEquals(DeleteGradeScaleUIState.Loading, awaitItem())
            assertEquals(DeleteGradeScaleUIState.CannotTell, awaitItem())
            assertEquals(DeleteGradeScaleUIModel.READ_TIMEOUT_MILLIS, currentTime)
            answers.emit(oralExam)
            assertEquals(DeleteGradeScaleUIState.Known(oralExam), awaitItem())
        }
    }

    @Test
    fun anAnswerInTime_isNotReplacedByTheTimeout() = runTest {
        val sut = createSut { flowOf(none).onStart { delay(DeleteGradeScaleUIModel.READ_TIMEOUT_MILLIS - 1) } }
        sut.sendCommand(DeleteGradeScaleCommand.Load("scale-1"))
        sut.uiState.test {
            assertEquals(DeleteGradeScaleUIState.Loading, awaitItem())
            assertEquals(DeleteGradeScaleUIState.Known(none), awaitItem())
            delay(DeleteGradeScaleUIModel.READ_TIMEOUT_MILLIS * 2)
            expectNoEvents()
        }
    }

    @Test
    fun aFailedRead_cannotTell() = runTest {
        val failing: Flow<RubricsUsingScale> = flow { error("broken database") }
        val sut = createSut { failing }
        sut.sendCommand(DeleteGradeScaleCommand.Load("scale-1"))
        sut.uiState.test {
            assertEquals(DeleteGradeScaleUIState.Loading, awaitItem())
            assertEquals(DeleteGradeScaleUIState.CannotTell, awaitItem())
        }
    }

    @Test
    fun hidesResults_forEitherKindOfRubric() {
        assertFalse(DeleteGradeScaleUIState.Known(none).hidesResults)
        assertTrue(DeleteGradeScaleUIState.Known(oralExam).hidesResults)
        assertTrue(DeleteGradeScaleUIState.Known(RubricsUsingScale(persistentListOf(), persistentListOf("Essay"))).hidesResults)
    }
}

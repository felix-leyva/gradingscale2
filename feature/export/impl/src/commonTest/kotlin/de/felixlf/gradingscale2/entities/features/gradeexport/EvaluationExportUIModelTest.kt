package de.felixlf.gradingscale2.entities.features.gradeexport

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.rounding
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.student
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.texts
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EvaluationExportUIModelTest {
    private val run = ExportTestRun()
    private val grades = evaluation("e", student("Ana", percentage = 0.5, grade = "4"), name = "Oral: 1")
    private val save = EvaluationExportCommand.Save(texts)
    private val copy = EvaluationExportCommand.Copy(texts, decimalSeparator = '.')

    private fun TestScope.loaded(): EvaluationExportUIModel {
        run.stored = listOf(evaluation("other"), grades).right()
        return run.evaluationUIModel(backgroundScope).also { it.send(this, EvaluationExportCommand.Load("e")) }
    }

    private fun EvaluationExportUIModel.send(scope: TestScope, command: EvaluationExportCommand) {
        sendCommand(command)
        scope.runCurrent()
    }

    private fun EvaluationExportUIModel.isAskedToClose() = events.tryReceive().getOrNull() == ExportWindowEvent.Close

    @Test
    fun nothing_can_be_taken_along_before_the_grades_are_read() = runTest {
        val gate = CompletableDeferred<Unit>().also { run.readGate = it }
        val sut = loaded()
        assertFalse(sut.uiState.value.canDeliver)
        sut.send(this, save)
        sut.send(this, copy)

        gate.complete(Unit)
        runCurrent()

        assertEquals(EvaluationExportUIState(grades = grades), sut.uiState.value)
        assertTrue(sut.uiState.value.canDeliver)
        assertEquals(0, run.savedFiles.size + run.copies.size)
    }

    @Test
    fun the_grades_are_read_once() = runTest {
        val gate = CompletableDeferred<Unit>().also { run.readGate = it }
        val sut = loaded()
        sut.send(this, EvaluationExportCommand.Load("e"))
        gate.complete(Unit)
        runCurrent()
        sut.send(this, EvaluationExportCommand.Load("e"))

        assertEquals(listOf(listOf("e")), run.reads)
    }

    @Test
    fun a_failed_read_can_be_tried_again() = runTest {
        run.stored = DataExportError.ReadFailed.left()
        val sut = run.evaluationUIModel(backgroundScope)
        sut.send(this, EvaluationExportCommand.Load("e"))
        assertEquals(EvaluationExportUIState(hasReadFailed = true), sut.uiState.value)

        run.stored = listOf(grades).right()
        sut.send(this, EvaluationExportCommand.Load("e"))

        assertEquals(EvaluationExportUIState(grades = grades), sut.uiState.value)
    }

    @Test
    fun an_evaluation_which_is_gone_counts_as_not_read() = runTest {
        val sut = run.evaluationUIModel(backgroundScope)

        sut.send(this, EvaluationExportCommand.Load("gone"))

        assertTrue(sut.uiState.value.hasReadFailed)
    }

    @Test
    fun the_file_is_what_the_preview_shows() = runTest {
        val sut = loaded()
        sut.send(this, save)
        sut.send(this, EvaluationExportCommand.ToggleCriteria)
        sut.send(this, save)

        assertEquals(listOf("Oral- 1 9b.xlsx", "Oral- 1 9b.xlsx"), run.savedFiles.map { it.name })
        assertEquals(
            listOf("book [[Name, All, Prozent, Note], [Ana, , #50, ~4]]", "book [[Name, Prozent, Note], [Ana, #50, ~4]]"),
            run.savedFiles.map { it.content.decodeToString() },
        )
    }

    @Test
    fun decimals_chosen_while_the_window_is_open_change_the_preview_and_then_the_file() = runTest {
        val grades = evaluation("e", student("Ana", percentage = 0.8766, grade = "2"))
        run.stored = listOf(grades).right()
        val sut = run.evaluationUIModel(backgroundScope)
        sut.send(this, EvaluationExportCommand.Load("e"))
        assertEquals(EvaluationExportUIState(grades = grades), sut.uiState.value)

        run.roundings.value = rounding(ShownDecimals.Whole)
        runCurrent()
        assertEquals(EvaluationExportUIState(grades = grades, rounding = rounding(ShownDecimals.Whole)), sut.uiState.value)
        sut.send(this, save)
        sut.send(this, copy)

        assertEquals(listOf("book [[Name, All, Prozent, Note], [Ana, , #88, ~2]]"), run.savedFiles.map { it.content.decodeToString() })
        assertTrue(run.copies.single().all { "[Ana, , #88, ~2]" in it })
    }

    @Test
    fun a_success_closes_the_window_once() = runTest {
        val sut = loaded()

        sut.send(this, save)
        assertTrue(sut.isAskedToClose())
        assertFalse(sut.isAskedToClose())
        sut.send(this, copy)
        assertTrue(sut.isAskedToClose())
        assertFalse(sut.isAskedToClose())
    }

    @Test
    fun while_a_dialog_is_open_further_taps_do_nothing() = runTest {
        val gate = CompletableDeferred<Unit>().also { run.saveGate = it }
        val sut = loaded()
        sut.send(this, save)
        assertTrue(sut.uiState.value.isBusy)
        assertFalse(sut.uiState.value.canDeliver)

        sut.send(this, save)
        sut.send(this, copy)
        gate.complete(Unit)
        runCurrent()

        assertEquals(1, run.savedFiles.size)
        assertEquals(0, run.copies.size)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun a_cancelled_dialog_leaves_the_window_as_it_was() = runTest {
        run.saveResult = ExportSaveResult.Stopped(ExportSaveStop.Cancelled)
        val sut = loaded()
        val before = sut.uiState.value

        sut.send(this, save)

        assertEquals(before, sut.uiState.value)
        assertFalse(sut.isAskedToClose())
    }

    @Test
    fun an_error_stays_until_the_next_try() = runTest {
        val stopped = ExportSaveResult.Stopped(ExportSaveStop.NoSpace)
        run.saveResult = stopped
        run.canCopy = false
        val sut = loaded()

        sut.send(this, save)
        assertEquals(TableExportError.NotSaved(stopped), sut.uiState.value.error)
        sut.send(this, copy)
        assertEquals(TableExportError.NotCopied, sut.uiState.value.error)
        assertFalse(sut.isAskedToClose())

        run.saveResult = ExportSaveResult.Saved(SavedPlace.Chosen)
        sut.send(this, save)
        assertEquals(null, sut.uiState.value.error)
        assertTrue(sut.isAskedToClose())
    }

    @Test
    fun a_printed_state_quotes_no_pupil() = runTest {
        assertFalse("Ana" in loaded().uiState.value.toString())
    }
}

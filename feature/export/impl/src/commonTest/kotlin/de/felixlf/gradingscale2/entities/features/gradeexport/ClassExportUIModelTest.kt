package de.felixlf.gradingscale2.entities.features.gradeexport

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.rounding
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.student
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.texts
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import de.felixlf.gradingscale2.entities.usecases.classes.ClassEvaluation
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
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
class ClassExportUIModelTest {
    private val run = ExportTestRun()
    private val save = ClassExportCommand.Save(texts)

    private fun details(vararg ids: String) = ClassDetails(
        schoolClass = SchoolClass(id = "c", name = "9b"),
        members = persistentListOf(),
        evaluations = ids.map { id ->
            val stored = Evaluation(id = id, rubricId = "r", name = "Name of $id", classId = "c", className = "9b")
            ClassEvaluation(stored, rubricName = "Oral", completedCount = 4, rosterCount = 6)
        }.toImmutableList(),
    )

    private fun TestScope.loaded(vararg ids: String = arrayOf("e1", "e2", "e3")): ClassExportUIModel {
        run.stored = ids.map { evaluation(it, student("Ana")) }.right()
        run.classDetails.tryEmit(details(*ids))
        return run.classUIModel(backgroundScope).also { it.send(this, ClassExportCommand.Load("c")) }
    }

    private fun ClassExportUIModel.send(scope: TestScope, vararg commands: ClassExportCommand) = commands.forEach {
        sendCommand(it)
        scope.runCurrent()
    }

    private fun ClassExportUIModel.selected() = uiState.value.evaluations.filter { it.isSelected }.map { it.evaluationId }

    private fun ClassExportUIModel.isAskedToClose() = events.tryReceive().getOrNull() == ExportWindowEvent.Close

    @Test
    fun every_evaluation_starts_ticked() = runTest {
        val state = loaded().uiState.value

        assertEquals("9b", state.className)
        assertEquals(3, state.selectedCount)
        assertEquals(
            ClassExportItem("e1", "Name of e1", "Oral", doneCount = 4, studentCount = 6, isSelected = true),
            state.evaluations.first(),
        )
        assertFalse(state.isLoading)
        assertTrue(state.canContinue)
    }

    @Test
    fun without_a_tick_there_is_no_way_on() = runTest {
        val sut = loaded()

        sut.send(this, ClassExportCommand.DeselectAll, ClassExportCommand.Continue)

        assertEquals(0, sut.uiState.value.selectedCount)
        assertFalse(sut.uiState.value.canContinue)
        assertEquals(ClassExportStep.ChooseEvaluations, sut.uiState.value.step)
        assertEquals(emptyList(), run.reads)

        sut.send(this, ClassExportCommand.SelectAll)
        assertEquals(listOf("e1", "e2", "e3"), sut.selected())
    }

    @Test
    fun a_change_of_the_class_keeps_the_choice_and_ticks_what_is_new() = runTest {
        val sut = loaded()
        sut.send(this, ClassExportCommand.Toggle("e2"))

        run.classDetails.tryEmit(details("e1", "e2", "e4"))
        runCurrent()

        assertEquals(listOf("e1", "e4"), sut.selected())
        sut.send(this, ClassExportCommand.Toggle("e2"))
        assertEquals(listOf("e1", "e2", "e4"), sut.selected())
    }

    @Test
    fun only_the_ticked_evaluations_are_read_and_saved() = runTest {
        val sut = loaded()

        sut.send(this, ClassExportCommand.Toggle("e1"), ClassExportCommand.Continue, save)

        assertEquals(listOf(listOf("e2", "e3")), run.reads)
        assertEquals("9b Noten.xlsx", run.savedFiles.single().name)
        assertEquals(
            "book [[Name, Name of e2, Name of e2 Prozent, Name of e3, Name of e3 Prozent], [Ana, , , , ]]",
            run.savedFiles.single().content.decodeToString(),
        )
        assertTrue(sut.isAskedToClose())
        assertFalse(sut.isAskedToClose())
    }

    @Test
    fun the_decimals_are_those_chosen_when_it_is_saved_or_copied() = runTest {
        val sut = loaded("e1")
        run.stored = listOf(evaluation("e1", student("Ana", percentage = 0.8766, grade = "2"))).right()
        sut.send(this, ClassExportCommand.Continue)

        run.roundings.value = rounding(ShownDecimals.Whole)
        sut.send(this, save)
        run.roundings.value = rounding(ShownDecimals.One)
        sut.send(this, ClassExportCommand.Copy(texts, '.'))

        assertTrue("[Ana, ~2, #88]" in run.savedFiles.single().content.decodeToString())
        assertTrue(run.copies.single().all { "[Ana, ~2, #87.7]" in it })
    }

    @Test
    fun back_keeps_the_ticks_and_the_next_visit_reads_again() = runTest {
        val sut = loaded()
        sut.send(this, ClassExportCommand.Toggle("e3"), ClassExportCommand.Continue, ClassExportCommand.Back)

        assertEquals(ClassExportStep.ChooseEvaluations, sut.uiState.value.step)
        assertEquals(listOf("e1", "e2"), sut.selected())

        sut.send(this, ClassExportCommand.Toggle("e2"), ClassExportCommand.Continue)
        assertEquals(listOf(listOf("e1", "e2"), listOf("e1")), run.reads)
    }

    @Test
    fun a_read_left_behind_with_back_does_not_reach_the_next_visit() = runTest {
        val gate = CompletableDeferred<Unit>().also { run.readGate = it }
        val sut = loaded()
        sut.send(this, ClassExportCommand.Continue)
        assertFalse(sut.uiState.value.canDeliver)
        sut.send(this, save)
        assertEquals(0, run.savedFiles.size)

        sut.send(this, ClassExportCommand.Back)
        gate.complete(Unit)
        runCurrent()

        assertEquals(ClassExportStep.ChooseEvaluations, sut.uiState.value.step)
        assertFalse(sut.uiState.value.hasGrades)
    }

    @Test
    fun a_failed_read_can_be_tried_again() = runTest {
        val sut = loaded()
        val stored = run.stored
        run.stored = DataExportError.ReadFailed.left()
        sut.send(this, ClassExportCommand.Continue)
        assertTrue(sut.uiState.value.hasReadFailed)
        assertFalse(sut.uiState.value.canDeliver)

        run.stored = stored
        sut.send(this, ClassExportCommand.Continue)

        assertFalse(sut.uiState.value.hasReadFailed)
        assertTrue(sut.uiState.value.canDeliver)
    }

    @Test
    fun while_a_dialog_is_open_neither_a_second_tap_nor_back_does_anything() = runTest {
        val gate = CompletableDeferred<Unit>().also { run.saveGate = it }
        val sut = loaded()
        sut.send(this, ClassExportCommand.Continue, save, save, ClassExportCommand.Copy(texts, '.'), ClassExportCommand.Back)

        assertEquals(ClassExportStep.Deliver, sut.uiState.value.step)
        gate.complete(Unit)
        runCurrent()

        assertEquals(1, run.savedFiles.size)
        assertEquals(0, run.copies.size)
    }

    @Test
    fun cancel_and_failure_keep_the_window_open_and_only_the_failure_is_told() = runTest {
        val sut = loaded()
        run.saveResult = ExportSaveResult.Stopped(ExportSaveStop.Cancelled)
        sut.send(this, ClassExportCommand.Continue, save)
        assertEquals(null, sut.uiState.value.error)

        val stopped = ExportSaveResult.Stopped(ExportSaveStop.NoPermission)
        run.saveResult = stopped
        sut.send(this, save)
        assertEquals(TableExportError.NotSaved(stopped), sut.uiState.value.error)
        assertFalse(sut.isAskedToClose())

        sut.send(this, ClassExportCommand.Back)
        assertEquals(null, sut.uiState.value.error)
    }

    @Test
    fun a_class_which_is_deleted_meanwhile_closes_the_window() = runTest {
        val sut = loaded()

        run.classDetails.tryEmit(null)
        runCurrent()

        assertTrue(sut.isAskedToClose())
    }

    @Test
    fun a_class_without_evaluations_cannot_go_on() = runTest {
        assertFalse(loaded(*emptyArray<String>()).uiState.value.canContinue)
    }
}

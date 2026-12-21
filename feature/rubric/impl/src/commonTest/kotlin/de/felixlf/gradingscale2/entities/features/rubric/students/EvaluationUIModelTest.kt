package de.felixlf.gradingscale2.entities.features.rubric.students

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_failed
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_deleted_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_save_failed
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_removed_snackbar
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.EVALUATION_ID
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.anna
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.classGrades
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.grade
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.jonas
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.lena
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.paul
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.results
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.rosterOf
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EvaluationUIModelTest {
    private val db = MutableStateFlow<Evaluation?>(evaluation)
    private val shownResults = MutableStateFlow<EvaluationResults?>(results())

    /** What a fresh read (StudentRemoval's re-check) returns; the first results call is the uiState subscription. */
    private var freshRead: suspend () -> EvaluationResults? = { shownResults.value }
    private var resultsCalls = 0

    private val edits = mutableListOf<EvaluationEdit>()
    private val editResults = ArrayDeque<Option<Unit>>()
    private val editGates = ArrayDeque<CompletableDeferred<Unit>>()
    private var editDelayMillis = 0L
    private var deleteGate: CompletableDeferred<Unit>? = null
    private var deleteResult: Option<Unit> = Some(Unit)
    private val snackbars = mutableListOf<StringResource>()
    private val snackbarActions = mutableListOf<StringResource?>()
    private var snackbarResult = ShowSnackbarUseCase.SnackbarResult.Dismissed
    private var snackbarGate: CompletableDeferred<Unit>? = null
    private val events = mutableListOf<EvaluationUIEvent>()

    /** Ordered trace of writes, snackbars and events, so "snackbar before Deleted" is asserted on one timeline. */
    private val log = mutableListOf<String>()
    private var generated = 0

    private fun TestScope.createSut(evaluationId: String = EVALUATION_ID): EvaluationUIModelImpl {
        val sut = EvaluationUIModelImpl(
            scope = backgroundScope,
            getEvaluation = { id -> if (id == EVALUATION_ID) db else flowOf(null) },
            getEvaluationResults = { id ->
                resultsCalls++
                when {
                    id != EVALUATION_ID -> flowOf(null)
                    resultsCalls == 1 -> shownResults
                    else -> flow { emit(freshRead()) }
                }
            },
            editEvaluation = { _, edit ->
                editGates.removeFirstOrNull()?.await()
                delay(editDelayMillis)
                edits += edit
                log += "edit:${edit::class.simpleName}"
                val result = editResults.removeFirstOrNull() ?: Some(Unit)
                if (result.isSome()) db.value?.let { stored -> db.value = FakeEvaluationEdits.apply(stored, edit) { "gen-${++generated}" } }
                result
            },
            deleteEvaluation = { _ ->
                deleteGate?.await()
                log += "delete"
                if (deleteResult.isSome()) db.value = null
                deleteResult
            },
            showSnackbar = { message, action, _ ->
                snackbars += message
                snackbarActions += action
                log += "snackbar:${message.key}"
                snackbarGate?.await()
                snackbarResult
            },
        )
        backgroundScope.launch { sut.uiState.collect {} }
        backgroundScope.launch {
            sut.eventFlow().collect {
                events += it
                log += "event:${it::class.simpleName}"
            }
        }
        sut.sendCommand(EvaluationCommand.Load(evaluationId))
        runCurrent()
        return sut
    }

    @Test
    fun load_showsStudentsWithStatusesInOrder() = runTest {
        val sut = createSut()
        val state = sut.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isMissing)
        assertEquals("Spanish oral exam", state.name)
        assertEquals("9b", state.groupName)
        assertEquals(listOf("s1", "s2", "s3", "s4"), state.students.map { it.studentId })
        assertEquals(2, state.doneCount)
    }

    @Test
    fun load_missingEvaluation_isMissing_andIgnoresCommands() = runTest {
        val sut = createSut(evaluationId = "gone")
        assertTrue(sut.uiState.value.isMissing)
        assertFalse(sut.uiState.value.isLoading)

        sut.sendCommand(EvaluationCommand.AddStudents("Mia Koch"))
        sut.sendCommand(EvaluationCommand.RemoveStudent("s1", confirmed = true))
        sut.sendCommand(EvaluationCommand.Delete)
        runCurrent()
        assertTrue(edits.isEmpty())
        assertTrue(log.isEmpty())
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun updateDetailsAndRenameStudent_passEditsAndReportFailure() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.UpdateDetails(" Spanish oral exam ", "9b"))
        sut.sendCommand(EvaluationCommand.RenameStudent("s2", "Jonas"))
        runCurrent()
        assertEquals(
            listOf<EvaluationEdit>(EvaluationEdit.Rename(" Spanish oral exam ", "9b"), EvaluationEdit.RenameStudent("s2", "Jonas")),
            edits,
        )
        assertTrue(snackbars.isEmpty())

        editResults += None
        sut.sendCommand(EvaluationCommand.RenameStudent("s2", "Jonas W."))
        runCurrent()
        assertEquals(listOf(Res.string.rubric_evaluation_save_failed), snackbars)

        editResults += None
        sut.sendCommand(EvaluationCommand.UpdateDetails("A", "B"))
        runCurrent()
        assertEquals(listOf(Res.string.rubric_evaluation_save_failed, Res.string.rubric_evaluation_save_failed), snackbars)
    }

    @Test
    fun addStudents_parsesAndSerialisesWrites() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.AddStudents("Mia Koch\n\n  Emre Yilmaz "))
        runCurrent()
        assertEquals(listOf<EvaluationEdit>(EvaluationEdit.AddStudents(persistentListOf("Mia Koch", "Emre Yilmaz"))), edits)

        sut.sendCommand(EvaluationCommand.AddStudents(" \n\t"))
        runCurrent()
        assertEquals(1, edits.size)

        val gate = CompletableDeferred<Unit>().also(editGates::addLast)
        sut.sendCommand(EvaluationCommand.AddStudents("Ben"))
        sut.sendCommand(EvaluationCommand.AddStudents("Carla"))
        runCurrent()
        assertEquals(1, edits.size, "the second add waits for the first one's lock")
        gate.complete(Unit)
        runCurrent()
        assertEquals(
            listOf(EvaluationEdit.AddStudents(persistentListOf("Ben")), EvaluationEdit.AddStudents(persistentListOf("Carla"))),
            edits.drop(1),
        )
        assertEquals(listOf("Mia Koch", "Emre Yilmaz", "Ben", "Carla"), db.value?.students?.drop(4)?.map { it.student.name })
    }

    @Test
    fun removeStudent_ungraded_offersUndo_andUndoRestoresSamePosition() = runTest {
        snackbarResult = ShowSnackbarUseCase.SnackbarResult.ActionPerformed
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        assertEquals(listOf<EvaluationEdit>(EvaluationEdit.RemoveStudent("s4"), EvaluationEdit.RestoreStudent(paul, 3)), edits)
        assertEquals(listOf(Res.string.rubric_students_removed_snackbar), snackbars)
        assertEquals(listOf<StringResource?>(Res.string.rubric_criteria_undo), snackbarActions)
        assertEquals<List<Student>?>(evaluation.students.map { it.student }, db.value?.students?.map { it.student })
        assertTrue(events.isEmpty())
    }

    @Test
    fun no_undo_after_removing_a_leaver() = runTest {
        snackbarResult = ShowSnackbarUseCase.SnackbarResult.ActionPerformed
        val leaverRoster = evaluation.students.set(3, evaluation.students[3].copy(leftClass = true))
        freshRead = { results(evaluation = evaluation.copy(students = leaverRoster)) }
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        assertEquals(listOf<EvaluationEdit>(EvaluationEdit.RemoveStudent("s4")), edits)
        assertTrue(snackbarActions.none { it == Res.string.rubric_criteria_undo }, "Undo would re-add the leaver to the class")
        assertEquals<List<Student>?>(listOf(anna, jonas, lena), db.value?.students?.map { it.student })
        assertTrue(events.isEmpty())
    }

    @Test
    fun removeStudent_undoDismissed_doesNotRestore() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        assertEquals(listOf<EvaluationEdit>(EvaluationEdit.RemoveStudent("s4")), edits)
        assertEquals<List<Student>?>(listOf(anna, jonas, lena), db.value?.students?.map { it.student })
    }

    @Test
    fun removeStudent_confirmed_writesWithoutUndo() = runTest {
        snackbarResult = ShowSnackbarUseCase.SnackbarResult.ActionPerformed
        val sut = createSut()
        freshRead = { error("a confirmed removal needs no fresh check") }
        sut.sendCommand(EvaluationCommand.RemoveStudent("s1", confirmed = true))
        runCurrent()
        assertEquals(listOf<EvaluationEdit>(EvaluationEdit.RemoveStudent("s1")), edits)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun removeStudent_failedWrite_reportsSaveFailed_andOffersNoUndo() = runTest {
        val sut = createSut()
        editResults += None
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        assertEquals(listOf(Res.string.rubric_evaluation_save_failed), snackbars)
        assertEquals(listOf<EvaluationEdit>(EvaluationEdit.RemoveStudent("s4")), edits)
    }

    @Test
    fun removeStudent_editWhileUndoSnackbarIsOpen_isWrittenAtOnce() = runTest {
        val snackbarOpen = CompletableDeferred<Unit>().also { snackbarGate = it }
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        sut.sendCommand(EvaluationCommand.AddStudents("Mia Koch"))
        runCurrent()
        assertEquals(listOf("edit:RemoveStudent", "snackbar:rubric_students_removed_snackbar", "edit:AddStudents"), log)
        snackbarOpen.complete(Unit)
        runCurrent()
        assertEquals(3, log.size)
    }

    @Test
    fun removeStudent_staleRowButFreshGrades_asksForConfirmation() = runTest {
        val sut = createSut()
        assertFalse(sut.uiState.value.students.last().needsRemoveConfirmation, "the row still looks ungraded")
        freshRead = { results(grades = classGrades + grade("s4", "speaking", 0.6)) }
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        assertTrue(edits.isEmpty())
        assertEquals(listOf<EvaluationUIEvent>(EvaluationUIEvent.ConfirmRemoval("s4")), events)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun removeStudent_unknownFreshResults_asksForConfirmation() = runTest {
        val sut = createSut()
        freshRead = { null }
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        assertTrue(edits.isEmpty())
        assertEquals(listOf<EvaluationUIEvent>(EvaluationUIEvent.ConfirmRemoval("s4")), events)
    }

    @Test
    fun removeStudent_alreadyGoneInFreshRead_writesNothing() = runTest {
        val sut = createSut()
        freshRead = { results(evaluation = evaluation.copy(students = rosterOf(anna, jonas, lena))) }
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        assertTrue(edits.isEmpty())
        assertTrue(events.isEmpty())
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun removeStudent_undoTakesStudentAndPositionFromTheFreshRead() = runTest {
        snackbarResult = ShowSnackbarUseCase.SnackbarResult.ActionPerformed
        val sut = createSut()
        val renamedPaul = Student(paul.id, "Paul Schneider-Weber")
        // The UI copy still shows "Paul Schneider" at index 3; the stored evaluation moved and renamed him meanwhile.
        val fresh = evaluation.copy(students = rosterOf(anna, renamedPaul, jonas, lena))
        freshRead = { results(evaluation = fresh) }
        assertEquals(paul, sut.uiState.value.students.last().let { Student(it.studentId, it.name) })
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        runCurrent()
        assertEquals(listOf<EvaluationEdit>(EvaluationEdit.RemoveStudent("s4"), EvaluationEdit.RestoreStudent(renamedPaul, 1)), edits)
    }

    @Test
    fun removal_whoseFreshReadNeverAnswers_reportsSaveFailedAfterTheTimeout() = runTest {
        val sut = createSut()
        freshRead = { awaitCancellation() }
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        advanceTimeBy(EvaluationWriter.READ_TIMEOUT_MILLIS - 1)
        runCurrent()
        assertTrue(snackbars.isEmpty())
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf(Res.string.rubric_evaluation_save_failed), snackbars)
        assertTrue(edits.isEmpty())
    }

    @Test
    fun removal_slowWritePastTheReadLimit_isWritten_andKeepsItsUndo() = runTest {
        snackbarResult = ShowSnackbarUseCase.SnackbarResult.ActionPerformed
        val sut = createSut()
        editDelayMillis = EvaluationWriter.READ_TIMEOUT_MILLIS * 2
        sut.sendCommand(EvaluationCommand.RemoveStudent("s4", confirmed = false))
        advanceTimeBy(EvaluationWriter.READ_TIMEOUT_MILLIS + 1)
        runCurrent()
        assertTrue(snackbars.isEmpty(), "a slow write is not a failed save")
        advanceTimeBy(EvaluationWriter.READ_TIMEOUT_MILLIS * 3)
        runCurrent()
        assertEquals(listOf<EvaluationEdit>(EvaluationEdit.RemoveStudent("s4"), EvaluationEdit.RestoreStudent(paul, 3)), edits)
        assertEquals(listOf(Res.string.rubric_students_removed_snackbar), snackbars)
    }

    @Test
    fun delete_emitsDeletedAfterTheSnackbar_andIgnoresLaterCommands() = runTest {
        val gate = CompletableDeferred<Unit>().also { deleteGate = it }
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.Delete)
        sut.sendCommand(EvaluationCommand.Delete)
        runCurrent()
        assertTrue(sut.uiState.value.isBusy)
        assertFalse(sut.uiState.value.canStartGrading)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("delete", "snackbar:rubric_evaluation_deleted_snackbar", "event:Deleted"), log)
        assertEquals(listOf(Res.string.rubric_evaluation_deleted_snackbar), snackbars)
        assertTrue(sut.uiState.value.isMissing)

        sut.sendCommand(EvaluationCommand.AddStudents("Mia Koch"))
        runCurrent()
        assertTrue(edits.isEmpty())
    }

    @Test
    fun delete_failure_closesTheConfirmation_reports_andUnlocks() = runTest {
        deleteResult = None
        val gate = CompletableDeferred<Unit>().also { deleteGate = it }
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.Delete)
        runCurrent()
        assertTrue(sut.uiState.value.isBusy, "the confirm button is disabled while the delete runs")

        gate.complete(Unit)
        runCurrent()
        assertEquals(setOf("delete", "event:DeleteFailed", "snackbar:rubric_evaluation_delete_failed"), log.toSet())
        assertEquals(listOf(Res.string.rubric_evaluation_delete_failed), snackbars)
        assertEquals(listOf<EvaluationUIEvent>(EvaluationUIEvent.DeleteFailed), events)
        assertFalse(sut.uiState.value.isBusy)
        assertFalse(sut.uiState.value.isMissing)

        deleteResult = Some(Unit)
        sut.sendCommand(EvaluationCommand.Delete)
        runCurrent()
        assertTrue(sut.uiState.value.isMissing)
        assertEquals(EvaluationUIEvent.Deleted, events.last())
    }
}

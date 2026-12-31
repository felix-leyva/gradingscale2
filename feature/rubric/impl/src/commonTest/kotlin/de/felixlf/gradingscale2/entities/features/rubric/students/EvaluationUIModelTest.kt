package de.felixlf.gradingscale2.entities.features.rubric.students

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_failed
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_deleted_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_save_failed
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.EVALUATION_ID
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.anna
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.jonas
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.lena
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.results
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.rosterOf
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.rubric
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
    private val storedRubric = MutableStateFlow<Rubric?>(rubric)
    private val shownResults = MutableStateFlow<EvaluationResults?>(results())

    private data class RenameCall(val evaluationId: String, val name: String)

    private var roundings: MutableSharedFlow<ResultRounding> = MutableStateFlow(CalculationStrategies.defaultRounding)
    private val renames = mutableListOf<RenameCall>()
    private val renameResults = ArrayDeque<Option<Unit>>()
    private val renameGates = ArrayDeque<CompletableDeferred<Unit>>()
    private var deleteGate: CompletableDeferred<Unit>? = null
    private var deleteResult: Option<Unit> = Some(Unit)
    private val snackbars = mutableListOf<StringResource>()
    private val events = mutableListOf<EvaluationUIEvent>()

    /** Ordered trace of writes, snackbars and events, so "snackbar before Deleted" is asserted on one timeline. */
    private val log = mutableListOf<String>()

    private fun TestScope.createSut(evaluationId: String = EVALUATION_ID): EvaluationUIModelImpl {
        val sut = EvaluationUIModelImpl(
            scope = backgroundScope,
            getEvaluation = { id -> if (id == EVALUATION_ID) db else flowOf(null) },
            getEvaluationResults = { id -> if (id == EVALUATION_ID) shownResults else flowOf(null) },
            getRubric = { id -> if (id == rubric.id) storedRubric else flowOf(null) },
            renameEvaluation = { id, name ->
                renameGates.removeFirstOrNull()?.await()
                renames += RenameCall(id, name)
                log += "rename"
                val result = renameResults.removeFirstOrNull() ?: Some(Unit)
                if (result.isSome()) db.value = db.value?.copy(name = name)
                result
            },
            deleteEvaluation = { _ ->
                deleteGate?.await()
                log += "delete"
                if (deleteResult.isSome()) db.value = null
                deleteResult
            },
            getResultRounding = { roundings },
            showSnackbar = { message, _, _ ->
                snackbars += message
                log += "snackbar:${message.key}"
                ShowSnackbarUseCase.SnackbarResult.Dismissed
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
    fun load_showsNameClassAndStudents() = runTest {
        val state = createSut().uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isMissing)
        assertEquals("Spanish oral exam", state.name)
        assertEquals("class-9b", state.classId, "the target of Edit class")
        assertEquals("9b", state.className)
        assertEquals(listOf("s1", "s2", "s3", "s4"), state.students.map { it.studentId })
        assertEquals(2, state.doneCount)
    }

    /** Without its scale there are no results, but the name says which rubric needs a new one. */
    @Test
    fun rubricName_isKnownWithoutResults_andFollowsTheRubric() = runTest {
        shownResults.value = null
        val sut = createSut()
        assertEquals("Oral exam, year 9", sut.uiState.value.rubricName)

        storedRubric.value = rubric.copy(name = "Renamed")
        runCurrent()
        assertEquals("Renamed", sut.uiState.value.rubricName)
        storedRubric.value = null
        runCurrent()
        assertEquals(null, sut.uiState.value.rubricName)
    }

    @Test
    fun load_mixedRoster_listsMembersThenLeaversWithGrades() = runTest {
        db.value = RosterTestFixtures.evaluation
        shownResults.value = RosterTestFixtures.results()
        val state = createSut().uiState.value
        assertEquals(RosterTestFixtures.listedIds, state.students.map { it.studentId })
        assertEquals(2, state.doneCount)
        assertEquals(NextStudent(RosterTestFixtures.EMRE, "emre Yilmaz"), state.nextStudent, "Anna is done")
    }

    /** Only a leaver without grades is stored: "No students yet" and nothing to grade, until they rejoin. */
    @Test
    fun onlyAHiddenLeaver_isAnEmptyEvaluation() = runTest {
        db.value = RosterTestFixtures.onlyHiddenLeaver
        shownResults.value = RosterTestFixtures.results(RosterTestFixtures.onlyHiddenLeaver)
        val sut = createSut()
        assertTrue(sut.uiState.value.students.isEmpty())
        assertFalse(sut.uiState.value.canStartGrading)

        val rejoined = evaluation.copy(students = rosterOf(Student(RosterTestFixtures.BEN, "Ben Wolf")))
        db.value = rejoined
        shownResults.value = RosterTestFixtures.results(rejoined)
        runCurrent()
        assertEquals(RosterTestFixtures.BEN, sut.uiState.value.nextStudent?.studentId)
        assertTrue(sut.uiState.value.canStartGrading)
    }

    @Test
    fun load_classWithoutAName_keepsTheBlankNameAndTheId() = runTest {
        db.value = evaluation.copy(className = "")
        val state = createSut().uiState.value
        assertEquals("", state.className)
        assertEquals("class-9b", state.classId)
    }

    @Test
    fun classChangesShowUpWhileTheScreenIsOpen() = runTest {
        val sut = createSut()
        val renamedAnna = anna.copy(name = "Anna Becker-Klein")
        val cem = Student("s9", "Cem Aydin")

        // Class renamed, Anna renamed, Paul removed, Cem added: what the stored evaluation looks like afterwards.
        val changed = evaluation.copy(className = "10b", students = rosterOf(renamedAnna, jonas, lena, cem))
        db.value = changed
        shownResults.value = results(evaluation = changed)
        runCurrent()

        val state = sut.uiState.value
        assertEquals("10b", state.className)
        assertEquals(listOf("Anna Becker-Klein", "Cem Aydin", "Jonas Weber", "Lena Hoffmann"), state.students.map { it.name })
        assertEquals(StudentGradingStatus.NotStarted, state.students[1].status)
    }

    @Test
    fun load_missingEvaluation_isMissing_andIgnoresCommands() = runTest {
        val sut = createSut(evaluationId = "gone")
        assertTrue(sut.uiState.value.isMissing)
        assertFalse(sut.uiState.value.isLoading)

        sut.sendCommand(EvaluationCommand.Rename("A"))
        sut.sendCommand(EvaluationCommand.Delete)
        runCurrent()
        assertTrue(log.isEmpty())
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun rename_isOneCallWithTheRawText() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.Rename(" Spanish oral exam II "))
        runCurrent()
        assertEquals(listOf(RenameCall(EVALUATION_ID, " Spanish oral exam II ")), renames)
        assertEquals(" Spanish oral exam II ", sut.uiState.value.name)
        assertTrue(snackbars.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun rename_failure_reportsSaveFailed_andTheNextOneWorks() = runTest {
        val sut = createSut()
        renameResults += None
        sut.sendCommand(EvaluationCommand.Rename("A"))
        runCurrent()
        assertEquals(listOf(Res.string.rubric_evaluation_save_failed), snackbars)
        assertEquals("Spanish oral exam", sut.uiState.value.name)

        sut.sendCommand(EvaluationCommand.Rename("B"))
        runCurrent()
        assertEquals("B", sut.uiState.value.name)
        assertEquals(1, snackbars.size)
    }

    @Test
    fun renames_areWrittenOneAfterTheOther_inOrder() = runTest {
        val sut = createSut()
        val gate = CompletableDeferred<Unit>().also(renameGates::addLast)
        sut.sendCommand(EvaluationCommand.Rename("A"))
        sut.sendCommand(EvaluationCommand.Rename("B"))
        runCurrent()
        assertTrue(renames.isEmpty(), "the second rename waits for the first one's lock")
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("A", "B"), renames.map { it.name })
        assertEquals("B", sut.uiState.value.name)
    }

    @Test
    fun rename_queuedBehindADelete_writesNothing() = runTest {
        val gate = CompletableDeferred<Unit>().also { deleteGate = it }
        val sut = createSut()
        sut.sendCommand(EvaluationCommand.Delete)
        sut.sendCommand(EvaluationCommand.Rename("A"))
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("delete", "snackbar:rubric_evaluation_deleted_snackbar", "event:Deleted"), log)
        assertTrue(renames.isEmpty())
        assertTrue(sut.uiState.value.isMissing)
    }

    @Test
    fun chosenDecimals_changeTheOpenPageAtOnce_andBack() = runTest {
        val sut = createSut()
        fun percents() = sut.uiState.value.students.take(2).map { it.percentText }
        assertEquals(listOf<String?>("87.7", "74.2"), percents())
        val grades = sut.uiState.value.students.map { it.gradeName }

        roundings.emit(CalculationStrategies.resultRounding(CalculationSettings(decimals = ShownDecimals.Whole)))
        runCurrent()
        assertEquals(listOf<String?>("88", "74"), percents())
        assertEquals(grades, sut.uiState.value.students.map { it.gradeName })

        roundings.emit(CalculationStrategies.defaultRounding)
        runCurrent()
        assertEquals(listOf<String?>("87.7", "74.2"), percents())
    }

    @Test
    fun beforeTheDecimalsAreRead_thePageIsLoading() = runTest {
        roundings = MutableSharedFlow(replay = 1)
        val sut = createSut()
        assertTrue(sut.uiState.value.isLoading)

        roundings.emit(CalculationStrategies.defaultRounding)
        runCurrent()
        assertFalse(sut.uiState.value.isLoading)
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

        sut.sendCommand(EvaluationCommand.Rename("A"))
        runCurrent()
        assertTrue(renames.isEmpty())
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

package de.felixlf.gradingscale2.entities.features.rubric.grading

import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures.BEN
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures.LENA
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures.MIA
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures.PAUL
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures.listedIds
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures.listedIdsWithBen
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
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

/** The order while grading, and what a change of the class does to the student on screen: they stay, with their input. */
@OptIn(ExperimentalCoroutinesApi::class)
class GradeStudentRosterChangesTest {
    private val store = FakeGradingStore(RosterTestFixtures.boardGrades, evaluation)
    private val stored = MutableStateFlow<Evaluation?>(evaluation)
    private val snackbars = mutableListOf<String>()
    private val shownStudentIds = mutableListOf<String?>()

    private lateinit var sut: GradeStudentUIModelImpl
    private val state get() = sut.uiState.value

    private fun TestScope.start(studentId: String, restoredStudentId: String? = null) {
        sut = GradeStudentUIModelImpl(
            scope = backgroundScope,
            getEvaluation = { stored },
            getEvaluationResults = { store.results },
            accountFeatures = AccountFeatures(isEnabled = false),
            getAllGradeScales = { flowOf(persistentListOf()) },
            setCriterionGrade = store.set,
            clearCriterionGrade = store.clear,
            getGradingAutoAdvance = { flowOf(false) },
            setGradingAutoAdvance = { Some(Unit) },
            getGradingAxesSwapped = { flowOf(false) },
            setGradingAxesSwapped = { Some(Unit) },
            getResultRounding = { flowOf(CalculationStrategies.defaultRounding) },
            showSnackbar = { message, _, _ ->
                snackbars += message.key
                ShowSnackbarUseCase.SnackbarResult.Dismissed
            },
            restoredStudentId = restoredStudentId,
            saveStudentId = {},
            getSyncWord = { flowOf(SyncWord.Unsaid) },
        )
        backgroundScope.launch { sut.uiState.collect { if (!it.isLoading) shownStudentIds += it.studentId } }
        send(GradeStudentCommand.Load(evaluation.id, studentId))
    }

    private fun TestScope.send(command: GradeStudentCommand) {
        sut.sendCommand(command)
        runCurrent()
    }

    /** As in the app: the stored evaluation arrives first, its results a moment later. */
    private fun TestScope.changeRoster(change: (RosterStudent) -> RosterStudent?) {
        val changed = store.evaluation.copy(students = store.evaluation.students.mapNotNull(change).toPersistentList())
        stored.value = changed
        runCurrent()
        store.evaluation = changed
        store.emit()
        runCurrent()
    }

    private fun RosterStudent.changeIf(id: String, change: RosterStudent.() -> RosterStudent) = if (student.id == id) change() else this

    private fun positionText() = "${state.position} of ${state.studentCount}"

    @Test
    fun next_visits_members_then_graded_leavers_then_wraps() = runTest {
        start(ANNA)
        assertEquals("1 of 7", positionText())
        val visited = listedIds.map { state.studentId.also { send(GradeStudentCommand.NextStudent) } }
        assertEquals(listedIds, visited)
        assertEquals(ANNA, state.studentId)
        send(GradeStudentCommand.PreviousStudent)
        assertEquals(MIA, state.studentId)
        assertEquals("7 of 7", positionText())
        assertEquals(2, state.doneCount, "Anna and Lena, who left")
    }

    @Test
    fun open_leaver_without_grades_stays_listed_until_the_teacher_moves_on() = runTest {
        start(BEN)
        assertEquals("6 of 8", positionText())
        assertEquals(listedIdsWithBen, state.students.map { it.studentId })
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertEquals("6 of 8", positionText())
        send(GradeStudentCommand.ClearGrade("conj"))
        assertEquals("Ben Wolf", state.studentName, "clearing the last grade does not pull him away")
        assertEquals(listOf(BEN), store.setCalls.map { it.studentId })

        send(GradeStudentCommand.NextStudent)
        assertEquals(LENA, state.studentId)
        assertEquals("6 of 7", positionText())
        send(GradeStudentCommand.PreviousStudent)
        assertEquals(PAUL, state.studentId, "Ben is hidden now")
    }

    /** The command takes any stored student, listed or not: once open, a hidden leaver is listed again. */
    @Test
    fun selecting_a_hidden_leaver_opens_and_lists_them() = runTest {
        start(ANNA)
        assertEquals(listedIds, state.students.map { it.studentId })

        send(GradeStudentCommand.SelectStudent(BEN))

        assertEquals(BEN, state.studentId)
        assertEquals("6 of 8", positionText())
        assertEquals(listedIdsWithBen, state.students.map { it.studentId })
    }

    @Test
    fun open_student_leaves_rejoins_and_is_renamed_without_a_jump_or_lost_input() = runTest {
        start(PAUL)
        send(GradeStudentCommand.ChooseLevel("range", "de-2"))
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.SetExactPercentText("72,5"))
        assertEquals("5 of 7", positionText())

        changeRoster { row -> row.changeIf(PAUL) { copy(leftClass = true) } }
        assertEquals("7 of 7", positionText(), "after Lena and Mia")
        assertTrue(state.students.last().hasLeftClass)
        assertEquals("72,5", state.levelSheet?.percentText)

        changeRoster { row -> row.changeIf(PAUL) { copy(leftClass = false) } }
        assertEquals("5 of 7", positionText())

        changeRoster { row -> row.changeIf(PAUL) { copy(student = student.copy(name = "Aaron Schneider")) } }
        assertEquals("1 of 7", positionText())
        assertEquals("Aaron Schneider", state.studentName)
        assertEquals("72,5", state.levelSheet?.percentText)

        send(GradeStudentCommand.ApplyExactPercent)
        assertEquals(listOf(PAUL to null, PAUL to 0.725), store.setCalls.map { it.studentId to it.exactPercent })
        assertEquals(setOf<String?>(PAUL), shownStudentIds.toSet())
        assertTrue(snackbars.isEmpty())
    }

    /** Ungraded and removed from the class: the roster row is deleted. The screen says so and waits; nobody else opens. */
    @Test
    fun open_student_without_a_row_is_missing_and_back_with_the_typed_text_when_they_rejoin() = runTest {
        start(PAUL)
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.SetExactPercentText("72,5"))
        val paul = evaluation.students.first { it.student.id == PAUL }

        changeRoster { row -> row.takeUnless { it.student.id == PAUL } }
        assertNull(state.studentName)
        assertEquals("0 of 6", positionText())
        assertNull(state.levelSheet)
        assertFalse(state.showsGrading)

        val rejoined = store.evaluation.copy(students = store.evaluation.students.adding(paul))
        stored.value = rejoined
        store.evaluation = rejoined
        store.emit()
        runCurrent()
        assertEquals("5 of 7", positionText(), "in A–Z place, though stored last")
        assertEquals("72,5", state.levelSheet?.percentText)
        assertEquals(setOf<String?>(PAUL), shownStudentIds.toSet())
    }

    /** Paul was open when Android ended the app and has left since, ungraded: his row is gone. Anna, the route's, stays closed. */
    @Test
    fun restored_student_without_a_row_is_missing_and_next_goes_on_from_the_list() = runTest {
        stored.value = evaluation.copy(students = evaluation.students.filterNot { it.student.id == PAUL }.toPersistentList())
        store.evaluation = checkNotNull(stored.value)
        store.emit()

        start(ANNA, restoredStudentId = PAUL)

        assertNull(state.studentName)
        assertFalse(state.isMissing)
        assertFalse(state.showsGrading)
        assertEquals("0 of 6", positionText())
        assertTrue(state.canSwitchStudent)
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertTrue(store.setCalls.isEmpty())
        send(GradeStudentCommand.NextStudent)
        assertEquals(ANNA, state.studentId)
    }

    @Test
    fun restored_student_who_left_with_grades_is_still_shown() = runTest {
        start(ANNA, restoredStudentId = LENA)

        assertEquals("Lena Hoffmann", state.studentName)
        assertTrue(state.students.first { it.studentId == LENA }.hasLeftClass)
        assertTrue(state.showsGrading)
    }

    @Test
    fun write_in_flight_while_the_order_changes_is_kept_for_its_student() = runTest {
        start(MIA)
        val gate = store.gate()
        send(GradeStudentCommand.ChooseLevel("range", "de-1"))
        changeRoster { row -> row.changeIf(MIA) { copy(leftClass = false) } }
        assertEquals(GradingSaveStatus.Saving, state.saveStatus)
        assertEquals("5 of 7", positionText(), "a member again, between Max 10 and Paul")

        gate.complete(Some(Unit))
        runCurrent()
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        assertEquals(2, state.result?.gradedCount)
        assertEquals(setOf<String?>(MIA), shownStudentIds.toSet())
    }
}

package de.felixlf.gradingscale2.entities.features.rubric.grading

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_save_failed
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.EVALUATION_ID
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.LENA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.PAUL
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.grade
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GradeStudentUIModelTest {
    private var store = FakeGradingStore()
    private val stored = MutableStateFlow<Evaluation?>(evaluation)
    private val autoAdvancePreference = MutableStateFlow(true)
    private val axesPreference = MutableStateFlow(false)
    private var resultsFlow: (String) -> Flow<EvaluationResults?> = { id ->
        when (id) {
            EVALUATION_ID -> store.results
            OTHER.id -> flowOf(GradingTestFixtures.results(emptyList(), evaluation = OTHER))
            else -> flowOf(null)
        }
    }
    private var subscriptions = 0
    private val autoAdvanceWrites = mutableListOf<Boolean>()
    private val axesWrites = mutableListOf<Boolean>()
    private var axesWriteOutcome: Option<Unit> = Some(Unit)
    private val roundings = MutableStateFlow(CalculationStrategies.defaultRounding)
    private val snackbars = mutableListOf<StringResource>()
    private val savedStudentIds = mutableListOf<String>()
    private var accountFeatures = AccountFeatures(isEnabled = false)
    private var scaleReads = 0
    private val syncWord = MutableStateFlow<SyncWord>(SyncWord.Unsaid)

    private lateinit var sut: GradeStudentUIModelImpl
    private val state get() = sut.uiState.value

    private fun TestScope.start(studentId: String = LENA, restoredStudentId: String? = null) {
        sut = GradeStudentUIModelImpl(
            scope = backgroundScope,
            getEvaluation = { id ->
                subscriptions++
                when (id) {
                    EVALUATION_ID -> stored
                    OTHER.id -> flowOf(OTHER)
                    else -> flowOf(null)
                }
            },
            getEvaluationResults = { id -> resultsFlow(id) },
            accountFeatures = accountFeatures,
            getAllGradeScales = {
                scaleReads++
                flowOf(persistentListOf(GradingTestFixtures.german))
            },
            setCriterionGrade = store.set,
            clearCriterionGrade = store.clear,
            getGradingAutoAdvance = { autoAdvancePreference },
            setGradingAutoAdvance = { enabled ->
                autoAdvanceWrites += enabled
                Some(Unit)
            },
            getGradingAxesSwapped = { axesPreference },
            setGradingAxesSwapped = { swapped ->
                axesWrites += swapped
                axesWriteOutcome
            },
            getResultRounding = { roundings },
            showSnackbar = { message, _, _ ->
                snackbars += message
                ShowSnackbarUseCase.SnackbarResult.Dismissed
            },
            restoredStudentId = restoredStudentId,
            saveStudentId = savedStudentIds::add,
            getSyncWord = { syncWord },
        )
        backgroundScope.launch { sut.uiState.collect {} }
        send(GradeStudentCommand.Load(EVALUATION_ID, studentId))
    }

    private fun TestScope.send(command: GradeStudentCommand) {
        sut.sendCommand(command)
        runCurrent()
    }

    private fun GradeStudentUIState.leafOf(criterionId: String) =
        criteria.flatMap { it.leaves }.first { it.criterionId == criterionId }

    private fun GradeStudentUIState.choiceOf(criterionId: String) = leafOf(criterionId).choice

    @Test
    fun uiModel_load_showsLena() = runTest {
        start()
        assertEquals("Lena Hoffmann", state.studentName)
        assertEquals(4, state.position)
        assertEquals(3, state.result?.gradedCount)
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        assertNull(state.sheet)
    }

    @Test
    fun uiModel_chosenDecimals_changeTheOpenScreenAtOnce_butNotTheTypedValue() = runTest {
        store = FakeGradingStore(GradingTestFixtures.annaGrades + grade(LENA, "range", "de-3", exact = 0.725))
        start(LENA)
        send(GradeStudentCommand.SelectStudent(ANNA))
        assertEquals("87.7", state.result?.percentText)

        roundings.value = CalculationStrategies.resultRounding(CalculationSettings(decimals = ShownDecimals.Whole))
        runCurrent()
        assertEquals("88", state.result?.percentText)
        assertEquals("88", state.students.first { it.studentId == ANNA }.percentText)
        assertEquals("87.7", state.result?.calculationPercentText)

        send(GradeStudentCommand.SelectStudent(LENA))
        send(GradeStudentCommand.OpenLevelSheet("range"))
        assertEquals(GradingSheet.Level("range", "72.5"), state.sheet)
        send(GradeStudentCommand.ApplyExactPercent)
        assertEquals("72.5", state.choiceOf("range")?.exactPercentText)
        assertEquals(0.725, store.setCalls.last().exactPercent)
    }

    @Test
    fun uiModel_goneLevel_switchOff_readsNoScaleAndShowsNothing() = runTest {
        store = FakeGradingStore(GradingTestFixtures.lenaGrades + grade(LENA, "conj", "nowhere"))
        start()

        assertEquals(0, scaleReads)
        assertNull(state.levelGoneNote)
        assertFalse(state.criteria.flatMap { it.leaves }.any { it.isLevelGone })
    }

    @Test
    fun uiModel_goneLevel_choosingAgainCountsAndDropsTheNote() = runTest {
        accountFeatures = AccountFeatures(isEnabled = true)
        store = FakeGradingStore(GradingTestFixtures.lenaGrades + grade(LENA, "conj", "nowhere"))
        start()
        assertEquals(GradingLevelGoneNote(levelName = null, gradeCount = 1), state.levelGoneNote)
        assertEquals(3, state.result?.gradedCount)

        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))

        assertNull(state.levelGoneNote)
        assertEquals("de-3", state.choiceOf("conj")?.levelKey)
        assertEquals(4, state.result?.gradedCount)
    }

    @Test
    fun uiModel_goneLevel_canBeCleared() = runTest {
        accountFeatures = AccountFeatures(isEnabled = true)
        store = FakeGradingStore(GradingTestFixtures.lenaGrades + grade(LENA, "conj", "nowhere"))
        start()

        send(GradeStudentCommand.ClearGrade("conj"))

        assertEquals(listOf(GradeTarget(LENA, "conj")), store.clearCalls)
        assertNull(state.levelGoneNote)
    }

    @Test
    fun uiModel_everyChangeOfTheStudent_isSavedAtOnce() = runTest {
        start(ANNA)
        send(GradeStudentCommand.NextStudent)
        val afterNext = checkNotNull(state.studentId)
        send(GradeStudentCommand.SelectStudent(PAUL))
        send(GradeStudentCommand.SelectStudent("unknown"))
        send(GradeStudentCommand.PreviousStudent)
        val afterPrevious = checkNotNull(state.studentId)

        assertEquals(4, setOf(ANNA, afterNext, PAUL, afterPrevious).size)
        assertEquals(listOf(ANNA, afterNext, PAUL, afterPrevious), savedStudentIds)
    }

    @Test
    fun uiModel_afterNextThenRestored_showsTheStudentReachedWithNext() = runTest {
        start(ANNA)
        send(GradeStudentCommand.NextStudent)
        val reached = checkNotNull(state.studentId)
        assertTrue(reached != ANNA)

        // The route still names the first student, and a second end of the app must find the same one.
        repeat(2) {
            start(ANNA, restoredStudentId = savedStudentIds.last())
            assertEquals(reached, state.studentId)
            assertEquals(reached, savedStudentIds.last())
        }
        send(GradeStudentCommand.Load(EVALUATION_ID, ANNA))
        assertEquals(reached, state.studentId, "a recreated screen sends the route's Load again")
    }

    @Test
    fun uiModel_restoredStudent_countsForTheFirstLoadOnly() = runTest {
        start(ANNA, restoredStudentId = PAUL)
        assertEquals(PAUL, state.studentId)
        send(GradeStudentCommand.Load(EVALUATION_ID, LENA))
        assertEquals(LENA, state.studentId)
    }

    @Test
    fun uiModel_chooseLevel_writesOnceAndAdvances() = runTest {
        start()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        assertEquals(GradingSheet.Level("conj", ""), state.sheet)
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertEquals(listOf(CriterionGrade(EVALUATION_ID, LENA, "conj", "de-3", null)), store.setCalls)
        assertEquals(GradingSheet.Level("structure", ""), state.sheet)
        assertEquals("de-3", state.choiceOf("conj")?.levelKey)
        assertEquals(4, state.result?.gradedCount)
    }

    @Test
    fun uiModel_chooseLevel_withAutoAdvanceOff_closesTheSheet() = runTest {
        autoAdvancePreference.value = false
        start()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertNull(state.sheet)
        assertFalse(state.autoAdvance)
    }

    @Test
    fun uiModel_lastUngradedLeaf_closesTheSheet() = runTest {
        store = FakeGradingStore(GradingTestFixtures.boardGrades + grade(LENA, "conj", "de-3") + grade(LENA, "structure", "de-2"))
        start()
        send(GradeStudentCommand.OpenLevelSheet("exec"))
        send(GradeStudentCommand.ChooseLevel("exec", "de-1"))
        assertNull(state.sheet)
        assertTrue(state.result!!.isFinal)
    }

    @Test
    fun uiModel_fastSecondChoice_goesForward() = runTest {
        start()
        val first = store.gate()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertEquals(GradingSheet.Level("structure", ""), state.sheet)
        send(GradeStudentCommand.ChooseLevel("structure", "de-2"))
        assertEquals(GradingSheet.Level("exec", ""), state.sheet)
        assertEquals(GradingSaveStatus.Saving, state.saveStatus)
        first.complete(Some(Unit))
        runCurrent()
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        assertEquals(5, state.result?.gradedCount)
    }

    @Test
    fun uiModel_writtenBeforeResults_isSavingWithTheOldCount() = runTest {
        start()
        store.reflectWrites = false
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        send(GradeStudentCommand.ChooseLevel("structure", "de-2"))
        assertEquals(GradingSheet.Level("exec", ""), state.sheet)
        assertEquals(GradingSaveStatus.Saving, state.saveStatus)
        assertEquals(3, state.result?.gradedCount)
        store.emit()
        runCurrent()
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        assertEquals(5, state.result?.gradedCount)
    }

    @Test
    fun uiModel_writeCarriesTheStudentOfTheTap() = runTest {
        start()
        store.gate()
        sut.sendCommand(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        sut.sendCommand(GradeStudentCommand.SelectStudent(ANNA))
        runCurrent()
        assertEquals(LENA, store.setCalls.single().studentId)
        assertEquals("Anna Becker", state.studentName)
    }

    @Test
    fun uiModel_autoAdvanceToggle_appliesToTheNextChoiceAtOnce() = runTest {
        start()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        sut.sendCommand(GradeStudentCommand.SetAutoAdvance(false))
        sut.sendCommand(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        runCurrent()
        assertNull(state.sheet)
        assertEquals(listOf(false), autoAdvanceWrites)
        assertFalse(state.autoAdvance)
    }

    @Test
    fun uiModel_anotherStudentsWrite_doesNotChangeTheAdvance() = runTest {
        start(ANNA)
        store.gate()
        send(GradeStudentCommand.ClearGrade("range"))
        send(GradeStudentCommand.SelectStudent(LENA))
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertEquals(GradingSheet.Level("structure", ""), state.sheet)
    }

    @Test
    fun uiModel_repeatedLoad_keepsTheSelectedStudent() = runTest {
        start()
        send(GradeStudentCommand.SelectStudent(ANNA))
        send(GradeStudentCommand.Load(EVALUATION_ID, LENA))
        assertEquals("Anna Becker", state.studentName)
        assertEquals(1, subscriptions)
    }

    @Test
    fun uiModel_resultsNotYetEmitted_isLoading_nullIsUnavailable() = runTest {
        resultsFlow = { emptyFlow() }
        start()
        assertTrue(state.isLoading)
        assertFalse(state.isUnavailable)
        resultsFlow = { flowOf(null) }
        start()
        assertTrue(state.isUnavailable)
        assertFalse(state.isLoading)
        send(GradeStudentCommand.OpenStudentSheet)
        send(GradeStudentCommand.NextStudent)
        assertNull(state.sheet)
        assertEquals("Lena Hoffmann", state.studentName)
    }

    @Test
    fun uiModel_failedWrite_isPerStudent_andShowsTheSnackbar() = runTest {
        start()
        store.outcome = None
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertEquals(GradingSaveStatus.Failed, state.saveStatus)
        assertEquals(listOf(Res.string.rubric_grading_save_failed), snackbars)
        assertNull(state.choiceOf("conj"))
        send(GradeStudentCommand.SelectStudent(ANNA))
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        send(GradeStudentCommand.SelectStudent(LENA))
        assertEquals(GradingSaveStatus.Failed, state.saveStatus)
    }

    @Test
    fun uiModel_syncWord_givesWayToNotSaved() = runTest {
        start()
        syncWord.value = SyncWord.OnlyHere(waitingChanges = 2)
        runCurrent()
        assertEquals(SyncWord.OnlyHere(waitingChanges = 2), state.shownSyncWord)

        store.outcome = None
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))

        assertEquals(GradingSaveStatus.Failed, state.saveStatus)
        assertEquals(SyncWord.Unsaid, state.shownSyncWord)
    }

    @Test
    fun uiModel_noOpChoice_isSavedWithoutAnEmission() = runTest {
        start()
        store.reflectWrites = false
        send(GradeStudentCommand.ChooseLevel("range", "de-1"))
        assertEquals(1, store.setCalls.size)
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
    }

    @Test
    fun uiModel_twoChoicesOnOneLeaf_showTheLaterOne() = runTest {
        start()
        val first = store.gate()
        val second = store.gate()
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        send(GradeStudentCommand.ChooseLevel("conj", "de-4"))
        first.complete(Some(Unit))
        runCurrent()
        assertEquals(GradingSaveStatus.Saving, state.saveStatus)
        second.complete(Some(Unit))
        runCurrent()
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        assertEquals("de-4", state.choiceOf("conj")?.levelKey)
    }

    @Test
    fun uiModel_suspendedWrite_switchingAwayAndBack() = runTest {
        start()
        val gate = store.gate()
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        send(GradeStudentCommand.SelectStudent(ANNA))
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        gate.complete(Some(Unit))
        runCurrent()
        send(GradeStudentCommand.SelectStudent(LENA))
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        assertEquals("de-3", state.choiceOf("conj")?.levelKey)
    }

    @Test
    fun uiModel_loadOfAnotherEvaluation_dropsTheOldWrites() = runTest {
        start()
        val gate = store.gate()
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        send(GradeStudentCommand.Load(OTHER.id, LENA))
        assertEquals("Second exam", state.evaluationName)
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        gate.complete(None)
        runCurrent()
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun uiModel_exactPercent_isStoredUnderItsLevel() = runTest {
        start()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.SetExactPercentText("72,5"))
        assertEquals(GradingSheet.Level("conj", "72,5"), state.sheet)
        assertEquals("de-3", state.levelSheet?.previewOption?.levelKey)
        send(GradeStudentCommand.ApplyExactPercent)
        assertEquals(listOf(CriterionGrade(EVALUATION_ID, LENA, "conj", "de-3", 0.725)), store.setCalls)
        assertEquals(GradingSheet.Level("structure", ""), state.sheet)
    }

    @Test
    fun uiModel_quickPercent_isStoredUnderTheBestOrLowestLevel_andAdvances() = runTest {
        start()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.SetQuickPercent("conj", QuickPercent.Full))
        assertEquals(GradingSheet.Level("structure", ""), state.sheet)
        send(GradeStudentCommand.SetQuickPercent("structure", QuickPercent.Zero))
        assertEquals(GradingSheet.Level("exec", ""), state.sheet)

        assertEquals(
            listOf(
                CriterionGrade(EVALUATION_ID, LENA, "conj", "de-1", 1.0),
                CriterionGrade(EVALUATION_ID, LENA, "structure", "de-6", 0.0),
            ),
            store.setCalls,
        )
        assertEquals(QuickPercent.Full, state.leafOf("conj").quickPercent)
        assertEquals(QuickPercent.Zero, state.leafOf("structure").quickPercent)
        assertEquals(5, state.result?.gradedCount)
    }

    @Test
    fun uiModel_quickPercent_withAutoAdvanceOff_closesTheSheet() = runTest {
        autoAdvancePreference.value = false
        start()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.SetQuickPercent("conj", QuickPercent.Zero))
        assertNull(state.sheet)
        assertEquals("0", state.choiceOf("conj")?.exactPercentText)
    }

    @Test
    fun uiModel_quickPercent_withoutSheet_replacesALevelAndADamagedGrade() = runTest {
        store = FakeGradingStore(GradingTestFixtures.lenaGrades + grade(LENA, "conj", "de-2", exact = 1.5))
        start()
        send(GradeStudentCommand.SetQuickPercent("range", QuickPercent.Zero))
        send(GradeStudentCommand.SetQuickPercent("conj", QuickPercent.Full))
        assertNull(state.sheet)
        assertEquals("de-6", state.choiceOf("range")?.levelKey)
        assertEquals("100", state.choiceOf("conj")?.exactPercentText)
        assertFalse(state.leafOf("conj").isDamaged)
        assertEquals(4, state.result?.gradedCount)
    }

    /** A double click: the second one is sent before the results show the first. */
    @Test
    fun uiModel_quickPercentTwice_beforeTheResults_staysSet() = runTest {
        start()
        val first = store.gate()
        send(quickPercentCommand("conj", state.leafOf("conj").quickPercent, QuickPercent.Full))
        send(quickPercentCommand("conj", state.leafOf("conj").quickPercent, QuickPercent.Full))
        first.complete(Some(Unit))
        runCurrent()
        assertTrue(store.clearCalls.isEmpty())
        assertEquals(setOf(CriterionGrade(EVALUATION_ID, LENA, "conj", "de-1", 1.0)), store.setCalls.toSet())
        assertEquals(QuickPercent.Full, state.leafOf("conj").quickPercent)
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
    }

    @Test
    fun uiModel_selectedQuickPercentAgain_removesTheGrade() = runTest {
        start()
        send(quickPercentCommand("range", state.leafOf("range").quickPercent, QuickPercent.Full))
        send(quickPercentCommand("range", state.leafOf("range").quickPercent, QuickPercent.Full))
        assertEquals(listOf(GradeTarget(LENA, "range")), store.clearCalls)
        assertNull(state.choiceOf("range"))
        assertNull(state.leafOf("range").quickPercent)
        assertEquals(2, state.result?.gradedCount)
    }

    @Test
    fun uiModel_levelAfterQuickPercent_dropsTheExactValue() = runTest {
        start()
        send(GradeStudentCommand.SetQuickPercent("conj", QuickPercent.Full))
        send(GradeStudentCommand.ChooseLevel("conj", "de-1"))
        assertEquals(CriterionGrade(EVALUATION_ID, LENA, "conj", "de-1", null), store.setCalls.last())
        assertNull(state.leafOf("conj").quickPercent)
    }

    @Test
    fun uiModel_quickPercent_ofANonLeafOrUnknownCriterion_writesNothing() = runTest {
        start()
        send(GradeStudentCommand.SetQuickPercent("vocab", QuickPercent.Full))
        send(GradeStudentCommand.SetQuickPercent("gone", QuickPercent.Zero))
        assertTrue(store.setCalls.isEmpty())
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
    }

    @Test
    fun uiModel_applyWithoutAValidPercentOrSheet_writesNothing() = runTest {
        start()
        send(GradeStudentCommand.ApplyExactPercent)
        send(GradeStudentCommand.SetExactPercentText("50"))
        assertNull(state.sheet)
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        send(GradeStudentCommand.SetExactPercentText("abc"))
        send(GradeStudentCommand.ApplyExactPercent)
        assertTrue(store.setCalls.isEmpty())
        assertEquals(GradingSheet.Level("conj", "abc"), state.sheet)
    }

    @Test
    fun uiModel_openLevelSheet_prefillsTheExactValue() = runTest {
        start()
        send(GradeStudentCommand.OpenLevelSheet("accents"))
        assertEquals(GradingSheet.Level("accents", "88"), state.sheet)
        assertEquals("88", state.levelSheet?.percentText)
    }

    @Test
    fun uiModel_clearGrade_clearsOnceAndClosesTheSheet() = runTest {
        start()
        send(GradeStudentCommand.OpenLevelSheet("accents"))
        send(GradeStudentCommand.ClearGrade("accents"))
        assertEquals(listOf(GradeTarget(LENA, "accents")), store.clearCalls)
        assertNull(state.sheet)
        assertNull(state.choiceOf("accents"))
    }

    @Test
    fun uiModel_nonLeafOrUnknownLevel_writesNothing() = runTest {
        start()
        send(GradeStudentCommand.ChooseLevel("vocab", "de-1"))
        send(GradeStudentCommand.ChooseLevel("conj", "nope"))
        send(GradeStudentCommand.OpenLevelSheet("vocab"))
        send(GradeStudentCommand.ClearGrade("vocab"))
        assertTrue(store.setCalls.isEmpty())
        assertTrue(store.clearCalls.isEmpty())
        assertNull(state.sheet)
    }

    @Test
    fun uiModel_selectStudent_closesTheSheet() = runTest {
        start()
        send(GradeStudentCommand.OpenStudentSheet)
        assertEquals(GradingSheet.Students, state.sheet)
        send(GradeStudentCommand.SelectStudent(ANNA))
        assertNull(state.sheet)
        assertEquals("Anna Becker", state.studentName)
        send(GradeStudentCommand.SelectStudent("gone"))
        assertEquals("Anna Becker", state.studentName)
        send(GradeStudentCommand.OpenCalculationSheet)
        assertEquals(GradingSheet.Calculation, state.sheet)
        send(GradeStudentCommand.CloseSheet)
        assertNull(state.sheet)
    }

    @Test
    fun uiModel_previousAndNext_wrap() = runTest {
        start(PAUL)
        send(GradeStudentCommand.NextStudent)
        assertEquals("Anna Becker", state.studentName)
        send(GradeStudentCommand.PreviousStudent)
        assertEquals("Paul Schneider", state.studentName)
    }

    @Test
    fun uiModel_nextWithOneStudent_staysPut() = runTest {
        val alone = evaluation.copy(students = persistentListOf(evaluation.students[2]))
        stored.value = alone
        store.results.value = GradingTestFixtures.results(GradingTestFixtures.lenaGrades, evaluation = alone)
        start()
        send(GradeStudentCommand.NextStudent)
        assertEquals("Lena Hoffmann", state.studentName)
        assertEquals(1, state.position)
    }

    @Test
    fun uiModel_deletedEvaluation_isMissing() = runTest {
        start()
        stored.value = null
        runCurrent()
        assertTrue(state.isMissing)
        assertFalse(state.isLoading)
        assertNull(state.studentName)
    }

    @Test
    fun uiModel_unknownStudent_hasNoStudentName() = runTest {
        start("gone")
        assertNull(state.studentName)
        assertFalse(state.isMissing)
    }

    private fun GradeStudentUIState.gridCell(criterionId: String, levelKey: String) = grid!!.rows
        .filterIsInstance<GradingGridRow.Cells>()
        .flatMap { it.cells }
        .first { it.criterionId == criterionId && it.levelKey == levelKey }

    @Test
    fun uiModel_setAxesSwapped_rebuildsAndRemembers() = runTest {
        start(ANNA)
        assertFalse(state.axesSwapped)
        assertEquals(false, state.grid?.axesSwapped)
        send(GradeStudentCommand.SetAxesSwapped(true))
        assertTrue(state.axesSwapped)
        assertEquals(true, state.grid?.axesSwapped)
        assertEquals(GradingTestFixtures.leafIds, state.grid?.columns?.map { it.key })
        assertEquals(listOf(true), axesWrites)
        // A value, not a toggle: a resent command cannot flip it back.
        send(GradeStudentCommand.SetAxesSwapped(true))
        assertTrue(state.axesSwapped)
        assertEquals(listOf(true, true), axesWrites)
        assertTrue(autoAdvanceWrites.isEmpty())
        assertTrue(state.autoAdvance)
    }

    @Test
    fun uiModel_rememberedAxes_applyAtStart_untilTheScreenSwapsBack() = runTest {
        axesPreference.value = true
        start(ANNA)
        assertTrue(state.axesSwapped)
        assertEquals(true, state.grid?.axesSwapped)
        send(GradeStudentCommand.SetAxesSwapped(false))
        assertFalse(state.axesSwapped)
        axesPreference.value = true
        runCurrent()
        assertFalse(state.axesSwapped)
        assertEquals(listOf(false), axesWrites)
    }

    @Test
    fun uiModel_failedAxesWrite_keepsTheSwapForThisScreen() = runTest {
        axesWriteOutcome = None
        start(ANNA)
        send(GradeStudentCommand.SetAxesSwapped(true))
        assertTrue(state.axesSwapped)
        assertEquals(listOf(true), axesWrites)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun uiModel_gridChoice_withoutSheet() = runTest {
        start()
        val gate = store.gate()
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertNull(state.sheet)
        assertEquals(GradingSaveStatus.Saving, state.saveStatus)
        gate.complete(Some(Unit))
        runCurrent()
        assertEquals(GradingSaveStatus.Saved, state.saveStatus)
        assertEquals(listOf(CriterionGrade(EVALUATION_ID, LENA, "conj", "de-3", null)), store.setCalls)
        assertTrue(state.gridCell("conj", "de-3").isSelected)
        assertNull(state.gridCell("conj", "de-3").chooseCommand)
        assertNull(state.sheet)

        send(GradeStudentCommand.ClearGrade("accents"))
        assertEquals(listOf(GradeTarget(LENA, "accents")), store.clearCalls)
        assertNull(state.sheet)
        assertTrue(state.grid!!.rows.filterIsInstance<GradingGridRow.Cells>().first { it.key == "accents" }.cells.none { it.isSelected })
    }

    @Test
    fun uiModel_studentMenu_opensClosesAndSelects() = runTest {
        start()
        send(GradeStudentCommand.OpenStudentSheet)
        assertEquals(GradingSheet.Students, state.sheet)
        assertFalse(state.hasPhoneOnlySheet)
        send(GradeStudentCommand.CloseSheet)
        assertNull(state.sheet)
        send(GradeStudentCommand.OpenStudentSheet)
        send(GradeStudentCommand.SelectStudent(ANNA))
        assertNull(state.sheet)
        assertEquals("Anna Becker", state.studentName)
        assertEquals("Anna Becker", state.students.first { it.studentId == state.studentId }.name)
    }

    @Test
    fun uiModel_phoneSheetClosedOnWidening_desktopChoiceDoesNotMoveIt() = runTest {
        start()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        assertTrue(state.hasPhoneOnlySheet)
        // What the Stateful screen sends when the window widens to the desktop layout (OQ-5).
        send(GradeStudentCommand.CloseSheet)
        assertFalse(state.hasPhoneOnlySheet)
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertEquals(listOf(CriterionGrade(EVALUATION_ID, LENA, "conj", "de-3", null)), store.setCalls)
        assertNull(state.sheet)
        send(GradeStudentCommand.OpenCalculationSheet)
        assertTrue(state.hasPhoneOnlySheet)
    }

    @Test
    fun uiModel_hiddenLevelSheet_wouldBeMovedByADesktopChoice() = runTest {
        start()
        send(GradeStudentCommand.OpenLevelSheet("conj"))
        // Without the close, auto-advance moves the hidden sheet: narrowing again would show Sentence structure.
        send(GradeStudentCommand.ChooseLevel("conj", "de-3"))
        assertEquals(GradingSheet.Level("structure", ""), state.sheet)
    }

    private companion object {
        val OTHER = evaluation.copy(id = "e2", name = "Second exam")
    }
}

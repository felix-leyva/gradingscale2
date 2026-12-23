package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.rubric
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationProgress
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationSelection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EvaluationListUIModelTest {
    private val storedRubric = MutableStateFlow<Rubric?>(rubric)
    private val e9a = progress("e9a", "9a")
    private val e9b = progress("e9b", "9b")
    private val storedProgress = MutableStateFlow<ImmutableList<EvaluationProgress>>(persistentListOf(e9a, e9b))
    private val selections = mutableListOf<EvaluationSelection>()
    private val savedFilters = mutableListOf<EvaluationFilter>()
    private val of9b = EvaluationFilter.OfClass("9b")

    private fun progress(id: String, className: String, isArchived: Boolean = false) = EvaluationProgress(
        evaluation = evaluation.copy(id = id, classId = className, className = className),
        rubricName = rubric.name,
        isClassArchived = isArchived,
        studentCount = 4,
        doneCount = 2,
        hasGrades = true,
        nextStudentId = "s3",
    )

    private fun TestScope.createSut(
        keepSubscribed: Boolean = true,
        restoredFilter: EvaluationFilter = EvaluationFilter.All,
        dispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
    ): EvaluationListUIModelImpl {
        val sut = EvaluationListUIModelImpl(
            scope = backgroundScope,
            backgroundDispatcher = dispatcher,
            getRubric = { id -> if (id == rubric.id) storedRubric else flowOf(null) },
            getEvaluationProgress = { selection ->
                selections += selection
                storedProgress
            },
            restoredFilter = restoredFilter,
            saveFilter = { savedFilters += it },
        )
        if (keepSubscribed) {
            backgroundScope.launch { sut.uiState.collect {} }
            sut.sendCommand(EvaluationListCommand.Load(rubric.id))
            runCurrent()
        }
        return sut
    }

    private fun EvaluationListUIModelImpl.shownIds() = uiState.value.sections.flatMap { it.items }.map { it.id }

    private fun EvaluationListUIModelImpl.selected() = uiState.value.filterOptions.single { it.isSelected }.filter

    @Test
    fun list_loadsRubricAndItems() = runTest {
        val sut = createSut(keepSubscribed = false)
        sut.uiState.test {
            assertEquals(EvaluationListUIState.Loading, awaitItem())
            sut.sendCommand(EvaluationListCommand.Load(rubric.id))
            val loaded = awaitItem()
            assertFalse(loaded.isLoading)
            assertFalse(loaded.isMissing)
            assertFalse(loaded.isEmpty)
            assertEquals("Oral exam, year 9", loaded.rubricName)
            assertEquals(listOf("e9b", "e9a"), loaded.sections.single().items.map { it.id })
            assertEquals("Lena Hoffmann", loaded.sections.single().items.first().nextStudent?.name)

            storedProgress.value = persistentListOf()
            assertTrue(awaitItem().isEmpty)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf<EvaluationSelection>(EvaluationSelection.OfRubric(rubric.id)), selections)
    }

    @Test
    fun list_missingRubric_isMissing() = runTest {
        val sut = createSut()
        storedRubric.value = null
        runCurrent()
        val state = sut.uiState.value
        assertTrue(state.isMissing)
        assertFalse(state.isLoading)
        assertFalse(state.isEmpty)
        assertTrue(state.sections.isEmpty())
    }

    /** One query for all rows, also after a filter was chosen. */
    @Test
    fun progress_isAskedForOnce() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.Load(rubric.id))
        sut.sendCommand(EvaluationListCommand.ChooseFilter(of9b))
        runCurrent()
        assertEquals(1, selections.size)
    }

    @Test
    fun filter_isUsedAndSavedWithTheTap() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.ChooseFilter(of9b))
        assertEquals(listOf<EvaluationFilter>(of9b), savedFilters)
        runCurrent()
        assertEquals(listOf("e9b"), sut.shownIds())

        sut.sendCommand(EvaluationListCommand.ChooseFilter(EvaluationFilter.All))
        runCurrent()
        assertEquals(listOf("e9b", "e9a"), sut.shownIds())
        assertEquals(listOf(of9b, EvaluationFilter.All), savedFilters)
    }

    @Test
    fun restoredFilter_isUsed() = runTest {
        assertEquals(listOf("e9b"), createSut(restoredFilter = of9b).shownIds())
    }

    @Test
    fun filterOfAClassWithoutEvaluations_isAll_andDoesNotComeBack() = runTest {
        val sut = createSut(restoredFilter = of9b)
        storedProgress.value = persistentListOf(e9a)
        runCurrent()
        assertEquals(EvaluationFilter.All, sut.selected())
        assertEquals(listOf("e9a"), sut.shownIds())

        storedProgress.value = persistentListOf(e9a, e9b)
        runCurrent()
        assertEquals(EvaluationFilter.All, sut.selected())
        assertEquals(listOf("e9b", "e9a"), sut.shownIds())
        assertEquals(listOf<EvaluationFilter>(EvaluationFilter.All), savedFilters, "once, so it is not back after the app was ended")
    }

    @Test
    fun filterOfAClassThatIsArchived_isAll() = runTest {
        val sut = createSut(restoredFilter = of9b)
        storedProgress.value = persistentListOf(e9a, progress("e9b", "9b", isArchived = true))
        runCurrent()
        assertEquals(EvaluationFilter.All, sut.selected())
        assertEquals(listOf("e9a"), sut.shownIds())

        sut.sendCommand(EvaluationListCommand.ChooseFilter(EvaluationFilter.Archived))
        runCurrent()
        assertEquals(listOf("e9b"), sut.shownIds())
    }

    @Test
    fun newEvaluation_isShown_byItsClass_whenAnotherFilterWouldHideIt() = runTest {
        storedProgress.value = persistentListOf(e9a, e9b, progress("old", "8b", isArchived = true))
        listOf(EvaluationFilter.OfClass("9a"), EvaluationFilter.Archived).forEach { hidingFilter ->
            savedFilters.clear()
            val sut = createSut(restoredFilter = hidingFilter)
            sut.sendCommand(EvaluationListCommand.ShowNewEvaluation("9b"))
            runCurrent()
            assertEquals(of9b, sut.selected())
            assertEquals(listOf<EvaluationFilter>(of9b), savedFilters)
        }
    }

    @Test
    fun newEvaluation_keepsAFilterThatShowsIt() = runTest {
        listOf(EvaluationFilter.All, of9b).forEach { filter ->
            val sut = createSut(restoredFilter = filter)
            sut.sendCommand(EvaluationListCommand.ShowNewEvaluation("9b"))
            runCurrent()
            assertEquals(filter, sut.selected())
        }
        assertTrue(savedFilters.isEmpty())
    }

    /** The first evaluation of a class: the event may be faster than the list, which then has no such class yet. */
    @Test
    fun newEvaluation_thatTheListDoesNotHaveYet_isShownWhenItComes_andLaterForgottenAsUsual() = runTest {
        storedProgress.value = persistentListOf(e9a)
        val sut = createSut(restoredFilter = EvaluationFilter.OfClass("9a"))
        sut.sendCommand(EvaluationListCommand.ShowNewEvaluation("9b"))
        runCurrent()
        assertEquals(EvaluationFilter.All, sut.selected())

        storedProgress.value = persistentListOf(e9a, e9b)
        runCurrent()
        assertEquals(of9b, sut.selected())
        assertEquals(listOf("e9b"), sut.shownIds())

        storedProgress.value = persistentListOf(e9a)
        runCurrent()
        storedProgress.value = persistentListOf(e9a, e9b)
        runCurrent()
        assertEquals(EvaluationFilter.All, sut.selected())
        assertEquals(listOf(of9b, EvaluationFilter.All), savedFilters)
    }

    /** The list stays on screen under a window: an app switch of more than the 5 s stop timeout must not show Loading again. */
    @Test
    fun uiState_resubscribedAfterLongBackground_startsWithTheLastState() = runTest {
        val sut = createSut(keepSubscribed = false)
        sut.sendCommand(EvaluationListCommand.Load(rubric.id))
        val firstVisit = backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        val shown = sut.uiState.value
        assertFalse(shown.isLoading)
        firstVisit.cancel()
        advanceTimeBy(11_000)
        runCurrent()

        val seenAgain = mutableListOf<EvaluationListUIState>()
        backgroundScope.launch { sut.uiState.collect { seenAgain += it } }
        runCurrent()
        assertEquals(listOf(shown), seenAgain)
        assertEquals(2, selections.size, "nothing is calculated while nobody looks")
    }
}

package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.germanScale
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.rubric
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationProgress
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationSelection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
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
    private val storedRubrics = MutableStateFlow<ImmutableList<Rubric>>(persistentListOf(rubric))
    private val storedScales = MutableStateFlow<ImmutableList<GradeScale>>(persistentListOf(germanScale))
    private val e9a = progress("e9a", "9a")
    private val e9b = progress("e9b", "9b")
    private val storedProgress = MutableStateFlow<ImmutableList<EvaluationProgress>>(persistentListOf(e9a, e9b))
    private val selections = mutableListOf<EvaluationSelection>()
    private var progressReads = 0
    private val saved = mutableListOf<SavedEvaluationFilter>()

    /** Each change of the filter; the ids are saved with it, and once more when they are known. */
    private val savedFilters get() = saved.map { it.filter }.fold(emptyList<EvaluationFilter>()) { all, next ->
        if (all.lastOrNull() == next) all else all + next
    }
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
        restoredIds: Set<String>? = null,
        dispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
    ): EvaluationListUIModelImpl {
        val sut = EvaluationListUIModelImpl(
            scope = backgroundScope,
            backgroundDispatcher = dispatcher,
            getEvaluationProgress = { selection ->
                selections += selection
                storedProgress.onStart { progressReads++ }
            },
            getRubrics = { storedRubrics },
            getAllGradeScales = { storedScales },
            restored = SavedEvaluationFilter(restoredFilter, restoredIds),
            save = { saved += it },
        )
        if (keepSubscribed) {
            backgroundScope.launch { sut.uiState.collect {} }
            runCurrent()
        }
        return sut
    }

    private fun EvaluationListUIModelImpl.shownIds() = uiState.value.sections.flatMap { it.items }.map { it.id }

    private fun EvaluationListUIModelImpl.selected() = uiState.value.filterOptions.single { it.isSelected }.filter

    @Test
    fun list_loadsAllEvaluations() = runTest {
        val sut = createSut(keepSubscribed = false)
        sut.uiState.test {
            assertEquals(EvaluationListUIState.Loading, awaitItem())
            val loaded = awaitItem()
            assertFalse(loaded.isLoading)
            assertFalse(loaded.isEmpty)
            assertEquals(listOf("e9b", "e9a"), loaded.sections.single().items.map { it.id })
            assertEquals("Lena Hoffmann", loaded.sections.single().items.first().nextStudent?.name)

            storedProgress.value = persistentListOf()
            assertTrue(awaitItem().isEmpty)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf<EvaluationSelection>(EvaluationSelection.All), selections)
    }

    /** One query for all rows, also after a filter was chosen. */
    @Test
    fun progress_isReadOnce() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.ChooseFilter(of9b))
        runCurrent()
        assertEquals(1, progressReads)
    }

    /** The usable one is never the first. */
    @Test
    fun hasUsableRubric_needsOneSavedRubricWithScaleAndLevels() = runTest {
        storedProgress.value = persistentListOf()
        val unusable = listOf(
            rubric.copy(id = "draft", isDraft = true),
            rubric.copy(id = "no-scale", gradeScaleId = "deleted"),
            rubric.copy(id = "no-levels", levelMode = LevelMode.Custom(persistentListOf())),
        )
        val sut = createSut()
        assertFalse(sut.uiState.value.needsRubricFirst)

        (unusable.map { listOf(it) } + listOf(emptyList(), unusable)).forEach { rubrics ->
            storedRubrics.value = rubrics.toImmutableList()
            runCurrent()
            assertTrue(sut.uiState.value.needsRubricFirst, rubrics.map { it.id }.toString())
        }

        storedRubrics.value = (unusable + rubric).toImmutableList()
        runCurrent()
        assertFalse(sut.uiState.value.needsRubricFirst)
        storedScales.value = persistentListOf()
        runCurrent()
        assertTrue(sut.uiState.value.needsRubricFirst)
    }

    /** Every pause in typing in the editor stores the rubric. */
    @Test
    fun rubricChangeThatChangesNothingHere_doesNotBuildTheListAgain() = runTest {
        val sut = createSut()
        val seen = mutableListOf<EvaluationListUIState>()
        backgroundScope.launch { sut.uiState.collect { seen += it } }
        runCurrent()
        storedRubrics.value = persistentListOf(rubric.copy(name = "Typed"))
        runCurrent()
        assertEquals(1, seen.size)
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
        assertEquals(listOf(of9b, EvaluationFilter.All), savedFilters, "once, so it is not back after the app was ended")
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
    fun newEvaluation_isShownByItsClass_whenAnotherFilterWouldHideIt() =
        listOf(EvaluationFilter.OfClass("9a"), EvaluationFilter.Archived).forEach { hidingFilter ->
            runTest {
                val old = progress("old", "8b", isArchived = true)
                storedProgress.value = persistentListOf(e9a, e9b, old)
                saved.clear()
                val sut = createSut(restoredFilter = hidingFilter)
                assertEquals(hidingFilter, sut.selected(), "nothing in the first list is new")

                storedProgress.value = persistentListOf(e9a, e9b, old, progress("new", "9b"))
                runCurrent()
                assertEquals(of9b, sut.selected())
                assertEquals(listOf("new", "e9b"), sut.shownIds())
                assertEquals(listOf(hidingFilter, of9b), savedFilters)
            }
        }

    @Test
    fun newEvaluation_keepsAFilterThatShowsIt() = runTest {
        listOf(EvaluationFilter.All, of9b).forEach { filter ->
            storedProgress.value = persistentListOf(e9a, e9b)
            val sut = createSut(restoredFilter = filter)
            storedProgress.value = persistentListOf(e9a, e9b, progress("new", "9b"))
            runCurrent()
            assertEquals(filter, sut.selected())
            assertEquals("new", sut.shownIds().first())
        }
        assertEquals(listOf<EvaluationFilter>(of9b), savedFilters)
    }

    /** From the editor or a class: the list is hidden then, and its flows stop after 5 s. */
    @Test
    fun newEvaluation_createdWhileTheListWasHidden_isShownOnReturn() = runTest {
        storedProgress.value = persistentListOf(e9a)
        val sut = createSut(keepSubscribed = false, restoredFilter = EvaluationFilter.OfClass("9a"))
        val firstVisit = backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        firstVisit.cancel()
        advanceTimeBy(11_000)
        storedProgress.value = persistentListOf(e9a, e9b)

        backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()

        assertEquals(of9b, sut.selected())
        assertEquals(listOf("e9b"), sut.shownIds())
        assertEquals(of9b, savedFilters.last())
    }

    /** Android ended the app: the ids that were saved with the filter say what is new. */
    @Test
    fun newEvaluation_createdBeforeTheFirstListAfterARestart_isShown() = runTest {
        storedProgress.value = persistentListOf(e9a, progress("old", "9b"), e9b)
        listOf(EvaluationFilter.OfClass("9a"), EvaluationFilter.Archived).forEach { filter ->
            val sut = createSut(restoredFilter = filter, restoredIds = setOf("e9a", "old"))
            assertEquals(of9b, sut.selected())
            assertEquals(listOf("e9b", "old"), sut.shownIds())
            assertEquals(SavedEvaluationFilter(of9b, setOf("e9a", "old", "e9b")), saved.last())
        }
    }

    @Test
    fun restoredFilter_withoutNewEvaluations_stays() = runTest {
        listOf(setOf("e9a", "e9b"), setOf("e9a", "e9b", "deleted"), null).forEach { ids ->
            assertEquals(listOf("e9a"), createSut(restoredFilter = EvaluationFilter.OfClass("9a"), restoredIds = ids).shownIds(), "$ids")
        }
    }

    /** With All nothing new is hidden, and the ids of every evaluation would only make the saved state large. */
    @Test
    fun knownIds_areSavedOnlyWhileAFilterIsChosen() = runTest {
        val sut = createSut()
        assertTrue(saved.isEmpty())
        sut.sendCommand(EvaluationListCommand.ChooseFilter(of9b))
        assertEquals(SavedEvaluationFilter(of9b, setOf("e9a", "e9b")), saved.last())

        storedProgress.value = persistentListOf(e9a, e9b, progress("new", "9b"))
        runCurrent()
        assertEquals(SavedEvaluationFilter(of9b, setOf("e9a", "e9b", "new")), saved.last())
        val count = saved.size
        storedProgress.value = persistentListOf(e9a, e9b.copy(doneCount = 3), progress("new", "9b"))
        runCurrent()
        assertEquals(count, saved.size, "a written grade changes nothing to save")

        sut.sendCommand(EvaluationListCommand.ChooseFilter(EvaluationFilter.All))
        assertEquals(SavedEvaluationFilter(EvaluationFilter.All, knownIds = null), saved.last())
    }

    /** The older one is hidden by the filter, the newest is not. */
    @Test
    fun severalNewEvaluations_whileTheListWasHidden_areAllShown() = runTest {
        storedProgress.value = persistentListOf(e9a)
        val sut = createSut(keepSubscribed = false, restoredFilter = EvaluationFilter.OfClass("9a"))
        val firstVisit = backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        firstVisit.cancel()
        advanceTimeBy(11_000)
        storedProgress.value = persistentListOf(e9a, e9b, progress("new9a", "9a"))

        backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()

        assertEquals(EvaluationFilter.All, sut.selected())
        assertEquals(listOf("new9a", "e9b", "e9a"), sut.shownIds())
        assertEquals(SavedEvaluationFilter(EvaluationFilter.All), saved.last())
    }

    /** The teacher has seen it: a filter chosen afterwards stays, also when a grade is written. */
    @Test
    fun newEvaluation_isNewOnlyOnce() = runTest {
        val sut = createSut(restoredFilter = EvaluationFilter.OfClass("9a"))
        val new = progress("new", "9b")
        storedProgress.value = persistentListOf(e9a, e9b, new)
        runCurrent()
        sut.sendCommand(EvaluationListCommand.ChooseFilter(EvaluationFilter.OfClass("9a")))
        runCurrent()
        storedProgress.value = persistentListOf(e9a, e9b, new.copy(doneCount = 3))
        runCurrent()
        assertEquals(EvaluationFilter.OfClass("9a"), sut.selected())
        assertEquals(listOf("e9a"), sut.shownIds())
    }

    /** The first evaluation at all: the list was empty, not unknown. */
    @Test
    fun newEvaluation_inAnEmptyList_isShown() = runTest {
        storedProgress.value = persistentListOf()
        val sut = createSut()
        storedProgress.value = persistentListOf(e9b)
        runCurrent()
        assertEquals(EvaluationFilter.All, sut.selected())
        assertEquals(listOf("e9b"), sut.shownIds())
    }

    /** The list stays on screen under a window: an app switch of more than the 5 s stop timeout must not show Loading again. */
    @Test
    fun uiState_resubscribedAfterLongBackground_startsWithTheLastState() = runTest {
        val sut = createSut(keepSubscribed = false)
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
        assertEquals(2, progressReads, "nothing is calculated while nobody looks")
    }
}

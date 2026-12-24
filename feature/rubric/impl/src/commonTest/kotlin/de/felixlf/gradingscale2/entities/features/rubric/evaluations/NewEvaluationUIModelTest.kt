package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_create_failed
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.anna
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.germanScale
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.paul
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.rosterOf
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.rubric
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NewEvaluationUIModelTest {
    private val storedRubric = MutableStateFlow<Rubric?>(rubric)
    private val storedRubrics = MutableStateFlow<ImmutableList<Rubric>>(persistentListOf(rubric))
    private val storedScales = MutableStateFlow<ImmutableList<GradeScale>>(persistentListOf(germanScale))
    private val storedClasses =
        MutableStateFlow(persistentListOf(summary("8b", "8b", archived = true, anna), summary("9b", "9b", archived = false, paul, anna)))
    private var createdEvaluation: Flow<Evaluation?> = flowOf(evaluation.copy(id = "gen-1", students = rosterOf(paul, anna)))
    private val creations = mutableListOf<Evaluation>()
    private var upsertResult: Option<String> = Some("gen-1")
    private var upsertGate: CompletableDeferred<Unit>? = null
    private val snackbars = mutableListOf<StringResource>()
    private val events = mutableListOf<NewEvaluationUIEvent>()

    private fun summary(id: String, name: String, archived: Boolean, vararg students: Student) =
        ClassSummary(SchoolClass(id, name, archived), persistentListOf(*students), evaluationCount = 0)

    private fun TestScope.createSut(keepSubscribed: Boolean = true): NewEvaluationUIModelImpl {
        val sut = NewEvaluationUIModelImpl(
            scope = backgroundScope,
            getRubric = { id -> if (id == rubric.id) storedRubric else flowOf(null) },
            getRubrics = { storedRubrics },
            getAllGradeScales = { storedScales },
            getClasses = { storedClasses },
            upsertEvaluation = { evaluation ->
                upsertGate?.await()
                creations += evaluation
                upsertResult
            },
            getEvaluation = { createdEvaluation },
            showSnackbar = { message, _, _ ->
                snackbars += message
                ShowSnackbarUseCase.SnackbarResult.Dismissed
            },
        )
        if (keepSubscribed) backgroundScope.launch { sut.uiState.collect {} }
        backgroundScope.launch { sut.eventFlow().collect { events += it } }
        return sut
    }

    @Test
    fun fixedRubric_isShownAndNotOffered_andFollowsTheRubric() = runTest {
        val sut = createSut(keepSubscribed = false)
        sut.uiState.test {
            assertEquals(NewEvaluationUIState.Loading, awaitItem())
            sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
            val loaded = awaitItem()
            assertFalse(loaded.isLoading)
            assertTrue(loaded.isRubricFixed)
            assertEquals(EvaluationRubricOption("r1", "Oral exam, year 9"), loaded.fixedRubric)
            assertTrue(loaded.rubricOptions.isEmpty())

            storedRubric.value = null
            assertFalse(awaitItem().canCreate(chosenRubricId = null, classId = "9b"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun freeRubric_offersSavedRubricsAtoZ_andNoDrafts() = runTest {
        storedRubrics.value = persistentListOf(
            rubric.copy(id = "draft", name = "Aaa", isDraft = true),
            rubric.copy(id = "b", name = "Oral exam 10", subject = "Spanish"),
            rubric.copy(id = "a", name = "Oral exam 2"),
            rubric.copy(id = "blank", name = ""),
        )
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubricId = null))
        runCurrent()
        val state = sut.uiState.value
        assertFalse(state.isRubricFixed)
        assertNull(state.fixedRubric)
        assertEquals(
            listOf(
                EvaluationRubricOption("blank", ""),
                EvaluationRubricOption("a", "Oral exam 2"),
                EvaluationRubricOption("b", "Oral exam 10", "Spanish"),
            ),
            state.rubricOptions,
        )
        assertEquals(1, state.classOptions.size)

        storedRubrics.value = persistentListOf()
        runCurrent()
        assertTrue(sut.uiState.value.rubricOptions.isEmpty())
        assertFalse(sut.uiState.value.isLoading)
    }

    /** One without scale or levels could never be graded. The usable one is not the first. */
    @Test
    fun freeRubric_offersOnlyRubricsThatCanBeUsed() = runTest {
        val unusable = listOf(
            rubric.copy(id = "no-scale", name = "A", gradeScaleId = "deleted"),
            rubric.copy(id = "no-levels", name = "B", levelMode = LevelMode.Custom(persistentListOf())),
        )
        storedRubrics.value = (unusable + rubric + rubric.copy(id = "no-scale-2", gradeScaleId = "")).toImmutableList()
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubricId = null))
        runCurrent()
        assertEquals(listOf("r1"), sut.uiState.value.rubricOptions.map { it.rubricId })
        assertTrue(sut.uiState.value.canCreate(chosenRubricId = "r1", classId = "9b"))

        storedScales.value = persistentListOf()
        runCurrent()
        assertTrue(sut.uiState.value.rubricOptions.isEmpty())
        assertFalse(sut.uiState.value.canCreate(chosenRubricId = "r1", classId = "9b"), "its scale was deleted while the form was open")
        assertTrue(sut.uiState.value.hasSavedRubrics)

        storedRubrics.value = persistentListOf(rubric.copy(isDraft = true))
        runCurrent()
        assertFalse(sut.uiState.value.hasSavedRubrics)
    }

    @Test
    fun create_usesTheChosenRubric_onlyWhenNoneIsFixed() = runTest {
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubricId = null))
        sut.sendCommand(NewEvaluationCommand.Create("A", "9b", chosenRubricId = "r7"))
        runCurrent()
        sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
        sut.sendCommand(NewEvaluationCommand.Create("B", "9b", chosenRubricId = "r7"))
        runCurrent()
        assertEquals(listOf("r7", "r1"), creations.map { it.rubricId })
    }

    @Test
    fun create_withoutARubric_writesNothing_andDoesNotBlock() = runTest {
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubricId = null))
        sut.sendCommand(NewEvaluationCommand.Create("A", "9b"))
        runCurrent()
        assertTrue(creations.isEmpty())
        assertFalse(sut.uiState.value.isCreating)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun create_storesTrimmedNameAndClass_emitsFirstStudentAtoZ() = runTest {
        val gate = CompletableDeferred<Unit>().also { upsertGate = it }
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(NewEvaluationCommand.Create("  Spanish oral exam ", "9b"))
        runCurrent()
        assertTrue(sut.uiState.value.isCreating)
        assertFalse(sut.uiState.value.canCreate(chosenRubricId = null, classId = "9b"))

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(Evaluation(id = "", rubricId = "r1", name = "Spanish oral exam", classId = "9b")), creations)
        assertEquals(listOf<NewEvaluationUIEvent>(NewEvaluationUIEvent.Created("gen-1", firstStudentId = "s1")), events)
        assertFalse(sut.uiState.value.isCreating)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun create_failure_showsSnackbar_andNoEvent() = runTest {
        upsertResult = None
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(NewEvaluationCommand.Create("Spanish oral exam", "9b"))
        runCurrent()
        assertEquals(listOf(Res.string.rubric_evaluation_create_failed), snackbars)
        assertTrue(events.isEmpty())
        assertFalse(sut.uiState.value.isCreating)

        upsertResult = Some("gen-2")
        sut.sendCommand(NewEvaluationCommand.Create("Spanish oral exam", "9b"))
        runCurrent()
        assertEquals(listOf<NewEvaluationUIEvent>(NewEvaluationUIEvent.Created("gen-2", firstStudentId = "s1")), events)
    }

    @Test
    fun create_doubleTapInSameFrame_writesOnce() = runTest {
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(NewEvaluationCommand.Create("Spanish oral exam", "9b"))
        sut.sendCommand(NewEvaluationCommand.Create("Spanish oral exam", "9b"))
        runCurrent()
        assertEquals(1, creations.size)
        assertEquals(1, events.size)
    }

    @Test
    fun create_beforeLoad_isIgnored() = runTest {
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Create("Spanish oral exam", "9b"))
        runCurrent()
        assertTrue(creations.isEmpty())
        assertFalse(sut.uiState.value.isCreating)
    }

    @Test
    fun create_emptyClass_hasNoFirstStudent() = runTest {
        createdEvaluation = flowOf(evaluation.copy(id = "gen-1", students = persistentListOf()))
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(NewEvaluationCommand.Create("", "9b"))
        runCurrent()
        assertEquals(listOf<NewEvaluationUIEvent>(NewEvaluationUIEvent.Created("gen-1", firstStudentId = null)), events)
    }

    @Test
    fun create_rosterNeverArrives_opensTheEvaluationAfterFiveSeconds() = runTest {
        createdEvaluation = MutableStateFlow(null)
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(NewEvaluationCommand.Create("Spanish oral exam", "9b"))
        advanceTimeBy(4_999)
        assertTrue(events.isEmpty())
        assertTrue(sut.uiState.value.isCreating)

        advanceTimeBy(2)
        assertEquals(listOf<NewEvaluationUIEvent>(NewEvaluationUIEvent.Created("gen-1", firstStudentId = null)), events)
        assertFalse(sut.uiState.value.isCreating)
    }

    @Test
    fun classOptions_dropArchived_keepOrder_andFollowTheClasses() = runTest {
        val sut = createSut()
        sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
        runCurrent()
        assertEquals(
            listOf(EvaluationClassOption("9b", "9b", persistentListOf("Paul Schneider", "Anna Becker"))),
            sut.uiState.value.classOptions,
        )

        storedClasses.value = persistentListOf(summary("blank", "", archived = false), summary("9b", "9b", archived = false, anna))
        runCurrent()
        val options = sut.uiState.value.classOptions
        assertEquals(listOf("blank", "9b"), options.map { it.classId })
        assertEquals(listOf(true, false), options.map { it.isNameMissing })
        assertEquals(listOf(0, 1), options.map { it.studentCount })
    }

    /** An app switch of more than the 5 s stop timeout must not show Loading again. */
    @Test
    fun uiState_resubscribedAfterLongBackground_startsWithTheLastState() = runTest {
        val sut = createSut(keepSubscribed = false)
        sut.sendCommand(NewEvaluationCommand.Load(rubric.id))
        val firstVisit = backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        val shown = sut.uiState.value
        assertEquals(1, shown.classOptions.size)
        firstVisit.cancel()
        advanceTimeBy(11_000)
        runCurrent()

        val seenAgain = mutableListOf<NewEvaluationUIState>()
        backgroundScope.launch { sut.uiState.collect { seenAgain += it } }
        runCurrent()
        assertEquals(listOf(shown), seenAgain)
    }
}

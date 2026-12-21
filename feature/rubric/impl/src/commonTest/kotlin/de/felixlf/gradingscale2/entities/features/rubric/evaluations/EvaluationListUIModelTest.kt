package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_create_failed
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.results
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures.rubric
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class EvaluationListUIModelTest {
    private val storedRubric = MutableStateFlow<Rubric?>(rubric)
    private val storedEvaluations = MutableStateFlow<ImmutableList<Evaluation>>(persistentListOf(evaluation))
    private var rubricSubscriptions = 0
    private val creations = mutableListOf<Triple<String, String, String>>()
    private var upsertResult: Option<String> = Some("gen-1")
    private var upsertGate: CompletableDeferred<Unit>? = null
    private val snackbars = mutableListOf<StringResource>()
    private val events = mutableListOf<EvaluationListUIEvent>()

    private fun TestScope.createSut(keepSubscribed: Boolean = true): EvaluationListUIModelImpl {
        val sut = EvaluationListUIModelImpl(
            scope = backgroundScope,
            getRubric = { id ->
                rubricSubscriptions++
                if (id == rubric.id) storedRubric else flowOf(null)
            },
            getEvaluationsForRubric = { storedEvaluations },
            getEvaluationResults = { id -> flowOf(if (id == evaluation.id) results() else null) },
            createEvaluationForGroup = { rubricId, name, groupName ->
                upsertGate?.await()
                creations += Triple(rubricId, name, groupName)
                upsertResult
            },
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
            assertEquals(listOf(EvaluationListItem("e1", "Spanish oral exam", "9b", 4, 2, "s1")), loaded.items)

            storedEvaluations.value = persistentListOf()
            assertTrue(awaitItem().isEmpty)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun list_missingRubric_isMissing() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.Load(rubric.id))
        runCurrent()
        storedRubric.value = null
        runCurrent()
        val state = sut.uiState.value
        assertTrue(state.isMissing)
        assertFalse(state.isLoading)
        assertFalse(state.isEmpty)
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun list_repeatedLoadWithSameId_doesNotResubscribe() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(EvaluationListCommand.Load(rubric.id))
        runCurrent()
        assertEquals(1, rubricSubscriptions)
    }

    @Test
    fun create_trimsAndEmitsCreated() = runTest {
        val gate = CompletableDeferred<Unit>().also { upsertGate = it }
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(EvaluationListCommand.Create("  Spanish oral exam ", " 9b "))
        runCurrent()
        assertTrue(sut.uiState.value.isCreating)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(Triple("r1", "Spanish oral exam", "9b")), creations)
        assertEquals(listOf<EvaluationListUIEvent>(EvaluationListUIEvent.Created("gen-1")), events)
        assertFalse(sut.uiState.value.isCreating)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun create_failure_showsSnackbar_andNoEvent() = runTest {
        upsertResult = None
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(EvaluationListCommand.Create("Spanish oral exam", ""))
        runCurrent()
        assertEquals(listOf(Res.string.rubric_evaluation_create_failed), snackbars)
        assertTrue(events.isEmpty())
        assertFalse(sut.uiState.value.isCreating)

        upsertResult = Some("gen-2")
        sut.sendCommand(EvaluationListCommand.Create("Spanish oral exam", ""))
        runCurrent()
        assertEquals(listOf<EvaluationListUIEvent>(EvaluationListUIEvent.Created("gen-2")), events)
    }

    @Test
    fun create_doubleTapInSameFrame_writesOnce() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.Load(rubric.id))
        runCurrent()
        sut.sendCommand(EvaluationListCommand.Create("Spanish oral exam", "9b"))
        sut.sendCommand(EvaluationListCommand.Create("Spanish oral exam", "9b"))
        runCurrent()
        assertEquals(1, creations.size)
        assertEquals(1, events.size)
    }

    @Test
    fun create_beforeLoad_isIgnored() = runTest {
        val sut = createSut()
        sut.sendCommand(EvaluationListCommand.Create("Spanish oral exam", "9b"))
        runCurrent()
        assertTrue(creations.isEmpty())
        assertFalse(sut.uiState.value.isCreating)
    }
}

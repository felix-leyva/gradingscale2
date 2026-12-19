package de.felixlf.gradingscale2.entities.features.rubric.wizard

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_draft_saved_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_save_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_saved_snackbar
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.gradeKey
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.nds
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.oralExam
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.scales
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class CreateRubricUIModelTest {
    private class SavedCall(val rubric: Rubric, val isDraft: Boolean)

    private val upserts = mutableListOf<SavedCall>()
    private val snackbars = mutableListOf<StringResource>()
    private var upsertResult: Option<String> = Some("r1")
    private val upsertGate = CompletableDeferred<Unit>().apply { complete(Unit) }

    /** Subscribed like the screen, so the scale source is active and sendCommand sees the loaded scales. */
    private fun TestScope.createSut(
        lastSelectedId: String? = grundschule.id,
        gate: CompletableDeferred<Unit> = upsertGate,
    ): CreateRubricUIModelImpl {
        val sut = CreateRubricUIModelImpl(
            scope = backgroundScope,
            getAllGradeScales = { flowOf(scales) },
            getLastSelectedGradeScaleId = { lastSelectedId },
            upsertRubric = { rubric, isDraft ->
                gate.await()
                upserts += SavedCall(rubric, isDraft)
                upsertResult
            },
            showSnackbar = { message, _, _ ->
                snackbars += message
                ShowSnackbarUseCase.SnackbarResult.Dismissed
            },
        )
        backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        return sut
    }

    private fun CreateRubricUIModelImpl.walkToReview() {
        sendCommand(CreateRubricCommand.SetName("Oral exam"))
        sendCommand(CreateRubricCommand.UpdateCriteria(oralExam))
        repeat(4) { sendCommand(CreateRubricCommand.Next) }
    }

    @Test
    fun uiModel_initialStateSeedsLastSelectedScaleAndReflectsEditsSynchronously() = runTest {
        val sut = createSut(lastSelectedId = kmk.id)
        assertEquals(kmk, sut.uiState.value.gradeScale)
        assertFalse(sut.uiState.value.isLoading)
        sut.sendCommand(CreateRubricCommand.SetName("Oral exam"))
        sut.sendCommand(CreateRubricCommand.UpdateCriteria(oralExam))
        runCurrent()
        assertEquals("Oral exam", sut.uiState.value.name)
        assertEquals(oralExam, sut.uiState.value.criteria)
    }

    @Test
    fun uiModel_saveSuccessUpsertsOnceAndEmitsRubricSavedAfterSnackbar() = runTest {
        val gate = CompletableDeferred<Unit>()
        val sut = createSut(gate = gate)
        sut.walkToReview()
        runCurrent()
        assertEquals(WizardStep.Review, sut.uiState.value.step)
        sut.eventFlow().test {
            sut.sendCommand(CreateRubricCommand.Next)
            sut.sendCommand(CreateRubricCommand.Next)
            runCurrent()
            assertTrue(sut.uiState.value.isSaving)
            gate.complete(Unit)
            assertEquals(CreateRubricUIEvent.RubricSaved("r1"), awaitItem())
            assertEquals(listOf(Res.string.rubric_wizard_saved_snackbar), snackbars)
            expectNoEvents()
        }
        val call = upserts.single()
        assertFalse(call.isDraft)
        assertFalse(call.rubric.isDraft)
        assertEquals(grundschule.id, call.rubric.gradeScaleId)
        assertEquals("Oral exam", call.rubric.name)
    }

    @Test
    fun uiModel_saveFailureStaysWithFailureSnackbar() = runTest {
        upsertResult = None
        val sut = createSut()
        sut.walkToReview()
        sut.eventFlow().test {
            sut.sendCommand(CreateRubricCommand.Next)
            runCurrent()
            expectNoEvents()
        }
        assertFalse(sut.uiState.value.isSaving)
        assertEquals(WizardStep.Review, sut.uiState.value.step)
        assertEquals(listOf(Res.string.rubric_wizard_save_failed_snackbar), snackbars)
        assertEquals(1, upserts.size)
    }

    @Test
    fun uiModel_saveDraftStoresDraftAndCloses() = runTest {
        val sut = createSut()
        sut.sendCommand(CreateRubricCommand.SetName("Essay"))
        sut.eventFlow().test {
            sut.sendCommand(CreateRubricCommand.SaveDraft)
            assertEquals(CreateRubricUIEvent.Closed, awaitItem())
            assertEquals(listOf(Res.string.rubric_wizard_draft_saved_snackbar), snackbars)
        }
        val call = upserts.single()
        assertTrue(call.isDraft)
        assertTrue(call.rubric.isDraft)
    }

    @Test
    fun uiModel_discardClosesWithoutWriting() = runTest {
        val sut = createSut()
        sut.sendCommand(CreateRubricCommand.SetName("Essay"))
        sut.eventFlow().test {
            sut.sendCommand(CreateRubricCommand.RequestClose)
            runCurrent()
            assertTrue(sut.uiState.value.isLeaveDialogOpen)
            sut.sendCommand(CreateRubricCommand.Discard)
            assertEquals(CreateRubricUIEvent.Closed, awaitItem())
        }
        assertTrue(upserts.isEmpty())
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun uiModel_fillInEmitsFocusDescriptor() = runTest {
        val sut = createSut()
        sut.walkToReview()
        sut.eventFlow().test {
            sut.sendCommand(CreateRubricCommand.FillIn)
            assertEquals(CreateRubricUIEvent.FocusDescriptor(DescriptorCell("range", gradeKey(1))), awaitItem())
        }
        runCurrent()
        assertEquals(WizardStep.Descriptors, sut.uiState.value.step)
    }

    @Test
    fun uiModel_selectGradeScaleMapsDescriptors() = runTest {
        val sut = createSut()
        sut.sendCommand(CreateRubricCommand.UpdateCriteria(oralExam))
        sut.sendCommand(CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", gradeKey(1), "Fluent")))
        sut.sendCommand(CreateRubricCommand.SelectGradeScale(nds.id))
        runCurrent()
        val state = sut.uiState.value
        assertEquals(nds, state.gradeScale)
        val activeKeys = state.levels.map { it.key }.toSet()
        val active = state.descriptors.filter { it.levelKey in activeKeys && it.text.isNotBlank() }
        assertEquals(listOf(DescriptorEdit("exec", "nds-1", "Fluent")), active.map { DescriptorEdit(it.criterionId, it.levelKey, it.text) })
        assertFalse(DescriptorCell("exec", "nds-1") in state.emptyDescriptorCells)
    }
}

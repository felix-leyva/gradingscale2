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
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import kotlinx.collections.immutable.persistentListOf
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
        restored: WizardSnapshot? = null,
    ): CreateRubricUIModelImpl {
        val sut = createUnobservedSut(lastSelectedId, gate, restored)
        backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        return sut
    }

    private fun TestScope.createUnobservedSut(
        lastSelectedId: String? = grundschule.id,
        gate: CompletableDeferred<Unit> = upsertGate,
        restored: WizardSnapshot? = null,
    ): CreateRubricUIModelImpl = CreateRubricUIModelImpl(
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
        restored = restored,
    )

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

    /** Typed like a teacher does: thirds as weights, own levels, one descriptor on them, step 4. */
    private fun CreateRubricUIModelImpl.fillInToDescriptors() {
        sendCommand(CreateRubricCommand.SetName("Oral exam"))
        sendCommand(CreateRubricCommand.SetSubject("Spanish"))
        sendCommand(CreateRubricCommand.SelectGradeScale(kmk.id))
        sendCommand(CreateRubricCommand.UpdateCriteria(threeThirds))
        sendCommand(CreateRubricCommand.UpdateLevels(customLevels))
        sendCommand(CreateRubricCommand.EditDescriptor(DescriptorEdit("b", customLevels.customLevels!![1].id, "Mostly fluent")))
        repeat(3) { sendCommand(CreateRubricCommand.Next) }
    }

    @Test
    fun snapshot_roundTripBringsBackEverythingEntered() = runTest {
        val before = createSut()
        before.fillInToDescriptors()
        runCurrent()
        val snapshot = assertNotNull(before.snapshot())

        val after = createSut(restored = WizardSnapshotCodec.decode(assertNotNull(WizardSnapshotCodec.encode(snapshot))))

        assertEquals(before.uiState.value, after.uiState.value)
        val state = after.uiState.value
        assertEquals(WizardStep.Descriptors, state.step)
        assertEquals("Oral exam", state.name)
        assertEquals("Spanish", state.subject)
        assertEquals(kmk, state.gradeScale)
        assertEquals(customLevels, state.levelsDraft)
        assertEquals(listOf("Mostly fluent"), state.descriptors.map { it.text })
        assertEquals(threeThirds.map { it.weight.toRawBits() }, state.criteria.map { it.weight.toRawBits() })
        assertEquals(snapshot, after.snapshot())
    }

    @Test
    fun snapshot_isInTheFirstStateBeforeAnyoneObserves() = runTest {
        val before = createSut()
        before.fillInToDescriptors()

        val firstState = createUnobservedSut(restored = before.snapshot()).uiState.value

        assertEquals("Oral exam", firstState.name)
        assertEquals(WizardStep.Descriptors, firstState.step)
        assertEquals(threeThirds, firstState.criteria)
        assertTrue(firstState.isLoading)
    }

    @Test
    fun snapshot_isNullWhileNothingIsEntered() = runTest {
        val sut = createSut(lastSelectedId = kmk.id)
        assertNull(sut.snapshot())
        // What the Levels step does by itself for a scale with many grades is no input of the teacher.
        repeat(2) { sut.sendCommand(CreateRubricCommand.Next) }
        sut.sendCommand(CreateRubricCommand.UpdateLevels(LevelsDraft().withSuggestion(kmk) { it.name }))
        assertNull(sut.snapshot())

        sut.sendCommand(CreateRubricCommand.SetName("E"))
        assertEquals("E", sut.snapshot()?.draft?.rubric?.name)
        assertEquals(WizardStep.Levels, sut.snapshot()?.step)
        sut.sendCommand(CreateRubricCommand.SetName(""))
        assertNull(sut.snapshot())
    }

    @Test
    fun snapshot_isNullOnceTheRubricIsSavedButKeptWhileSaving() = runTest {
        listOf(CreateRubricCommand.Next, CreateRubricCommand.SaveDraft).forEach { saveCommand ->
            val gate = CompletableDeferred<Unit>()
            val sut = createSut(gate = gate)
            sut.walkToReview()
            sut.sendCommand(saveCommand)
            runCurrent()
            assertTrue(sut.uiState.value.isSaving)
            assertEquals("Oral exam", sut.snapshot()?.draft?.rubric?.name)

            gate.complete(Unit)
            runCurrent()

            assertNull(sut.snapshot(), "after $saveCommand")
        }
    }

    @Test
    fun snapshot_isKeptWhenSavingFails() = runTest {
        upsertResult = None
        val sut = createSut()
        sut.walkToReview()
        sut.sendCommand(CreateRubricCommand.Next)
        runCurrent()

        assertEquals(WizardStep.Review, sut.snapshot()?.step)
    }

    @Test
    fun snapshot_isNullOnceDiscardedButKeptWhileTheLeaveDialogAsks() = runTest {
        val sut = createSut()
        sut.sendCommand(CreateRubricCommand.SetName("Essay"))
        sut.sendCommand(CreateRubricCommand.RequestClose)
        val restored = createSut(restored = assertNotNull(sut.snapshot()))
        assertFalse(restored.uiState.value.isLeaveDialogOpen)

        sut.sendCommand(CreateRubricCommand.Discard)

        assertNull(sut.snapshot())
    }

    private companion object {
        val threeThirds = persistentListOf(
            Criterion(id = "a", name = "Range", weight = 1.0 / 3),
            Criterion(id = "b", name = "Fluency", weight = 1.0 / 3),
            Criterion(id = "c", name = "", weight = 1.0 / 3),
        )
        val customLevels = LevelsDraft(
            modeChoice = LevelModeChoice.Custom,
            customLevels = persistentListOf(
                CustomLevel(id = "top", name = "Top", startPercent = 2.0 / 3),
                CustomLevel(id = "middle", name = "Middle", startPercent = 1.0 / 3),
                CustomLevel(id = "low", name = "Low", startPercent = 0.0),
            ),
        )
    }
}

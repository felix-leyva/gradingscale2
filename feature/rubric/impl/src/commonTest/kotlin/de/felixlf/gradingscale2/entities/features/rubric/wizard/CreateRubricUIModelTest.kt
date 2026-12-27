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
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsDraftReducer
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsStepCommand
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
    private val storedScales = MutableStateFlow<ImmutableList<GradeScale>>(scales)

    /** What Grades List remembers: every scale the teacher looks at there. */
    private var lastSelectedScaleId: String? = null
    private var screen: Job? = null
    private var beforeScales: suspend () -> Unit = {}

    /** Subscribed like the screen, so the scale source is active and sendCommand sees the loaded scales. */
    private fun TestScope.createSut(
        lastSelectedId: String? = grundschule.id,
        gate: CompletableDeferred<Unit> = upsertGate,
        restored: WizardSnapshot? = null,
    ): CreateRubricUIModelImpl {
        val sut = createUnobservedSut(lastSelectedId, gate, restored)
        show(sut)
        return sut
    }

    private fun TestScope.show(sut: CreateRubricUIModelImpl) {
        screen = backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
    }

    /** Another tab is open for [millis]; the wizard's ViewModel lives on, but nobody collects its state. */
    private fun TestScope.hideFor(millis: Long, meanwhile: () -> Unit) {
        screen?.cancel()
        meanwhile()
        advanceTimeBy(millis)
        runCurrent()
    }

    private fun TestScope.createUnobservedSut(
        lastSelectedId: String? = grundschule.id,
        gate: CompletableDeferred<Unit> = upsertGate,
        restored: WizardSnapshot? = null,
    ): CreateRubricUIModelImpl {
        lastSelectedScaleId = lastSelectedId
        return CreateRubricUIModelImpl(
            scope = backgroundScope,
            getAllGradeScales = { storedScales.onStart { beforeScales() } },
            getLastSelectedGradeScaleId = { lastSelectedScaleId },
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

    /** Step 4 with one descriptor on Grundschule, which the teacher never picked: it was the last selected scale. */
    private fun CreateRubricUIModelImpl.describeOnTheProposedScale() {
        sendCommand(CreateRubricCommand.SetName("Oral exam"))
        sendCommand(CreateRubricCommand.UpdateCriteria(oralExam))
        repeat(3) { sendCommand(CreateRubricCommand.Next) }
        sendCommand(CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", gradeKey(1), "Fluent")))
    }

    @Test
    fun hidden11Seconds_anotherScaleLastSelected_keepsScaleAndDescriptor() = keepsScaleWhenHiddenFor(11_000)

    @Test
    fun hidden9Seconds_anotherScaleLastSelected_keepsScaleAndDescriptor() = keepsScaleWhenHiddenFor(9_000)

    private fun keepsScaleWhenHiddenFor(millis: Long) = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeOnTheProposedScale()
        runCurrent()

        hideFor(millis) { lastSelectedScaleId = nds.id }
        show(sut)

        assertEquals(grundschule, sut.uiState.value.gradeScale)
        assertEquals(WizardStep.Descriptors, sut.uiState.value.step)
        sut.sendCommand(CreateRubricCommand.SaveDraft)
        runCurrent()
        val saved = upserts.single().rubric
        assertEquals(grundschule.id, saved.gradeScaleId)
        assertEquals(listOf("Fluent"), saved.descriptors.map { it.text })
    }

    @Test
    fun restoredFromSnapshot_anotherScaleLastSelected_keepsScaleAndDescriptor() = runTest {
        val before = createSut(lastSelectedId = grundschule.id)
        before.describeOnTheProposedScale()
        val text = assertNotNull(WizardSnapshotCodec.encode(assertNotNull(before.snapshot())))

        val after = createSut(lastSelectedId = nds.id, restored = WizardSnapshotCodec.decode(text))

        assertEquals(grundschule, after.uiState.value.gradeScale)
        assertEquals(WizardStep.Descriptors, after.uiState.value.step)
        after.sendCommand(CreateRubricCommand.SaveDraft)
        runCurrent()
        assertEquals(listOf("Fluent"), upserts.single().rubric.descriptors.map { it.text })
    }

    @Test
    fun hidden_scalePickedByHand_isKept() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.sendCommand(CreateRubricCommand.SelectGradeScale(kmk.id))

        hideFor(11_000) { lastSelectedScaleId = nds.id }
        show(sut)

        assertEquals(kmk, sut.uiState.value.gradeScale)
        assertEquals(kmk, sut.snapshot()?.fixedScale)
    }

    /** The Levels step suggests levels for KMK by itself. That is no input, so nothing is fixed and nothing is asked. */
    @Test
    fun hidden_untouchedWizard_followsTheLastSelectedScaleAndClosesWithoutAQuestion() = runTest {
        val sut = createSut(lastSelectedId = kmk.id)
        repeat(2) { sut.sendCommand(CreateRubricCommand.Next) }
        sut.sendCommand(CreateRubricCommand.UpdateLevels(LevelsDraft().withSuggestion(kmk) { it.name }))

        hideFor(11_000) { lastSelectedScaleId = nds.id }
        show(sut)

        assertEquals(nds, sut.uiState.value.gradeScale)
        assertNull(sut.snapshot())
        sut.eventFlow().test {
            sut.sendCommand(CreateRubricCommand.RequestClose)
            assertEquals(CreateRubricUIEvent.Closed, awaitItem())
        }
    }

    @Test
    fun hidden_somethingEnteredBeforeTheScalesWereLoaded_keepsTheScale() = runTest {
        val loadedScales = storedScales.value
        val scalesLoaded = CompletableDeferred<Unit>()
        beforeScales = { scalesLoaded.await() }
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.sendCommand(CreateRubricCommand.SetName("Essay"))
        assertNull(sut.uiState.value.gradeScale)
        scalesLoaded.complete(Unit)
        runCurrent()
        assertEquals(loadedScales, sut.uiState.value.gradeScales)

        hideFor(11_000) { lastSelectedScaleId = nds.id }
        show(sut)

        assertEquals(grundschule, sut.uiState.value.gradeScale)
    }

    /** Clearing the name to type another one must not swap the scale under the teacher's hands. */
    @Test
    fun hidden_thenNameCleared_keepsTheScale() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.sendCommand(CreateRubricCommand.SetName("Essay"))
        hideFor(11_000) { lastSelectedScaleId = nds.id }
        show(sut)

        sut.sendCommand(CreateRubricCommand.SetName(""))
        runCurrent()

        assertEquals(grundschule, sut.uiState.value.gradeScale)
        assertNull(sut.snapshot())
    }

    @Test
    fun hidden_scaleChangedInGradesList_isUsedWithItsNewValuesAndCopied() = runTest {
        val changed = grundschule.copy(gradeScaleName = "Grundschule, new", totalPoints = 50.0)
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeOnTheProposedScale()

        hideFor(1_000) { storedScales.value = persistentListOf(kmk, changed, nds) }
        show(sut)

        assertEquals(changed, sut.uiState.value.gradeScale)
        assertEquals(changed, sut.snapshot()?.fixedScale)
        assertEquals(WizardStep.Descriptors, sut.uiState.value.step)
    }

    @Test
    fun scaleDeletedWhileHidden_asksForAnotherOneAndKeepsEverything() = runTest {
        listOf(1_000L, 11_000L).forEach { hiddenMillis ->
            storedScales.value = persistentListOf(kmk, grundschule, nds)
            val sut = createSut(lastSelectedId = grundschule.id)
            sut.sendCommand(CreateRubricCommand.SetSubject("Spanish"))
            sut.describeOnTheProposedScale()
            hideFor(hiddenMillis) { storedScales.value = persistentListOf(kmk, nds) }
            show(sut)

            val state = sut.uiState.value
            assertTrue(state.isGradeScaleDeleted)
            assertNull(state.gradeScale)
            assertEquals(WizardStep.Basics, state.step)
            assertFalse(state.canProceed)
            assertFalse(state.canSaveDraft)
            assertEquals(listOf("Oral exam", "Spanish"), listOf(state.name, state.subject))
            assertEquals(oralExam, state.criteria)
            assertEquals(listOf("Fluent"), state.descriptors.map { it.text })

            sut.sendCommand(CreateRubricCommand.Next)
            sut.sendCommand(CreateRubricCommand.SaveDraft)
            runCurrent()
            assertEquals(WizardStep.Basics, sut.uiState.value.step)
            assertTrue(upserts.isEmpty())

            sut.sendCommand(CreateRubricCommand.SelectGradeScale(nds.id))
            runCurrent()
            assertEquals(nds, sut.uiState.value.gradeScale)
            assertFalse(sut.uiState.value.isGradeScaleDeleted)
            assertTrue(sut.uiState.value.canProceed)
            assertTrue(sut.uiState.value.canSaveDraft)
            assertSavesFluentOn(sut, "nds-1")
        }
    }

    @Test
    fun scaleDeletedWhileTheProcessWasEnded_carriesTheDescriptorsOver() = runTest {
        val before = createSut(lastSelectedId = grundschule.id)
        before.describeOnTheProposedScale()
        val text = assertNotNull(WizardSnapshotCodec.encode(assertNotNull(before.snapshot())))
        storedScales.value = persistentListOf(kmk, nds)

        val after = createSut(lastSelectedId = kmk.id, restored = WizardSnapshotCodec.decode(text))

        assertTrue(after.uiState.value.isGradeScaleDeleted)
        assertEquals(WizardStep.Basics, after.uiState.value.step)
        after.sendCommand(CreateRubricCommand.SelectGradeScale(nds.id))
        assertSavesFluentOn(after, "nds-1")
    }

    @Test
    fun allScalesDeletedWhileHidden_keepsEverythingUntilThereIsANewOne() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeOnTheProposedScale()

        hideFor(11_000) { storedScales.value = persistentListOf() }
        show(sut)

        assertTrue(sut.uiState.value.isGradeScaleDeleted)
        assertTrue(sut.uiState.value.gradeScales.isEmpty())
        assertEquals(WizardStep.Basics, sut.uiState.value.step)
        assertFalse(sut.uiState.value.canProceed)
        assertFalse(sut.uiState.value.canSaveDraft)

        storedScales.value = persistentListOf(nds)
        runCurrent()
        assertTrue(sut.uiState.value.isGradeScaleDeleted)
        sut.sendCommand(CreateRubricCommand.SelectGradeScale(nds.id))
        assertSavesFluentOn(sut, "nds-1")
    }

    /** What the screen does as soon as a scale with more than 7 grades has no levels yet. */
    private fun TestScope.suggestLevels(sut: CreateRubricUIModelImpl) {
        runCurrent()
        val state = sut.uiState.value
        val scale = assertNotNull(state.gradeScale)
        assertTrue(state.levelsDraft.needsSuggestion(scale))
        sut.sendCommand(CreateRubricCommand.UpdateLevels(state.levelsDraft.withSuggestion(scale) { it.name }))
    }

    private fun CreateRubricUIModelImpl.describeGrade2() {
        describeOnTheProposedScale()
        sendCommand(CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", gradeKey(1), "")))
        sendCommand(CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", gradeKey(2), "Fluent")))
    }

    /** L1 of the suggestion for KMK is 80-100 %, its middle lies in grade 2 of Grundschule. */
    private fun TestScope.assertSavesFluentOnSuggestedLevel(sut: CreateRubricUIModelImpl) {
        sut.sendCommand(CreateRubricCommand.SaveDraft)
        runCurrent()
        val saved = upserts.single().rubric
        assertEquals(kmk.id, saved.gradeScaleId)
        assertEquals(listOf("L1" to "Fluent"), saved.descriptors.map { it.levelKey to it.text })
    }

    @Test
    fun scaleDeleted_thenScaleWithManyGradesPicked_carriesTheDescriptorsToTheSuggestedLevels() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeGrade2()
        hideFor(11_000) { storedScales.value = persistentListOf(nds, kmk) }
        show(sut)

        sut.sendCommand(CreateRubricCommand.SelectGradeScale(kmk.id))
        suggestLevels(sut)

        assertSavesFluentOnSuggestedLevel(sut)
    }

    @Test
    fun processEndedBetweenPickAndSuggestion_carriesTheDescriptorsToTheSuggestedLevels() = runTest {
        val before = createSut(lastSelectedId = grundschule.id)
        before.describeGrade2()
        hideFor(11_000) { storedScales.value = persistentListOf(nds, kmk) }
        show(before)
        before.sendCommand(CreateRubricCommand.SelectGradeScale(kmk.id))
        val text = assertNotNull(WizardSnapshotCodec.encode(assertNotNull(before.snapshot())))

        val after = createSut(lastSelectedId = nds.id, restored = WizardSnapshotCodec.decode(text))
        suggestLevels(after)

        assertSavesFluentOnSuggestedLevel(after)
    }

    @Test
    fun scaleWithManyGradesPickedByHand_carriesTheDescriptorsToTheSuggestedLevels() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeGrade2()

        sut.sendCommand(CreateRubricCommand.SelectGradeScale(kmk.id))
        suggestLevels(sut)

        assertSavesFluentOnSuggestedLevel(sut)
    }

    /** #76, first way: the texts of grades 1 and 4 reach no suggested level of KMK by themselves. */
    @Test
    fun scaleWithManyGradesPicked_savesEveryDescriptor() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeEveryGrade()

        sut.eventFlow().test {
            sut.sendCommand(CreateRubricCommand.SelectGradeScale(kmk.id))
            suggestLevels(sut)
            assertEquals(CreateRubricUIEvent.DescriptorsMoved(ScaleChangeOutcome.DescriptorsJoined(2)), awaitItem())
            expectNoEvents()
        }
        sut.sendCommand(CreateRubricCommand.SaveDraft)
        runCurrent()

        assertEquals(
            listOf("L1" to "Text 1\n\nText 2", "L2" to "Text 3", "L3" to "Text 4\n\nText 5", "L4" to "Text 6"),
            upserts.single().rubric.descriptors.filter { it.levelKey.startsWith("L") }.map { it.levelKey to it.text },
        )
    }

    /** A scale with 1, 2 or 3 grades gives only as many levels; the texts of the others are joined, and that is said. */
    @Test
    fun customLevelsOnAScaleWithFewGrades_saveEveryDescriptor() = runTest {
        listOf(1, 2, 3).forEach { gradeCount ->
            upserts.clear()
            val evenGrades = kmk.grades.take(gradeCount)
                .mapIndexed { index, grade -> grade.copy(percentage = (gradeCount - 1 - index) / gradeCount.toDouble()) }
            val small = kmk.copy(id = "small", gradeScaleName = "Small", grades = evenGrades.toPersistentList())
            storedScales.value = persistentListOf(kmk, small)
            val sut = createSut(lastSelectedId = kmk.id)
            sut.sendCommand(CreateRubricCommand.UpdateCriteria(oralExam))
            val custom = LevelsDraft(modeChoice = LevelModeChoice.Custom)
            sut.sendCommand(CreateRubricCommand.UpdateLevels(custom.withSuggestion(kmk) { it.name }))
            (1..4).forEach { sut.sendCommand(CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", "L$it", "Text $it"))) }

            sut.eventFlow().test {
                sut.sendCommand(CreateRubricCommand.SelectGradeScale(small.id))
                suggestLevels(sut)
                val joined = ScaleChangeOutcome.DescriptorsJoined(4 - gradeCount)
                assertEquals(CreateRubricUIEvent.DescriptorsMoved(joined), awaitItem())
                expectNoEvents()
            }
            sut.sendCommand(CreateRubricCommand.SaveDraft)
            runCurrent()

            val saved = upserts.single().rubric.descriptors
            assertEquals(gradeCount, saved.size)
            assertEquals((1..4).map { "Text $it" }, saved.flatMap { it.text.split("\n\n") }, "$gradeCount grades")
        }
    }

    private fun CreateRubricUIModelImpl.describeEveryGrade() {
        describeOnTheProposedScale()
        (1..6).forEach { grade -> sendCommand(CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", gradeKey(grade), "Text $grade"))) }
    }

    /** The switch of step 3, and what the screen does by itself when the levels are still missing then. */
    private fun TestScope.chooseMode(sut: CreateRubricUIModelImpl, mode: LevelModeChoice) {
        val state = sut.uiState.value
        val levels = LevelsDraftReducer.reduce(
            draft = state.levelsDraft,
            command = LevelsStepCommand.SelectMode(mode),
            gradeScale = assertNotNull(state.gradeScale),
            names = LevelsTestFixtures.names,
            createId = { error("no level is added") },
        )
        sut.sendCommand(CreateRubricCommand.UpdateLevels(levels))
        suggestMissingLevels(sut)
    }

    private fun TestScope.suggestMissingLevels(sut: CreateRubricUIModelImpl) {
        runCurrent()
        val state = sut.uiState.value
        if (state.levelsDraft.needsSuggestion(assertNotNull(state.gradeScale))) suggestLevels(sut)
        runCurrent()
    }

    /** What the descriptor step shows for Execution, from the best level to the weakest one. */
    private fun CreateRubricUIModelImpl.shownTexts(): List<String> = uiState.value.let { state ->
        state.levels.map { level ->
            state.descriptors.firstOrNull { it.criterionId == "exec" && it.levelKey == level.key }?.text.orEmpty()
        }
    }

    private fun CreateRubricUIModelImpl.write(levelKey: String, text: String) =
        sendCommand(CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", levelKey, text)))

    private val grades1To6 = (1..6).map { "Text $it" }

    /** The suggested levels of Grundschule are its grades 1 and 2, 3 and 4, 5, and 6. */
    private val onFourLevels = listOf("Text 1\n\nText 2", "Text 3\n\nText 4", "Text 5", "Text 6")

    /** #77 as in the ticket, with the message that some texts are together now. */
    @Test
    fun onePerGradeToCustomLevels_movesTheTexts_andSaysThatSomeWereJoined() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeEveryGrade()

        sut.eventFlow().test {
            chooseMode(sut, LevelModeChoice.Custom)
            val moved = CreateRubricUIEvent.DescriptorsMoved(ScaleChangeOutcome.DescriptorsJoined(2))
            assertEquals(moved, awaitItem())
            expectNoEvents()
        }

        assertEquals(onFourLevels, sut.shownTexts())
    }

    @Test
    fun onePerGradeToCustomLevels_savingKeepsTheTexts() = runTest {
        listOf(CreateRubricCommand.SaveDraft, CreateRubricCommand.Next).forEach { saveCommand ->
            upserts.clear()
            val sut = createSut(lastSelectedId = grundschule.id)
            sut.describeEveryGrade()
            chooseMode(sut, LevelModeChoice.Custom)
            sut.sendCommand(CreateRubricCommand.GoToStep(WizardStep.Review))

            sut.sendCommand(saveCommand)
            runCurrent()

            val saved = upserts.single().rubric
            assertEquals(listOf("L1", "L2", "L3", "L4"), (saved.levelMode as LevelMode.Custom).levels.map { it.id })
            assertEquals(listOf("L1", "L2", "L3", "L4").zip(onFourLevels), saved.descriptors.map { it.levelKey to it.text })
        }
    }

    @Test
    fun customLevelsBackToOnePerGrade_bringsTheOriginalsBack() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeEveryGrade()
        chooseMode(sut, LevelModeChoice.Custom)
        assertEquals(onFourLevels, sut.shownTexts())

        chooseMode(sut, LevelModeChoice.OnePerGrade)

        assertEquals(grades1To6, sut.shownTexts())
        sut.sendCommand(CreateRubricCommand.SaveDraft)
        runCurrent()
        assertEquals((1..6).map { gradeKey(it) to "Text $it" }, upserts.single().rubric.descriptors.map { it.levelKey to it.text })
    }

    @Test
    fun onePerGradeToCustomAndBack_withEditsInBetween_keepsEveryText() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeEveryGrade()

        // Edited here, so these texts are kept beside the originals.
        chooseMode(sut, LevelModeChoice.Custom)
        sut.write("L3", "Edited")
        chooseMode(sut, LevelModeChoice.OnePerGrade)
        assertEquals(grades1To6, sut.shownTexts())
        chooseMode(sut, LevelModeChoice.Custom)
        assertEquals(onFourLevels.take(2) + "Edited" + "Text 6", sut.shownTexts())
    }

    /** Nobody edited the custom levels, so they are made again from the texts as they are now. */
    @Test
    fun onePerGradeEditedBetweenTwoVisitsOfCustomLevels_showsTheNewText() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeEveryGrade()
        chooseMode(sut, LevelModeChoice.Custom)
        chooseMode(sut, LevelModeChoice.OnePerGrade)
        sut.write(gradeKey(5), "New 5")

        chooseMode(sut, LevelModeChoice.Custom)

        assertEquals(onFourLevels.take(2) + "New 5" + "Text 6", sut.shownTexts())
    }

    /** Two grades more, both above the 6: with 7 grades one per grade is still the default, with 8 it is custom levels. */
    private fun GradeScale.withGrade(id: String, percentage: Double) = copy(
        grades = grades.adding(grades[0].copy(namedGrade = id, percentage = percentage, uuid = id)),
    )

    private val sevenGrades = grundschule.withGrade(id = "7th", percentage = 0.1)
    private val eightGrades = sevenGrades.withGrade(id = "8th", percentage = 0.05)

    private fun showScale(scale: GradeScale) {
        storedScales.value = persistentListOf(kmk, scale, nds)
    }

    /** The wizard is open behind another tab, or the grade is added and the wizard then shown again. */
    @Test
    fun eighthGradeAddedInGradesList_movesTheTextsLikeTheTeachersOwnChange() = runTest {
        listOf(0L, 11_000L).forEach { hiddenMillis ->
            showScale(sevenGrades)
            val sut = createSut(lastSelectedId = grundschule.id)
            sut.describeEveryGrade()
            sut.write("7th", "Text 7")

            sut.eventFlow().test {
                if (hiddenMillis > 0) hideFor(hiddenMillis) { showScale(eightGrades) } else showScale(eightGrades)
                if (hiddenMillis > 0) show(sut)
                suggestMissingLevels(sut)
                val moved = awaitItem() as CreateRubricUIEvent.DescriptorsMoved
                assertEquals(ScaleChangeOutcome.DescriptorsJoined(3), moved.outcome)
                expectNoEvents()
            }

            val chosen = createSut(lastSelectedId = grundschule.id)
            chosen.sendCommand(CreateRubricCommand.UpdateCriteria(oralExam))
            chooseMode(chosen, LevelModeChoice.OnePerGrade)
            chosen.describeEveryGrade()
            chosen.write("7th", "Text 7")
            chooseMode(chosen, LevelModeChoice.Custom)
            assertEquals(chosen.shownTexts(), sut.shownTexts(), "hidden for $hiddenMillis")
            assertEquals((1..5).map { "Text $it" } + "Text 7" + "Text 6", sut.shownTexts().flatMap { it.split("\n\n") })
        }
    }

    @Test
    fun eighthGradeAdded_savingKeepsTheTexts_alsoBeforeTheLevelsAreSuggested() = runTest {
        listOf(false, true).forEach { hasLevels ->
            upserts.clear()
            showScale(sevenGrades)
            val sut = createSut(lastSelectedId = grundschule.id)
            sut.describeEveryGrade()
            showScale(eightGrades)
            runCurrent()
            if (hasLevels) suggestMissingLevels(sut)

            sut.sendCommand(CreateRubricCommand.SaveDraft)
            runCurrent()

            val saved = upserts.single().rubric
            assertEquals(hasLevels, saved.levelMode is LevelMode.Custom)
            assertEquals(grades1To6, saved.descriptors.flatMap { it.text.split("\n\n") }, "levels suggested: $hasLevels")
        }
    }

    @Test
    fun eighthGradeAddedAndRemovedAgain_bringsTheOriginalsBackAndLosesNoNewText() = runTest {
        showScale(sevenGrades)
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeEveryGrade()
        showScale(eightGrades)
        suggestMissingLevels(sut)
        val onlyOnLevels = DescriptorEdit("range", "L4", "New on the lowest level")
        sut.sendCommand(CreateRubricCommand.EditDescriptor(onlyOnLevels))

        // The message of the first change.
        sut.eventFlow().test {
            assertEquals(ScaleChangeOutcome.DescriptorsJoined(2), (awaitItem() as CreateRubricUIEvent.DescriptorsMoved).outcome)
        }
        sut.eventFlow().test {
            showScale(sevenGrades)
            suggestMissingLevels(sut)
            val moved = awaitItem() as CreateRubricUIEvent.DescriptorsMoved
            assertEquals(ScaleChangeOutcome.DescriptorsRestored, moved.outcome)
            expectNoEvents()
        }

        assertEquals((1..5).map { "Text $it" } + "" + "Text 6", sut.shownTexts())
        val shownKeys = sut.uiState.value.levels.map { it.key }
        val range = sut.uiState.value.descriptors.filter { it.criterionId == "range" && it.levelKey in shownKeys }
        assertEquals(setOf(onlyOnLevels.text), range.map { it.text }.toSet())

        // The levels of the first time are still there, so nothing is suggested, and the texts must move all the same.
        showScale(eightGrades)
        suggestMissingLevels(sut)
        assertEquals(grades1To6, sut.shownTexts().flatMap { it.split("\n\n") })
    }

    /** What the teacher chose stays, however many grades the scale gets. */
    @Test
    fun eighthGradeAdded_modeChosenByHand_changesNothing() = runTest {
        showScale(sevenGrades)
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeEveryGrade()
        chooseMode(sut, LevelModeChoice.OnePerGrade)

        showScale(eightGrades)
        suggestMissingLevels(sut)

        assertEquals(8, sut.uiState.value.levels.size)
        assertEquals(grades1To6, sut.shownTexts().filter { it.isNotEmpty() })
    }

    @Test
    fun eighthGradeAddedWhileTheProcessWasEnded_movesTheTexts() = runTest {
        showScale(sevenGrades)
        val before = createSut(lastSelectedId = grundschule.id)
        before.describeEveryGrade()
        val text = assertNotNull(WizardSnapshotCodec.encode(assertNotNull(before.snapshot())))
        showScale(eightGrades)

        val after = createSut(lastSelectedId = grundschule.id, restored = WizardSnapshotCodec.decode(text))
        suggestMissingLevels(after)

        assertEquals(grades1To6, after.shownTexts().flatMap { it.split("\n\n") })
    }

    /** As in the app: the shipped scales come back one by one, with their old ids and new grade ids. */
    @Test
    fun allScalesDeletedAndSeededAgain_isADeletedScaleAndTheSameOneCanBeChosen() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeOnTheProposedScale()
        val seeded = listOf(kmk, grundschule).map { it.withNewGradeIds() }
        beforeScales = {
            if (storedScales.value.isEmpty()) seeded.forEach { storedScales.value = (storedScales.value + it).toPersistentList() }
        }
        hideFor(11_000) { storedScales.value = persistentListOf() }
        show(sut)

        val state = sut.uiState.value
        assertEquals(seeded, state.gradeScales)
        assertTrue(state.isGradeScaleDeleted)
        assertNull(state.gradeScale)
        assertEquals(WizardStep.Basics, state.step)
        assertFalse(state.canProceed)

        sut.sendCommand(CreateRubricCommand.SelectGradeScale(grundschule.id))
        runCurrent()
        assertEquals(seeded[1], sut.uiState.value.gradeScale)
        assertFalse(sut.uiState.value.isGradeScaleDeleted)
        sut.sendCommand(CreateRubricCommand.SaveDraft)
        runCurrent()
        val saved = upserts.single().rubric
        assertEquals(listOf("new-${gradeKey(1)}" to "Fluent"), saved.descriptors.map { it.levelKey to it.text })
    }

    @Test
    fun hidden_gradesAddedAndRemoved_isStillTheSameScale() = runTest {
        val sut = createSut(lastSelectedId = grundschule.id)
        sut.describeOnTheProposedScale()
        val added = grundschule.grades[2].copy(namedGrade = "3+", percentage = 0.7, uuid = "added")
        val changed = grundschule.copy(grades = persistentListOf(grundschule.grades[0], added, grundschule.grades[5]))

        hideFor(11_000) { storedScales.value = persistentListOf(kmk, changed) }
        show(sut)

        assertEquals(changed, sut.uiState.value.gradeScale)
        assertEquals(changed, sut.snapshot()?.fixedScale)
        assertEquals(WizardStep.Descriptors, sut.uiState.value.step)
        assertFalse(sut.uiState.value.isGradeScaleDeleted)
    }

    private fun GradeScale.withNewGradeIds(): GradeScale =
        copy(grades = grades.map { it.copy(uuid = "new-${it.uuid}") }.toPersistentList())

    private fun TestScope.assertSavesFluentOn(sut: CreateRubricUIModelImpl, levelKey: String) {
        sut.sendCommand(CreateRubricCommand.SaveDraft)
        runCurrent()
        val saved = upserts.single().rubric
        assertEquals(nds.id, saved.gradeScaleId)
        assertEquals(listOf(levelKey to "Fluent"), saved.descriptors.map { it.levelKey to it.text })
        upserts.clear()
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

    /**
     * A state saved before an update to #97 names a scale by its old id. That scale counts as deleted, and nothing written on
     * its old grade ids may be stored under the new scale.
     */
    @Test
    fun uiModel_restoredWithAnOldScaleId_neverSavesOldLevelKeysUnderTheNewScale() = runTest {
        listOf(grundschule, null).forEach { knownScale ->
            upserts.clear()
            val current = grundschule.copy(
                id = "builtin-0",
                grades = grundschule.grades.mapIndexed { slot, grade -> grade.copy(uuid = "builtin-0-$slot") }.toPersistentList(),
            )
            storedScales.value = persistentListOf(kmk, current)
            val written = WizardTestFixtures.writtenSession()
            val sut = createSut(restored = WizardSnapshot(written.draft, WizardStep.Review, fixedScale = knownScale))

            assertNull(sut.uiState.value.gradeScale)
            assertEquals(WizardStep.Basics, sut.uiState.value.step)
            sut.sendCommand(CreateRubricCommand.SaveDraft)
            runCurrent()
            assertTrue(upserts.isEmpty())

            sut.sendCommand(CreateRubricCommand.SelectGradeScale(current.id))
            sut.sendCommand(CreateRubricCommand.SaveDraft)
            runCurrent()

            val rubric = upserts.single().rubric
            val storedKeys = rubric.descriptors.map { it.levelKey }.toSet()
            assertEquals("builtin-0", rubric.gradeScaleId)
            assertTrue(storedKeys.isNotEmpty())
            assertEquals(emptySet(), storedKeys - current.grades.map { it.uuid }.toSet(), "known scale: ${knownScale?.id}")
            WizardTestFixtures.leafIds.flatMap { leaf -> (1..6).map { "$leaf $it" } }.forEach { text ->
                assertTrue(rubric.descriptors.any { text in it.text }, "lost: $text")
            }
        }
    }
}

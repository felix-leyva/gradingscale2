package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicate_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicated_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_save_failed_snackbar
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.RUBRIC_ID
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grade
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.inUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.notInUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.oralExam
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.EditedRubricSave
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeOperations
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EditRubricUIModelTest {
    private companion object {
        const val PENDING_ID = "pending"
    }

    private class SaveCall(val rubric: Rubric, val restore: ImmutableList<CriterionGrade>)

    private val db = MutableStateFlow<Rubric?>(storedRubric(isDraft = true))
    private val usage = MutableStateFlow<RubricUsage>(notInUse)
    private val storedScales = MutableStateFlow(scales)

    /** Simulates an asynchronous database read of the usage. */
    private var usageDelayMillis = 0L
    private val saves = mutableListOf<SaveCall>()
    private val saveResults = ArrayDeque<Option<EditedRubricSave>>()
    private val saveGates = ArrayDeque<CompletableDeferred<Unit>>()
    private val duplicates = mutableListOf<Pair<String, String?>>()
    private var duplicateResult: Option<Rubric> = Some(storedRubric(name = "Oral exam (copy)").copy(id = "copy-1"))
    private var duplicateGate: CompletableDeferred<Unit>? = null
    private val snackbars = mutableListOf<StringResource>()
    private val events = mutableListOf<EditRubricUIEvent>()

    /** Ordered trace of writes, duplicates and events, so "save before Closed" is asserted on one timeline. */
    private val log = mutableListOf<String>()

    /** A rubric read that never completes, i.e. the editor stays Loading. */
    private val neverEmits = MutableSharedFlow<Rubric?>()

    private val noChange = EditedRubricSave(removed = persistentListOf(), notRestored = persistentListOf())

    private fun TestScope.createSut(
        rubricId: String = RUBRIC_ID,
        keepSubscribed: Boolean = true,
        scope: CoroutineScope = backgroundScope,
    ): EditRubricUIModelImpl {
        val sut = EditRubricUIModelImpl(
            scope = scope,
            getRubric = { id ->
                when (id) {
                    RUBRIC_ID -> db
                    PENDING_ID -> neverEmits
                    else -> flowOf(null)
                }
            },
            getAllGradeScales = { storedScales },
            getRubricUsage = { usage.onStart { delay(usageDelayMillis) } },
            getCriteriaGradeCount = { ids -> flowOf(CriterionGradeCount(gradeCount = ids.size, studentCount = 34, evaluationCount = 2)) },
            saveEditedRubric = { rubric, restore ->
                saveGates.removeFirstOrNull()?.await()
                saves += SaveCall(rubric, restore)
                log += "save:${rubric.name}"
                saveResults.removeFirstOrNull() ?: Some(noChange)
            },
            duplicateRubric = { id, name ->
                duplicateGate?.await()
                duplicates += id to name
                log += "duplicate:$name"
                duplicateResult
            },
            showSnackbar = { message, _, _ ->
                snackbars += message
                log += "snackbar"
                ShowSnackbarUseCase.SnackbarResult.Dismissed
            },
        )
        if (keepSubscribed) backgroundScope.launch { sut.uiState.collect {} }
        backgroundScope.launch {
            sut.eventFlow().collect {
                events += it
                log += "event:${it::class.simpleName}"
            }
        }
        sut.sendCommand(EditRubricCommand.Load(rubricId))
        runCurrent()
        return sut
    }

    private fun TestScope.settle() {
        advanceTimeBy(EditRubricUIModelImpl.SAVE_DEBOUNCE_MILLIS + 1)
        runCurrent()
    }

    @Test
    fun uiModel_seedsOnce_ignoresEchoes() = runTest {
        val sut = createSut()
        assertEquals("Oral exam", sut.uiState.value.name)
        assertFalse(sut.uiState.value.isLoading)
        sut.sendCommand(EditRubricCommand.SetName("A"))
        db.value = storedRubric(name = "Oral exam", isDraft = false)
        runCurrent()
        assertEquals("A", sut.uiState.value.name)
        db.value = storedRubric(name = "Z")
        sut.sendCommand(EditRubricCommand.Load(RUBRIC_ID))
        runCurrent()
        assertEquals("A", sut.uiState.value.name)
    }

    @Test
    fun uiModel_missingRubric() = runTest {
        val sut = createSut(rubricId = "gone")
        assertTrue(sut.uiState.value.isMissing)
        sut.sendCommand(EditRubricCommand.SetName("ignored"))
        settle()
        assertTrue(saves.isEmpty())
    }

    /** OQ-11 "never traps": a missing rubric has nothing to flush, so Back closes at once. */
    @Test
    fun uiModel_missing_backCloses() = runTest {
        val sut = createSut(rubricId = "gone")
        assertTrue(sut.uiState.value.isMissing)
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.Closed), events)
        assertTrue(saves.isEmpty())
    }

    @Test
    fun uiModel_loading_backCloses() = runTest {
        val sut = createSut(rubricId = PENDING_ID)
        assertTrue(sut.uiState.value.isLoading)
        sut.sendCommand(EditRubricCommand.SetName("ignored"))
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.Closed), events)
        assertTrue(saves.isEmpty())
    }

    /** Re-subscribing (app back from the background) never flashes the loaded editor back to loading. */
    @Test
    fun uiModel_resubscribe_keepsLoadedState() = runTest {
        usageDelayMillis = 100
        val sut = createSut(keepSubscribed = false)
        val collector = backgroundScope.launch { sut.uiState.collect {} }
        advanceTimeBy(200)
        runCurrent()
        assertFalse(sut.uiState.value.isLoading)
        collector.cancel()
        // uiState stops 5 s after its last subscriber, then the inner usage flow 5 s after uiState.
        advanceTimeBy(11_000)
        runCurrent()
        val states = mutableListOf<EditRubricUIState>()
        backgroundScope.launch { sut.uiState.collect { states += it } }
        advanceTimeBy(200)
        runCurrent()
        assertTrue(states.isNotEmpty())
        assertTrue(states.none { it.isLoading })
    }

    @Test
    fun uiModel_savesDebounced_andStatus() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("A"))
        sut.sendCommand(EditRubricCommand.SetName("AB"))
        sut.sendCommand(EditRubricCommand.SetName("ABC"))
        runCurrent()
        assertEquals(SaveStatus.Pending, sut.uiState.value.saveStatus)
        settle()
        assertEquals(listOf("ABC"), saves.map { it.rubric.name })
        assertTrue(saves.single().rubric.isDraft)
        assertEquals(SaveStatus.Saved, sut.uiState.value.saveStatus)

        saveResults.addAll(listOf(None, None))
        sut.sendCommand(EditRubricCommand.SetName("X"))
        settle()
        sut.sendCommand(EditRubricCommand.SetName("XY"))
        settle()
        assertEquals(SaveStatus.Failed, sut.uiState.value.saveStatus)
        assertEquals(listOf(Res.string.rubric_editor_save_failed_snackbar), snackbars)
    }

    @Test
    fun uiModel_invalidRestore_doesNotPoison() = runTest {
        usage.value = inUse
        val accents = grade("accents")
        val sut = createSut()
        saveResults.addLast(Some(EditedRubricSave(removed = persistentListOf(accents), notRestored = persistentListOf())))
        sut.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        settle()
        saveResults.addLast(Some(EditedRubricSave(removed = persistentListOf(), notRestored = persistentListOf(accents))))
        sut.sendCommand(EditRubricCommand.UpdateCriteria(oralExam))
        settle()
        assertEquals(persistentListOf(accents), saves[1].restore)
        sut.sendCommand(EditRubricCommand.SetName("Next"))
        settle()
        assertEquals(persistentListOf(), saves[2].restore)
        assertEquals(SaveStatus.Saved, sut.uiState.value.saveStatus)
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(3, saves.size)
        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.Closed), events)
    }

    @Test
    fun uiModel_deleteThenUndo_restoresGrades() = runTest {
        usage.value = inUse
        val removed = listOf("accents", "conj", "structure").map { grade(it) }.toPersistentList()
        val sut = createSut()
        saveResults.addLast(Some(EditedRubricSave(removed = removed, notRestored = persistentListOf())))
        sut.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        settle()
        sut.sendCommand(EditRubricCommand.UpdateCriteria(oralExam))
        settle()
        assertEquals(removed.toSet(), saves[1].restore.toSet())

        // Delete + Undo inside one debounce window: one write with Grammar present and nothing to restore.
        saves.clear()
        sut.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        advanceTimeBy(100)
        sut.sendCommand(EditRubricCommand.UpdateCriteria(oralExam))
        settle()
        assertEquals(1, saves.size)
        assertEquals(oralExam.map { it.id }, saves.single().rubric.criteria.map { it.id })
        assertEquals(persistentListOf(), saves.single().restore)
    }

    /** The first sub of "Execution" deletes its own grades; Undo in the same session writes every one of them again. */
    @Test
    fun split_thenUndo_restoresGrades() = runTest {
        usage.value = inUse
        val removed = listOf("s1", "s2", "s3").map { grade("exec", student = it) }.toPersistentList()
        val split = CriteriaTreeOperations.addSubCriterion(oralExam, mainIndex = 2, newId = "new-sub", defaultName = "New sub")
        val sut = createSut()
        saveResults.addLast(Some(EditedRubricSave(removed = removed, notRestored = persistentListOf())))
        sut.sendCommand(EditRubricCommand.UpdateCriteria(split))
        settle()
        assertEquals(split, saves.single().rubric.criteria)

        sut.sendCommand(EditRubricCommand.UpdateCriteria(oralExam))
        settle()

        assertEquals(oralExam, saves[1].rubric.criteria)
        assertEquals(removed.toSet(), saves[1].restore.toSet())
    }

    @Test
    fun uiModel_scaleChange_eventAndUndo() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SelectGradeScale(kmk.id))
        runCurrent()
        assertEquals(
            listOf<EditRubricUIEvent>(
                EditRubricUIEvent.ScaleChanged(kmk.gradeScaleName, grundschule.id, ScaleChangeOutcome.DescriptorsCopied),
            ),
            events,
        )
        assertEquals(kmk, sut.uiState.value.gradeScale)
        sut.sendCommand(EditRubricCommand.UndoScaleChange(grundschule.id))
        settle()
        assertEquals(grundschule, sut.uiState.value.gradeScale)
        assertEquals(1, events.size)
        assertEquals(listOf(grundschule.id), saves.map { it.rubric.gradeScaleId })
    }

    @Test
    fun uiModel_scaleChange_lockedOrOrphan() = runTest {
        usage.value = inUse
        val locked = createSut()
        locked.sendCommand(EditRubricCommand.SelectGradeScale(kmk.id))
        settle()
        assertTrue(events.isEmpty())
        assertTrue(saves.isEmpty())
        assertEquals(grundschule, locked.uiState.value.gradeScale)
    }

    @Test
    fun uiModel_scaleChange_orphanScaleAnnouncesWithoutPrevious() = runTest {
        db.value = storedRubric(gradeScaleId = "deleted")
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SelectGradeScale(kmk.id))
        runCurrent()
        assertEquals(EditRubricUIEvent.ScaleChanged(kmk.gradeScaleName, null, ScaleChangeOutcome.NoDescriptors), events.single())
    }

    /** Scale deleted: the stored levels and descriptors are written back unchanged until a scale is picked. */
    @Test
    fun uiModel_orphanScale_savesStoredRubricUnpruned() = runTest {
        val orphan = storedRubric(gradeScaleId = "deleted")
        db.value = orphan
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Renamed"))
        settle()
        assertEquals(orphan.copy(name = "Renamed"), saves.single().rubric)
    }

    /** #68: the editor is hidden behind the evaluation that was started from it, longer than its flows run on. */
    @Test
    fun uiModel_scaleDeletedWhileHidden_isSaidOnReturn_andNothingIsWrittenWithAWrongScale() = runTest {
        listOf(notInUse, inUse).forEach { rubricUsage ->
            saves.clear()
            storedScales.value = scales
            usage.value = rubricUsage
            db.value = storedRubric()
            val sut = createSut(keepSubscribed = false)
            val firstVisit = backgroundScope.launch { sut.uiState.collect {} }
            runCurrent()
            assertFalse(sut.uiState.value.isGradeScaleDeleted)
            sut.sendCommand(EditRubricCommand.SaveNow)
            firstVisit.cancel()
            advanceTimeBy(11_000)

            storedScales.value = scales.filter { it.id != grundschule.id }.toImmutableList()
            runCurrent()
            backgroundScope.launch { sut.uiState.collect {} }
            sut.sendCommand(EditRubricCommand.SaveNow)
            settle()

            assertTrue(sut.uiState.value.isGradeScaleDeleted)
            assertEquals(rubricUsage == inUse, sut.uiState.value.isScaleLocked)
            assertFalse(sut.uiState.value.canUseForEvaluation)
            assertTrue(saves.isEmpty(), "nothing was changed")

            sut.sendCommand(EditRubricCommand.SetName("Renamed"))
            settle()
            assertEquals(storedRubric(name = "Renamed"), saves.single().rubric, "its own scale, all descriptors")
        }
    }

    /** The write failed when the editor was left, so it is made again on return, when the scale is gone already. */
    @Test
    fun uiModel_unsavedCopyAndScaleDeletedWhileHidden_isWrittenWithItsOwnScale() = runTest {
        saveResults.addLast(None)
        val sut = createSut(keepSubscribed = false)
        val firstVisit = backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.SaveNow)
        runCurrent()
        firstVisit.cancel()
        advanceTimeBy(11_000)
        storedScales.value = scales.filter { it.id != grundschule.id }.toImmutableList()
        saves.clear()

        backgroundScope.launch { sut.uiState.collect {} }
        sut.sendCommand(EditRubricCommand.SaveNow)
        settle()

        assertTrue(sut.uiState.value.isGradeScaleDeleted)
        val written = saves.single().rubric
        assertEquals(storedRubric().descriptors.toSet(), written.descriptors.toSet())
        assertEquals(storedRubric(name = "Typed", isDraft = true), written.copy(descriptors = storedRubric().descriptors))
    }

    @Test
    fun uiModel_backFlushesBeforeClosed() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Pending"))
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(listOf("save:Pending", "event:Closed"), log)
    }

    @Test
    fun uiModel_back_rewritesAFailedCopyBeforeClosing() = runTest {
        val sut = createSut()
        saveResults.addLast(None)
        sut.sendCommand(EditRubricCommand.SetName("Failing"))
        settle()
        assertEquals(SaveStatus.Failed, sut.uiState.value.saveStatus)
        log.clear()
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(listOf("save:Failing", "event:Closed"), log)
    }

    @Test
    fun uiModel_back_failingFlushStays_thenSecondBackCloses() = runTest {
        val sut = createSut()
        saveResults.addLast(None)
        sut.sendCommand(EditRubricCommand.SetName("Failing"))
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertTrue(events.isEmpty())
        assertEquals(listOf(Res.string.rubric_editor_save_failed_snackbar), snackbars)
        assertFalse(sut.uiState.value.isBusy)
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.Closed), events)
        assertEquals(1, saves.size)
    }

    @Test
    fun uiModel_back_failingFlushThenEdit_flushesAgain() = runTest {
        val sut = createSut()
        saveResults.addLast(None)
        sut.sendCommand(EditRubricCommand.SetName("Failing"))
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        sut.sendCommand(EditRubricCommand.SetName("Fixed"))
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(listOf("Failing", "Fixed"), saves.map { it.rubric.name })
        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.Closed), events)
    }

    @Test
    fun uiModel_back_editDuringLeaveFlushIsIgnored() = runTest {
        val gate = CompletableDeferred<Unit>().also(saveGates::addLast)
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Before"))
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        sut.sendCommand(EditRubricCommand.SetName("During"))
        gate.complete(Unit)
        runCurrent()
        settle()
        assertEquals(listOf("Before"), saves.map { it.rubric.name })
        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.Closed), events)
    }

    @Test
    fun uiModel_duplicate_flushesThenDuplicatesThenOpensCopy() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Oral"))
        sut.sendCommand(EditRubricCommand.Duplicate("Oral (copy)"))
        runCurrent()
        assertEquals(listOf("save:Oral", "duplicate:Oral (copy)", "snackbar", "event:OpenRubric"), log)
        assertEquals(listOf<Pair<String, String?>>(RUBRIC_ID to "Oral (copy)"), duplicates)
        assertEquals(EditRubricUIEvent.OpenRubric("copy-1"), events.single())
        assertEquals(listOf(Res.string.rubric_editor_duplicated_snackbar), snackbars)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun uiModel_duplicate_backWhileGatedIsIgnored_andFailureReEnables() = runTest {
        val gate = CompletableDeferred<Unit>()
        duplicateGate = gate
        duplicateResult = None
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.Duplicate("Copy"))
        runCurrent()
        assertTrue(sut.uiState.value.isBusy)
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertTrue(events.isEmpty())
        assertTrue(saves.isEmpty())
        assertEquals(listOf(Res.string.rubric_editor_duplicate_failed_snackbar), snackbars)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun uiModel_useForEvaluation_flushesThenOpens_failureStays() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Ready"))
        sut.sendCommand(EditRubricCommand.UseForEvaluation)
        runCurrent()
        assertEquals(listOf("save:Ready", "event:OpenNewEvaluation"), log)
        assertFalse(sut.uiState.value.isBusy)

        saveResults.addLast(None)
        sut.sendCommand(EditRubricCommand.SetName("Broken"))
        sut.sendCommand(EditRubricCommand.UseForEvaluation)
        runCurrent()
        assertEquals(1, events.size)
        assertEquals(listOf(Res.string.rubric_editor_save_failed_snackbar), snackbars)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun saveNow_rightAfterAnEdit_writesAtOnceAndOnlyOnce() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        advanceTimeBy(1)
        sut.sendCommand(EditRubricCommand.SaveNow)
        runCurrent()
        assertEquals(listOf("Typed"), saves.map { it.rubric.name })
        assertEquals(SaveStatus.Saved, sut.uiState.value.saveStatus)
        settle()
        assertEquals(1, saves.size)
        assertTrue(events.isEmpty())
    }

    @Test
    fun saveNow_withNothingUnsaved_writesNothing() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SaveNow)
        settle()
        assertTrue(saves.isEmpty())
        sut.sendCommand(EditRubricCommand.SetName("Saved"))
        settle()
        sut.sendCommand(EditRubricCommand.SaveNow)
        settle()
        assertEquals(1, saves.size)
        assertEquals(SaveStatus.Saved, sut.uiState.value.saveStatus)
    }

    @Test
    fun saveNow_whileLoadingOrMissing_isIgnored() = runTest {
        listOf(PENDING_ID, "gone").forEach { rubricId ->
            createSut(rubricId = rubricId).sendCommand(EditRubricCommand.SaveNow)
            settle()
        }
        assertTrue(saves.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun saveNow_whileAWriteIsRunning_writesOnlyWhatIsNewer() = runTest {
        val sut = createSut()
        val sameCopy = CompletableDeferred<Unit>().also(saveGates::addLast)
        sut.sendCommand(EditRubricCommand.SetName("First"))
        settle()
        sut.sendCommand(EditRubricCommand.SaveNow)
        runCurrent()
        sameCopy.complete(Unit)
        runCurrent()
        assertEquals(listOf("First"), saves.map { it.rubric.name })

        val olderCopy = CompletableDeferred<Unit>().also(saveGates::addLast)
        sut.sendCommand(EditRubricCommand.SetName("Second"))
        settle()
        sut.sendCommand(EditRubricCommand.SetName("Third"))
        sut.sendCommand(EditRubricCommand.SaveNow)
        runCurrent()
        olderCopy.complete(Unit)
        runCurrent()
        assertEquals(listOf("First", "Second", "Third"), saves.map { it.rubric.name })
        assertEquals(SaveStatus.Saved, sut.uiState.value.saveStatus)
    }

    @Test
    fun saveNow_failing_keepsTheCopyAndTheNextOneWritesItAgain() = runTest {
        val sut = createSut()
        saveResults.addLast(None)
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.SaveNow)
        settle()
        assertEquals(1, saves.size)
        assertEquals("Typed", sut.uiState.value.name)
        assertEquals(SaveStatus.Failed, sut.uiState.value.saveStatus)
        assertEquals(listOf(Res.string.rubric_editor_save_failed_snackbar), snackbars)

        sut.sendCommand(EditRubricCommand.SaveNow)
        runCurrent()
        assertEquals(listOf("Typed", "Typed"), saves.map { it.rubric.name })
        assertEquals(SaveStatus.Saved, sut.uiState.value.saveStatus)
    }

    @Test
    fun saveNow_failing_thenTheNextChangeIsWritten() = runTest {
        val sut = createSut()
        saveResults.addLast(None)
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.SaveNow)
        runCurrent()
        sut.sendCommand(EditRubricCommand.SetName("Typed more"))
        settle()
        assertEquals("Typed more", saves.last().rubric.name)
        assertEquals(SaveStatus.Saved, sut.uiState.value.saveStatus)
    }

    /** While Back or Duplicate is busy SaveNow is ignored, so their own write must survive the end of the ViewModel. */
    @Test
    fun busyWrite_finishesWhenTheScreenIsHiddenAndTheScopeIsCancelled() = runTest {
        listOf(EditRubricCommand.Back, EditRubricCommand.Duplicate("Copy"), EditRubricCommand.UseForEvaluation).forEach { command ->
            saves.clear()
            val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job())
            val sut = createSut(scope = scope)
            val gate = CompletableDeferred<Unit>().also(saveGates::addLast)
            sut.sendCommand(EditRubricCommand.SetName("Typed"))
            sut.sendCommand(command)
            sut.sendCommand(EditRubricCommand.SaveNow)
            scope.cancel()
            gate.complete(Unit)
            runCurrent()
            assertEquals(listOf("Typed"), saves.map { it.rubric.name }, "$command")
        }
    }

    /** Android can stop the screen and clear the ViewModel directly after each other. */
    @Test
    fun saveNow_finishesItsWriteWhenTheScopeIsCancelled() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job())
        val sut = createSut(scope = scope)
        val gate = CompletableDeferred<Unit>().also(saveGates::addLast)
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.SaveNow)
        scope.cancel()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("Typed"), saves.map { it.rubric.name })
    }

    @Test
    fun uiModel_inUse_exposesUsageAndImpacts() = runTest {
        usage.value = inUse
        val sut = createSut()
        val state = sut.uiState.value
        assertTrue(state.isInUse)
        assertTrue(state.isScaleLocked)
        assertEquals(CriterionGradeCount(gradeCount = 3, studentCount = 34, evaluationCount = 2), state.deleteImpactFor("grammar"))
    }
}

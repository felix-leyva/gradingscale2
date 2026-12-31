package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicate_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_duplicated_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_restore_scale_exists_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_restore_scale_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_rubric_delete_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_rubric_deleted_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_save_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_restored_check_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_restored_snackbar
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.RUBRIC_ID
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.customLevels
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grade
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.inUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.nds
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.notInUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.oralExam
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withNewGradeIds
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RestorableScale
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.EditedRubricSave
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreScaleError
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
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

    private class SaveCall(val base: Rubric, val rubric: Rubric, val restore: ImmutableList<CriterionGrade>)

    private val db = MutableStateFlow<Rubric?>(storedRubric(isDraft = true))
    private val usage = MutableStateFlow<RubricUsage>(notInUse)
    private val storedScales = MutableStateFlow(scales)
    private val syncWord = MutableStateFlow<SyncWord>(SyncWord.Unsaid)

    /** Simulates an asynchronous database read of the usage. */
    private var usageDelayMillis = 0L
    private val saves = mutableListOf<SaveCall>()
    private val saveResults = ArrayDeque<Option<EditedRubricSave>>()
    private val saveGates = ArrayDeque<CompletableDeferred<Unit>>()
    private val duplicates = mutableListOf<Pair<String, String?>>()
    private var duplicateResult: Option<Rubric> = Some(storedRubric(name = "Oral exam (copy)").copy(id = "copy-1"))
    private var duplicateGate: CompletableDeferred<Unit>? = null
    private var deleteGate: CompletableDeferred<Unit>? = null
    private var deleteResult: Either<DeleteRubricError, Unit> = Unit.right()
    private val isRestorable = MutableStateFlow(false)
    private var restoreGate: CompletableDeferred<Unit>? = null
    private var restoreResult: Either<RestoreScaleError, RestorableScale> = RestorableScale(grundschule, isExact = true).right()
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
            saveEditedRubric = { base, rubric, restore ->
                saveGates.removeFirstOrNull()?.await()
                saves += SaveCall(base, rubric, restore)
                log += "save:${rubric.name}"
                saveResults.removeFirstOrNull() ?: Some(noChange)
            },
            duplicateRubric = { id, name ->
                duplicateGate?.await()
                duplicates += id to name
                log += "duplicate:$name"
                duplicateResult
            },
            deleteRubric = { id ->
                log += "delete:$id"
                deleteGate?.await()
                deleteResult
            },
            canRestoreDeletedScale = { id -> if (id == RUBRIC_ID) isRestorable else flowOf(false) },
            restoreDeletedScale = { id, name ->
                restoreGate?.await()
                log += "restore:$id:$name"
                restoreResult.onRight { storedScales.value = scales }
            },
            combineWithStoredRubric = { _, _, _ -> error("Nothing arrives here, see OtherDeviceChangesTest") },
            editorSync = EditorSyncOff,
            showSnackbar = { message, _, _ ->
                snackbars += message
                log += "snackbar"
                ShowSnackbarUseCase.SnackbarResult.Dismissed
            },
            getSyncWord = { syncWord },
        )
        if (keepSubscribed) backgroundScope.launch { sut.uiState.collect {} }
        // Unconfined, so that the log has an event where it was sent.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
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

    /** A change stored elsewhere survives only if each save names what the editor and storage last agreed on (#114). */
    @Test
    fun uiModel_save_isBasedOnTheOpenedRubric_thenOnItsLastWrittenCopy() = runTest {
        val opened = db.value
        val sut = createSut()
        db.value = storedRubric(name = "Changed elsewhere")
        runCurrent()
        sut.sendCommand(EditRubricCommand.SetName("A"))
        settle()
        saveResults.addLast(None)
        sut.sendCommand(EditRubricCommand.SetName("B"))
        settle()
        sut.sendCommand(EditRubricCommand.SetName("C"))
        settle()
        sut.sendCommand(EditRubricCommand.SetName("D"))
        settle()

        val (first, failed, retried) = saves.map { it.rubric }
        assertEquals("B", failed.name)
        assertEquals(listOf(opened, first, first, retried), saves.map { it.base })
    }

    @Test
    fun uiModel_syncWord_showsOnlyWhenEverythingIsSaved() = runTest {
        val sut = createSut()
        listOf(SyncWord.OnlyHere(waitingChanges = 2), SyncWord.Synced).forEach { word ->
            syncWord.value = word
            runCurrent()
            assertEquals(word, sut.uiState.value.shownSyncWord)
        }

        sut.sendCommand(EditRubricCommand.SetName("A"))
        runCurrent()
        assertEquals(SyncWord.Unsaid, sut.uiState.value.shownSyncWord, "Saving… wins")
        settle()
        assertEquals(SyncWord.Synced, sut.uiState.value.shownSyncWord)

        saveResults.addAll(listOf(None, None))
        sut.sendCommand(EditRubricCommand.SetName("B"))
        settle()
        sut.sendCommand(EditRubricCommand.SetName("C"))
        settle()
        assertEquals(SaveStatus.Failed, sut.uiState.value.saveStatus)
        assertEquals(SyncWord.Unsaid, sut.uiState.value.shownSyncWord, "Not saved wins")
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
        assertEquals(
            EditRubricUIEvent.ScaleChanged(kmk.gradeScaleName, null, ScaleChangeOutcome.DescriptorsGathered(kmk.grades.first().namedGrade)),
            events.single(),
        )
    }

    private val withoutGrundschule = scales.filter { it.id != grundschule.id }.toImmutableList()

    private fun savedTexts(criterionId: String): List<String> = saves.last().rubric.descriptors
        .filter { it.criterionId == criterionId }
        .map { it.text }

    /** #76, second way: every text of the deleted scale is on the grade of the new one that covers it. */
    @Test
    fun scaleDeletedWhileOpen_thenAnotherOneChosen_savesEveryDescriptor() = runTest {
        db.value = storedRubric()
        val sut = createSut()
        storedScales.value = withoutGrundschule
        settle()
        assertEquals(storedRubric().copy(deletedScaleLevels = Levels.copyOf(grundschule)), saves.single().rubric)

        sut.sendCommand(EditRubricCommand.SelectGradeScale(nds.id))
        settle()

        assertEquals(nds.id, saves.last().rubric.gradeScaleId)
        assertEquals((1..6).map { "exec $it" }, savedTexts("exec"))
        assertTrue(saves.last().rubric.deletedScaleLevels.isEmpty())
        assertEquals(EditRubricUIEvent.ScaleChanged(nds.gradeScaleName, null, ScaleChangeOutcome.DescriptorsCopied), events.single())
        assertEquals(2, saves.size)
    }

    /** The deletion left the levels in the rubric, so a later visit gives the same as an open editor. */
    @Test
    fun scaleDeletedBeforeOpening_thenAnotherOneChosen_savesEveryDescriptor() = runTest {
        val stored = storedRubric().copy(deletedScaleLevels = Levels.copyOf(grundschule))
        db.value = stored
        storedScales.value = withoutGrundschule
        val sut = createSut()
        settle()
        assertTrue(saves.isEmpty(), "opening changes nothing")
        sut.sendCommand(EditRubricCommand.SetName("Renamed"))
        settle()
        assertEquals(stored.copy(name = "Renamed"), saves.single().rubric)

        sut.sendCommand(EditRubricCommand.SelectGradeScale(nds.id))
        settle()

        assertEquals((1..6).map { "exec $it" }, savedTexts("exec"))
        assertTrue(saves.last().rubric.deletedScaleLevels.isEmpty())
    }

    @Test
    fun scaleChanged_thenTheNewOneDeleted_keepsItsLevels() = runTest {
        db.value = storedRubric()
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SelectGradeScale(nds.id))
        storedScales.value = scales.filter { it.id != nds.id }.toImmutableList()
        settle()

        assertTrue(sut.uiState.value.isGradeScaleDeleted)
        assertEquals(nds.id, saves.last().rubric.gradeScaleId)
        assertEquals(Levels.copyOf(nds), saves.last().rubric.deletedScaleLevels)
    }

    /**
     * All scales were deleted and created again while the rubric had no text, so it kept the levels of a scale that nobody
     * needs any more. They must not be taken for those of the new one when that is deleted too.
     */
    @Test
    fun oldLevelsFromBefore_thenTextsOnTheRecreatedScale_thenDeleted_savesEveryDescriptor() = runTest {
        val recreated = grundschule.withNewGradeIds()
        db.value = storedRubric().copy(descriptors = persistentListOf(), deletedScaleLevels = Levels.copyOf(grundschule))
        storedScales.value = persistentListOf(nds, recreated)
        val sut = createSut()
        settle()
        assertEquals(recreated, sut.uiState.value.gradeScale)
        assertTrue(saves.isEmpty(), "opening changes nothing")
        recreated.grades.forEach { grade ->
            sut.sendCommand(EditRubricCommand.EditDescriptor(DescriptorEdit("exec", grade.uuid, "exec ${grade.namedGrade}")))
        }
        settle()

        storedScales.value = persistentListOf(nds)
        settle()
        assertEquals(Levels.copyOf(recreated), saves.last().rubric.deletedScaleLevels)
        sut.sendCommand(EditRubricCommand.SelectGradeScale(nds.id))
        settle()

        assertEquals((1..6).map { "exec $it" }, savedTexts("exec"))
        assertEquals(listOf(null), events.map { (it as EditRubricUIEvent.ScaleChanged).previousGradeScaleId })
    }

    /** The copy of the first try does not know the grade that was added since. */
    @Test
    fun failedDeletionLeftACopy_thenAGradeWasAdded_thenDeletedWhileOpen_savesEveryDescriptor() = runTest {
        val added = grundschule.grades[0].copy(namedGrade = "1-", percentage = 0.87, uuid = "added")
        val grown = grundschule.copy(grades = grundschule.grades.addingAt(1, added))
        val stored = storedRubric()
        db.value = stored.copy(
            descriptors = stored.descriptors.adding(Descriptor(RUBRIC_ID, "exec", "added", "exec 1-")),
            deletedScaleLevels = Levels.copyOf(grundschule),
        )
        storedScales.value = persistentListOf(nds, grown)
        val sut = createSut()

        storedScales.value = persistentListOf(nds)
        settle()
        assertEquals(Levels.copyOf(grown), saves.single().rubric.deletedScaleLevels)
        sut.sendCommand(EditRubricCommand.SelectGradeScale(nds.id))
        settle()

        assertEquals(listOf("exec 1", "exec 1-", "exec 2"), savedTexts("exec").flatMap { it.split("\n\n") }.distinct().take(3))
        assertEquals(7, savedTexts("exec").flatMap { it.split("\n\n") }.distinct().size)
    }

    @Test
    fun scaleDeletedWhileOpen_customLevels_writesNothing() = runTest {
        db.value = storedRubric(levelMode = LevelMode.Custom(customLevels))
        createSut()
        storedScales.value = withoutGrundschule
        settle()
        assertTrue(saves.isEmpty())
    }

    /** #76, second way, for a rubric that is opened later: nothing says which grade was better than which. */
    @Test
    fun scaleDeletedBeforeThisVersion_thenAnotherOneChosen_savesEveryDescriptor() = runTest {
        db.value = storedRubric()
        storedScales.value = withoutGrundschule
        val sut = createSut()

        sut.sendCommand(EditRubricCommand.SelectGradeScale(nds.id))
        settle()

        assertEquals(listOf((1..6).joinToString("\n\n") { "exec $it" }), savedTexts("exec"))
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
    fun uiModel_scaleDeletedWhileHidden_isSaidOnReturn_andItsLevelsAreWrittenOnce() = runTest {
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
            val secondVisit = backgroundScope.launch { sut.uiState.collect {} }
            sut.sendCommand(EditRubricCommand.SaveNow)
            settle()

            assertTrue(sut.uiState.value.isGradeScaleDeleted)
            assertEquals(rubricUsage == inUse, sut.uiState.value.isScaleLocked)
            assertFalse(sut.uiState.value.canUseForEvaluation)
            val withLevels = storedRubric().copy(deletedScaleLevels = Levels.copyOf(grundschule))
            assertEquals(withLevels, saves.single().rubric, "its own scale, all descriptors, and the levels they were written for")

            sut.sendCommand(EditRubricCommand.SetName("Renamed"))
            settle()
            assertEquals(2, saves.size)
            assertEquals(withLevels.copy(name = "Renamed"), saves.last().rubric)

            // Or this editor would see the scales of the next round too, and save its own rubric again.
            secondVisit.cancel()
            advanceTimeBy(11_000)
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
        val typed = storedRubric(name = "Typed", isDraft = true)
        // The copy that failed, then once more with the levels, which are only known to be needed when the scales are read.
        assertEquals(
            listOf(typed, typed.copy(deletedScaleLevels = Levels.copyOf(grundschule))),
            saves.map { it.rubric.copy(descriptors = typed.descriptors) },
        )
        saves.forEach { assertEquals(typed.descriptors.toSet(), it.rubric.descriptors.toSet()) }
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

    /** The locked editor unlocks where it is: the scale arrives like any other. */
    @Test
    fun uiModel_restoreScale_savesFirst_thenShowsTheScaleWithoutReopening() = runTest {
        usage.value = inUse
        isRestorable.value = true
        db.value = storedRubric().copy(deletedScaleLevels = Levels.copyOf(grundschule))
        storedScales.value = withoutGrundschule
        val sut = createSut()
        assertTrue(sut.uiState.value.canRestoreScale)
        assertFalse(sut.uiState.value.canUseForEvaluation)

        sut.sendCommand(EditRubricCommand.SetName("Oral"))
        sut.sendCommand(EditRubricCommand.RestoreScale("Restored scale (Oral)"))
        runCurrent()

        assertEquals(listOf("save:Oral", "restore:$RUBRIC_ID:Restored scale (Oral)", "snackbar"), log)
        assertEquals(listOf(Res.string.rubric_editor_scale_restored_snackbar), snackbars)
        val state = sut.uiState.value
        assertEquals(grundschule, state.gradeScale)
        assertEquals(grundschule.grades.size, state.levels.size)
        assertFalse(state.isGradeScaleDeleted)
        assertFalse(state.canRestoreScale)
        assertTrue(state.canUseForEvaluation)
        assertFalse(state.isBusy)
    }

    @Test
    fun uiModel_restoreScale_saysWhatHappened() = runTest {
        db.value = storedRubric()
        storedScales.value = withoutGrundschule
        val sut = createSut()
        listOf(
            RestoreScaleError.ScaleExists.left() to Res.string.rubric_editor_restore_scale_exists_snackbar,
            RestoreScaleError.WriteFailed.left() to Res.string.rubric_editor_restore_scale_failed_snackbar,
            RestoreScaleError.ReadFailed.left() to Res.string.rubric_editor_restore_scale_failed_snackbar,
            RestoreScaleError.NothingToRestore.left() to Res.string.rubric_editor_restore_scale_failed_snackbar,
            RestorableScale(grundschule, isExact = false).right() to Res.string.rubric_editor_scale_restored_check_snackbar,
        ).forEach { (result, message) ->
            restoreResult = result
            snackbars.clear()
            sut.sendCommand(EditRubricCommand.RestoreScale("Restored scale"))
            runCurrent()
            assertEquals(listOf(message), snackbars, "$result")
            assertFalse(sut.uiState.value.isBusy)
            assertEquals(result.isLeft(), sut.uiState.value.isGradeScaleDeleted)
        }
    }

    @Test
    fun uiModel_restoreScale_failingSaveRestoresNothing() = runTest {
        val sut = createSut()
        saveResults.addLast(None)
        sut.sendCommand(EditRubricCommand.SetName("Failing"))
        sut.sendCommand(EditRubricCommand.RestoreScale("Restored scale"))
        runCurrent()
        assertEquals(listOf("save:Failing", "snackbar"), log)
        assertEquals(listOf(Res.string.rubric_editor_save_failed_snackbar), snackbars)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun uiModel_restoreScale_secondTapIsIgnored() = runTest {
        val gate = CompletableDeferred<Unit>().also { restoreGate = it }
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.RestoreScale("Restored scale"))
        runCurrent()
        assertTrue(sut.uiState.value.isBusy)
        sut.sendCommand(EditRubricCommand.RestoreScale("Restored scale"))
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("restore:$RUBRIC_ID:Restored scale", "snackbar"), log)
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
    fun useForEvaluation_publishesTheDraft() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Ready"))
        sut.sendCommand(EditRubricCommand.UseForEvaluation)
        settle()
        assertEquals(listOf("save:Ready", "event:OpenNewEvaluation"), log)
        assertFalse(saves.last().rubric.isDraft, "the rubric is still a draft after Use for evaluation")
    }

    /** Without an earlier edit the saver holds nothing, so the press itself has to submit the copy. */
    @Test
    fun useForEvaluation_unchangedDraft_writesItPublished() = runTest {
        db.value = storedRubric(criteria = persistentListOf(), isDraft = true)
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.UseForEvaluation)
        runCurrent()
        assertEquals(listOf("save:Oral exam", "event:OpenNewEvaluation"), log)
        val saved = saves.single().rubric
        assertFalse(saved.isDraft)
        assertTrue(EvaluationBlockerRule.isUsable(saved, scales))
    }

    @Test
    fun useForEvaluation_failedPublish_staysAndRetries() = runTest {
        saveResults.addLast(None)
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.UseForEvaluation)
        runCurrent()
        assertTrue(events.isEmpty())
        assertEquals(listOf(Res.string.rubric_editor_save_failed_snackbar), snackbars)
        assertFalse(sut.uiState.value.isBusy)

        sut.sendCommand(EditRubricCommand.UseForEvaluation)
        runCurrent()
        assertEquals(listOf(false, false), saves.map { it.rubric.isDraft })
        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.OpenNewEvaluation), events)
    }

    @Test
    fun useForEvaluation_pressedTwice_writesAndOpensOnce() = runTest {
        val gate = CompletableDeferred<Unit>().also(saveGates::addLast)
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.UseForEvaluation)
        sut.sendCommand(EditRubricCommand.UseForEvaluation)
        runCurrent()
        gate.complete(Unit)
        settle()
        assertEquals(listOf("save:Oral exam", "event:OpenNewEvaluation"), log)
    }

    @Test
    fun share_storesTheEditBeforeTheWindowOpens_andADraftStaysADraft() = runTest {
        db.value = storedRubric(criteria = persistentListOf(), isDraft = true)
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.Share)
        runCurrent()
        assertEquals(listOf("save:Typed", "event:OpenShare"), log)
        assertTrue(saves.single().rubric.isDraft)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun share_withAFailedSave_opensNothing() = runTest {
        saveResults.addLast(None)
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.Share)
        runCurrent()
        assertTrue(events.isEmpty())
        assertEquals(listOf(Res.string.rubric_editor_save_failed_snackbar), snackbars)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun editDuplicateAndBack_keepTheDraft() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.SaveNow)
        runCurrent()
        sut.sendCommand(EditRubricCommand.SelectGradeScale(kmk.id))
        settle()
        sut.sendCommand(EditRubricCommand.Duplicate("Copy"))
        runCurrent()
        sut.sendCommand(EditRubricCommand.SetName("Typed again"))
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(listOf("Typed", "Typed", "Typed again"), saves.map { it.rubric.name })
        assertEquals(listOf(grundschule.id, kmk.id, kmk.id), saves.map { it.rubric.gradeScaleId })
        assertTrue(saves.all { it.rubric.isDraft })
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

    @Test
    fun deleteRubric_rightAfterTyping_savesNothing_andClosesAfterTheMessage() = runTest {
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.DeleteRubric)
        settle()

        assertEquals(listOf("delete:$RUBRIC_ID", "snackbar", "event:Closed"), log)
        assertEquals(listOf(Res.string.rubric_editor_rubric_deleted_snackbar), snackbars)
        assertTrue(sut.uiState.value.isBusy, "the editor is leaving, as after Back")
        assertEquals(SaveStatus.Saved, sut.uiState.value.saveStatus)
    }

    @Test
    fun deleteRubric_nothingElseHappensDuringAndAfterIt() = runTest {
        val gate = CompletableDeferred<Unit>().also { deleteGate = it }
        val sut = createSut()
        val others = listOf(
            EditRubricCommand.DeleteRubric,
            EditRubricCommand.SetName("Late"),
            EditRubricCommand.UseForEvaluation,
            EditRubricCommand.Share,
            EditRubricCommand.Duplicate("Copy"),
            EditRubricCommand.SaveNow,
            EditRubricCommand.Shown,
            EditRubricCommand.Back,
        )
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.DeleteRubric)
        others.forEach(sut::sendCommand)
        settle()
        assertEquals(listOf("delete:$RUBRIC_ID"), log)
        assertTrue(sut.uiState.value.isBusy)

        gate.complete(Unit)
        runCurrent()
        others.forEach(sut::sendCommand)
        settle()

        assertEquals(listOf("delete:$RUBRIC_ID", "snackbar", "event:Closed"), log)
    }

    /** The scales are not asked whether the editor is busy: a deleted one makes it save the levels. */
    @Test
    fun deleteRubric_aScaleDeletedDuringOrAfterIt_savesNothing() = runTest {
        listOf(true, false).forEach { isDuring ->
            log.clear()
            db.value = storedRubric()
            storedScales.value = scales
            val gate = CompletableDeferred<Unit>().also { deleteGate = it }
            val sut = createSut()
            sut.sendCommand(EditRubricCommand.DeleteRubric)
            runCurrent()
            if (!isDuring) gate.complete(Unit)
            runCurrent()

            storedScales.value = withoutGrundschule
            settle()
            gate.complete(Unit)
            settle()

            assertTrue(sut.uiState.value.isGradeScaleDeleted)
            assertEquals(listOf("delete:$RUBRIC_ID", "snackbar", "event:Closed"), log, "during: $isDuring")
        }
    }

    @Test
    fun deleteRubric_refused_tellsHowManyUseIt_andTheEditorGoesOn() = runTest {
        deleteResult = DeleteRubricError.UsedByEvaluations(3).left()
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.DeleteRubric)
        runCurrent()

        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.RubricDeletionRefused(evaluationCount = 3)), events)
        assertEquals(emptyList(), snackbars)
        assertFalse(sut.uiState.value.isBusy)
        assertEquals(SaveStatus.Pending, sut.uiState.value.saveStatus)
        assertEquals(emptyList(), saves)

        settle()
        assertEquals(listOf("Typed"), saves.map { it.rubric.name })
        sut.sendCommand(EditRubricCommand.SetName("Typed more"))
        sut.sendCommand(EditRubricCommand.Back)
        runCurrent()
        assertEquals(listOf("Typed", "Typed more"), saves.map { it.rubric.name })
        assertEquals(EditRubricUIEvent.Closed, events.last())
    }

    @Test
    fun deleteRubric_failed_tellsTheWindowFirst_savesTheEdit_andCanBeTriedAgain() = runTest {
        deleteResult = DeleteRubricError.WriteFailed.left()
        val sut = createSut()
        sut.sendCommand(EditRubricCommand.SetName("Typed"))
        sut.sendCommand(EditRubricCommand.DeleteRubric)
        settle()

        assertEquals(listOf("delete:$RUBRIC_ID", "event:RubricDeletionFailed", "snackbar", "save:Typed"), log)
        assertEquals(listOf(Res.string.rubric_editor_rubric_delete_failed_snackbar), snackbars)
        assertFalse(sut.uiState.value.isBusy)

        deleteResult = Unit.right()
        sut.sendCommand(EditRubricCommand.DeleteRubric)
        runCurrent()
        assertEquals(EditRubricUIEvent.Closed, events.last())
    }

    @Test
    fun deleteRubric_whileLoadingOrMissing_isIgnored() = runTest {
        listOf(PENDING_ID, "gone").forEach { rubricId ->
            createSut(rubricId = rubricId).sendCommand(EditRubricCommand.DeleteRubric)
            settle()
        }
        assertEquals(emptyList(), log)
    }
}

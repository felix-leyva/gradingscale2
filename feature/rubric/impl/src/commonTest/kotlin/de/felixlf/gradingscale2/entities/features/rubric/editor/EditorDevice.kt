package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.None
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.RUBRIC_ID
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.notInUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent

/** One device: what it has stored, its sync and its open editor. */
internal class EditorDevice(
    scope: TestScope,
    rubric: Rubric = storedRubric(),
    val sync: FakeEditorSync = FakeEditorSync(),
    val storedScales: MutableStateFlow<ImmutableList<GradeScale>> = MutableStateFlow(scales),
) {
    val storage = FakeRubricStorage(rubric)
    val events = mutableListOf<EditRubricUIEvent>()
    val editor = EditRubricUIModelImpl(
        scope = scope.backgroundScope,
        getRubric = { storage.readable },
        getAllGradeScales = { storedScales },
        getRubricUsage = { flowOf(notInUse) },
        getCriteriaGradeCount = { flowOf(CriterionGradeCount(gradeCount = 0, studentCount = 0, evaluationCount = 0)) },
        saveEditedRubric = { base, edited, _ -> storage.save(base, edited) },
        duplicateRubric = { _, _ -> None },
        deleteRubric = { storage.delete() },
        canRestoreDeletedScale = { flowOf(false) },
        restoreDeletedScale = { _, _ -> error("not used") },
        combineWithStoredRubric = storage::combine,
        editorSync = sync,
        getSyncWord = { flowOf(SyncWord.Unsaid) },
        showSnackbar = { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed },
    )
    val notes: List<OtherDeviceNote> get() = events.filterIsInstance<EditRubricUIEvent.OtherDeviceChanged>().map { it.note }
    val state get() = editor.uiState.value

    init {
        scope.backgroundScope.launch { editor.uiState.collect {} }
        scope.backgroundScope.launch { editor.eventFlow().collect { events += it } }
    }

    fun type(name: String) = editor.sendCommand(EditRubricCommand.SetName(name))

    /** A pull stores the change and then reports it. */
    fun pull(deviceId: String = "windows", change: (Rubric) -> Rubric) {
        storage.stored.value = change(storage.stored.value)
        sync.report(deviceId)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.openEditor(
    rubric: Rubric = storedRubric(),
    sync: FakeEditorSync = FakeEditorSync(),
    storedScales: ImmutableList<GradeScale> = scales,
): EditorDevice = EditorDevice(this, rubric, sync, MutableStateFlow(storedScales)).also {
    it.editor.sendCommand(EditRubricCommand.Load(RUBRIC_ID))
    runCurrent()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.pauseInTyping() {
    advanceTimeBy(EditRubricUIModelImpl.SAVE_DEBOUNCE_MILLIS + 1)
    runCurrent()
}

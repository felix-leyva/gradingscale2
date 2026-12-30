package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.usecases.rubric.CombineWithStoredRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CombinedRubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Takes what another device changed in the rubric into the open editor (#122). What is typed wins over the same part from
 * elsewhere: until it is saved, as in a save, and as long as the teacher is at it ([RecentTyping]).
 *
 * The working copy, the waiting copy of [saver] and the base of [writer] change together, between two writes and without a
 * suspension: a waiting copy from before, written on the new base, would undo the other device's change. Submitted are only
 * typing that was saved already and lost its place in storage to the other device, and the texts that this editor still has of
 * a criterion that the merge brought back (#377, [IntakeRule.withOwnTexts]); anything more, and two open editors could send the
 * rubric back and forth for ever.
 * Confined to the UIModel's single-threaded dispatcher.
 */
internal class OtherDeviceIntake(
    private val scope: CoroutineScope,
    private val sync: EditorSync,
    private val combineWithStored: CombineWithStoredRubricUseCase,
    private val saver: RubricAutoSaver,
    private val writer: EditedRubricWriter,
    private val loadState: MutableStateFlow<EditorLoad>,
    private val currentScales: () -> ImmutableList<GradeScale>?,
    private val onTakenIn: () -> Unit,
    private val onNote: (OtherDeviceNote) -> Unit,
) {
    /** Conflated: one look at storage covers every change before it. */
    private val checks = Channel<Unit>(Channel.CONFLATED)
    private val typing = RecentTyping(scope, TYPING_MILLIS)
    private var senders: PersistentSet<String> = persistentSetOf()

    /** Combined before the last look, so not by what the next one brings: no note about that may confirm them. */
    private var knownNotices: ImmutableSet<Long> = persistentSetOf()

    /** Listens when it returns, so call it before the first read of the rubric. */
    fun start(rubricId: String) {
        if (!sync.isOn) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            sync.changesOf(rubricId).collect { deviceId ->
                senders = senders.adding(deviceId)
                check()
            }
        }
        scope.launch {
            knownNotices = sync.combinedNotices(rubricId)
            for (check in checks) takeIn(rubricId)
        }
    }

    /** Looks at storage without having been told: old reports are dropped, and the first sign-in makes none. */
    fun check() {
        if (sync.isOn) checks.trySend(Unit)
    }

    /**
     * Every change of the working copy but those made here. [isTyping]: the teacher wrote or changed something in place.
     * [scales]: those [after] was made with. While they are being emitted, [currentScales] still has the ones from before, and
     * would hide the copy of levels that a deleted scale leaves: it would then look typed.
     */
    fun draftChanged(before: RubricDraft, after: RubricDraft, isTyping: Boolean, scales: ImmutableList<GradeScale>?) {
        if (!sync.isOn || before == after) return
        val from = asSaved(before, scales)
        if (isTyping) typing.typed(from) else typing.changedOtherwise(from, asSaved(after, scales))
    }

    suspend fun confirm(note: OtherDeviceNote) = sync.confirmNotices(note.noticeIds)

    /** An editor that is being closed stays busy, so a change waits here until the scope ends. */
    private suspend fun takeIn(rubricId: String) {
        loadState.first { it is EditorLoad.Loaded && !it.session.isBusy }
        val intake = saver.betweenWrites { combined(rubricId)?.also(::apply) } ?: return
        val from = senders
        senders = persistentSetOf()
        // Also without a note: what this look brought was not told, so a later "OK" must not confirm it.
        val newNotices = newNotices(rubricId)
        val parts = IntakeRule.partsToTell(intake.edited, intake.combined)
        if (parts.isNotEmpty()) onNote(noteOf(parts, from, intake.hadUnsaved || intake.keptTyping, newNotices))
    }

    private suspend fun newNotices(rubricId: String): ImmutableSet<Long> {
        val notices = sync.combinedNotices(rubricId)
        val newNotices = notices.filterNot { it in knownNotices }.toImmutableSet()
        knownNotices = notices
        return newNotices
    }

    /** Again if the teacher typed during the read: what is applied always contains the latest edit. */
    private tailrec suspend fun combined(rubricId: String): Intake? {
        val draft = currentDraft() ?: return null
        val edited = asSaved(draft)
        val base = writer.baseOf(rubricId)
        val beforeTyping = typing.baseBeforeTyping(base, edited)
        val combined = combineWithStored(base = base, edited = edited, beforeTyping = beforeTyping).getOrNull() ?: return null
        if (currentDraft() != draft) return combined(rubricId)
        return Intake(
            draft = draft,
            edited = edited,
            combined = combined,
            hadUnsaved = saver.hasUnsaved(),
            isTyping = beforeTyping != base,
        )
    }

    private fun apply(intake: Intake) {
        val (stored, merged, report) = intake.combined
        writer.tookIn(stored, hasOtherCriteria = RubricPart.Criteria in report.taken)
        val isUnchanged = merged == intake.edited
        val draft = if (isUnchanged) intake.draft else IntakeRule.draftOf(intake.draft, intake.edited, merged)
        val copy = IntakeRule.withOwnTexts(merged, saved = asSaved(draft))
        val hasTextsToStore = !intake.hadUnsaved && copy != merged
        saver.replaceUnsaved(copy)
        if (intake.keptTyping || hasTextsToStore) saver.submit(copy)
        // With the restored texts: they are not being typed, so a later change of them has to win.
        typing.changedOtherwise(intake.edited, copy)
        if (isUnchanged) return
        loadState.update { load -> (load as? EditorLoad.Loaded)?.let { it.copy(session = it.session.copy(draft = draft)) } ?: load }
        onTakenIn()
    }

    private suspend fun noteOf(
        parts: ImmutableSet<RubricPart>,
        from: Set<String>,
        hadUnsaved: Boolean,
        newNotices: ImmutableSet<Long>,
    ): OtherDeviceNote = OtherDeviceNote(
        deviceName = from.singleOrNull()?.let { sync.deviceName(it) },
        parts = parts,
        isCombined = hadUnsaved || newNotices.isNotEmpty(),
        noticeIds = newNotices,
    )

    private fun asSaved(draft: RubricDraft, scales: ImmutableList<GradeScale>? = currentScales()): Rubric =
        EditorSaveMapping.rubricForSave(draft, scales)

    private fun currentDraft(): RubricDraft? = (loadState.value as? EditorLoad.Loaded)?.session?.draft

    /** [edited] and [combined] belong to [draft], the working copy at the end of the read. */
    private class Intake(
        val draft: RubricDraft,
        val edited: Rubric,
        val combined: CombinedRubric,
        val hadUnsaved: Boolean,
        isTyping: Boolean,
    ) {
        /** Storage has the part of the other device now, and no write is waiting that would bring the typed one back. */
        val keptTyping: Boolean = isTyping && !hadUnsaved && combined.report.overruled.isNotEmpty()
    }

    private companion object {
        /** Longer than a slow typist needs for the next letter, shorter than it takes to go on with another device. */
        const val TYPING_MILLIS = 5_000L
    }
}

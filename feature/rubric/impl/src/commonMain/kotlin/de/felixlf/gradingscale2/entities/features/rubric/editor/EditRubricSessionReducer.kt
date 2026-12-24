package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import kotlinx.collections.immutable.persistentListOf

/**
 * Pure command handling. While busy every command is ignored (no effects), so nothing is written after a leave,
 * duplicate or use decision; Load never reaches the reducer's state (the UIModel seeds the session itself).
 */
internal object EditRubricSessionReducer {
    fun reduce(session: EditRubricSession, command: EditRubricCommand, context: EditContext): EditReduceResult {
        if (session.isBusy) return EditReduceResult(session)
        return when (command) {
            is EditRubricCommand.Load -> EditReduceResult(session)
            is EditRubricCommand.SetName -> edit(session) { it.copy(rubric = it.rubric.copy(name = command.name)) }
            is EditRubricCommand.UpdateCriteria -> edit(session) { it.withCriteria(command.criteria) }
            is EditRubricCommand.EditDescriptor -> edit(session) { it.withDescriptorEdit(command.edit) }
            is EditRubricCommand.SelectGradeScale -> switchScale(session, command.gradeScaleId, context, announce = true)
            is EditRubricCommand.UndoScaleChange -> switchScale(session, command.previousGradeScaleId, context, announce = false)
            is EditRubricCommand.Duplicate -> busy(session, EditorEffect.Duplicate(command.copyName))
            EditRubricCommand.SaveNow -> EditReduceResult(session, persistentListOf(EditorEffect.SaveNow))
            EditRubricCommand.UseForEvaluation -> busy(session, EditorEffect.OpenNewEvaluation)
            EditRubricCommand.Back -> busy(session, if (session.leaveFailed) EditorEffect.Close else EditorEffect.Leave)
        }
    }

    /** Any accepted edit clears leaveFailed, so a later Back flushes again instead of closing over unsaved work. */
    private fun edit(session: EditRubricSession, change: (RubricDraft) -> RubricDraft): EditReduceResult = EditReduceResult(
        session = session.copy(draft = change(session.draft), leaveFailed = false),
        effects = persistentListOf(EditorEffect.Save),
    )

    private fun busy(session: EditRubricSession, effect: EditorEffect): EditReduceResult =
        EditReduceResult(session = session.copy(isBusy = true), effects = persistentListOf(effect))

    private fun switchScale(
        session: EditRubricSession,
        targetId: String,
        context: EditContext,
        announce: Boolean,
    ): EditReduceResult {
        val draft = session.draft
        val currentId = draft.rubric.gradeScaleId
        val target = context.scales.firstOrNull { it.id == targetId }
        val canChange = ScaleLockRule.canChange(context.usage, ScaleLockRule.levelsComeFromScale(draft.levels))
        if (!canChange || target == null || target.id == currentId) return EditReduceResult(session)
        val previous = context.scales.firstOrNull { it.id == currentId }
        val change = draft.withGradeScaleChange(target, previous)
        val announcement = EditorEffect.AnnounceScaleChange(target.gradeScaleName, previous?.id, change.outcome)
        return EditReduceResult(
            session = session.copy(draft = change.draft, leaveFailed = false),
            effects = if (announce) persistentListOf(EditorEffect.Save, announcement) else persistentListOf(EditorEffect.Save),
        )
    }
}

package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Pure command handling. While busy every command is ignored (no effects), so nothing is written after a leave,
 * duplicate, restore, use or delete decision; Load and ConfirmNote never reach the reducer's state (the UIModel runs them itself).
 */
internal object EditRubricSessionReducer {
    fun reduce(session: EditRubricSession, command: EditRubricCommand, context: EditContext): EditReduceResult {
        if (session.isBusy) return EditReduceResult(session)
        return when (command) {
            is EditRubricCommand.Load, is EditRubricCommand.ConfirmNote -> EditReduceResult(session)
            is EditRubricCommand.SetName -> edit(session) { it.copy(rubric = it.rubric.copy(name = command.name)) }
            is EditRubricCommand.UpdateCriteria -> edit(session) { it.withCriteria(command.criteria) }
            is EditRubricCommand.EditDescriptor -> editDescriptor(session, command.edit)
            is EditRubricCommand.SelectGradeScale -> switchScale(session, command.gradeScaleId, context, announce = true)
            is EditRubricCommand.UndoScaleChange -> switchScale(session, command.previousGradeScaleId, context, announce = false)
            is EditRubricCommand.Duplicate -> busy(session, EditorEffect.Duplicate(command.copyName))
            is EditRubricCommand.RestoreScale -> busy(session, EditorEffect.RestoreScale(command.fallbackName))
            EditRubricCommand.SaveNow, EditRubricCommand.Shown -> EditReduceResult(session, persistentListOf(EditorEffect.SaveNow))
            EditRubricCommand.UseForEvaluation -> useForEvaluation(session)
            EditRubricCommand.Share -> busy(session, EditorEffect.OpenShare)
            EditRubricCommand.DeleteRubric -> busy(session, EditorEffect.DeleteRubric)
            EditRubricCommand.Back -> busy(session, if (session.leaveFailed) EditorEffect.Close else EditorEffect.Leave)
        }
    }

    /**
     * The scales were loaded or changed. When the scale of a "one per grade" rubric was deleted, its levels are kept in the
     * rubric, and saved even without another edit: a write of the editor can have replaced the copy that the deletion made.
     */
    fun reduceScales(session: EditRubricSession, scales: ImmutableList<GradeScale>): EditReduceResult {
        val draft = session.draft
        val liveScale = EditorScaleResolver.resolve(scales, draft)
        if (liveScale != null) return EditReduceResult(session.withLiveScale(liveScale))
        val deletedScale = session.lastScale?.takeIf { it.id == draft.rubric.gradeScaleId }
        val needsLevels = ScaleLockRule.levelsComeFromScale(draft.levels) && draft.rubric.deletedScaleLevels.isEmpty()
        if (deletedScale == null || !needsLevels) return EditReduceResult(session)
        val rubric = draft.rubric.copy(deletedScaleLevels = Levels.copyOf(deletedScale))
        return EditReduceResult(session.copy(draft = draft.copy(rubric = rubric)), persistentListOf(EditorEffect.Save))
    }

    /**
     * An old copy of levels goes, or it would stand in the way of the right one when this scale is deleted. That needs no
     * save of its own: a write with a live scale never contains a copy.
     */
    private fun EditRubricSession.withLiveScale(scale: GradeScale): EditRubricSession =
        copy(draft = draft.copy(rubric = draft.rubric.copy(deletedScaleLevels = persistentListOf())), lastScale = scale)

    /** Any accepted edit clears leaveFailed, so a later Back flushes again instead of closing over unsaved work. */
    private fun edit(session: EditRubricSession, change: (RubricDraft) -> RubricDraft): EditReduceResult = EditReduceResult(
        session = session.copy(draft = change(session.draft), leaveFailed = false),
        effects = persistentListOf(EditorEffect.Save),
    )

    /** A keystroke can come from a field of a criterion that another device has just taken away. */
    private fun editDescriptor(session: EditRubricSession, edit: DescriptorEdit): EditReduceResult =
        if (edit.criterionId in session.draft.rubric.leafCriterionIds) {
            edit(session) { it.withDescriptorEdit(edit) }
        } else {
            EditReduceResult(session)
        }

    private fun busy(session: EditRubricSession, effect: EditorEffect): EditReduceResult =
        EditReduceResult(session = session.copy(isBusy = true), effects = persistentListOf(effect))

    /**
     * Using a draft publishes it. Its own Save is needed: without an earlier edit the saver holds nothing, so the flush
     * before the form would write nothing.
     */
    private fun useForEvaluation(session: EditRubricSession): EditReduceResult {
        if (!session.draft.rubric.isDraft) return busy(session, EditorEffect.OpenNewEvaluation)
        val published = session.draft.copy(rubric = session.draft.rubric.copy(isDraft = false))
        return EditReduceResult(
            session = session.copy(draft = published, isBusy = true, leaveFailed = false),
            effects = persistentListOf(EditorEffect.Save, EditorEffect.OpenNewEvaluation),
        )
    }

    private fun switchScale(
        session: EditRubricSession,
        targetId: String,
        context: EditContext,
        announce: Boolean,
    ): EditReduceResult {
        val draft = session.draft
        val current = EditorScaleResolver.resolve(context.scales, draft)
        val target = context.scales.firstOrNull { it.id == targetId }
        val canChange = ScaleLockRule.canChange(context.usage, ScaleLockRule.levelsComeFromScale(draft.levels))
        if (!canChange || target == null || target.id == current?.id) return EditReduceResult(session)
        val change = draft.withGradeScale(target, previousScale = current)
        val announcement = EditorEffect.AnnounceScaleChange(target.gradeScaleName, current?.id, change.outcome)
        return EditReduceResult(
            session = session.copy(draft = change.draft, leaveFailed = false, lastScale = target),
            effects = if (announce) persistentListOf(EditorEffect.Save, announcement) else persistentListOf(EditorEffect.Save),
        )
    }
}

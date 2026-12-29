package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Pure projection of the editor's inputs, so every derivation is tested without coroutines. */
internal object EditRubricUIStateBuilder {
    /**
     * Loading until the rubric, the scales AND the usage are known: before usage arrives the tree is not shown, so a
     * graded criterion can never be deleted without its confirmation. The scale is the rubric's own one only (no wizard
     * fallback, [EditorScaleResolver]): a deleted scale shows as "no grading scale", and [EditRubricUIState.isGradeScaleDeleted] says why.
     */
    fun build(
        load: EditorLoad,
        scales: ImmutableList<GradeScale>?,
        usageInputs: UsageInputs,
        saveStatus: SaveStatus,
        isScaleRestorable: Boolean = false,
    ): EditRubricUIState = when (load) {
        EditorLoad.Loading -> EditRubricUIState(isLoading = true, isMissing = false, rubricId = "")
        is EditorLoad.Missing -> EditRubricUIState(isLoading = false, isMissing = true, rubricId = load.rubricId)
        is EditorLoad.Loaded -> if (scales == null || usageInputs.usage == null) {
            EditRubricUIState(isLoading = true, isMissing = false, rubricId = load.rubricId)
        } else {
            loadedState(load, scales, usageInputs, usageInputs.usage, saveStatus, isScaleRestorable)
        }
    }

    private fun loadedState(
        load: EditorLoad.Loaded,
        scales: ImmutableList<GradeScale>,
        usageInputs: UsageInputs,
        usage: RubricUsage,
        saveStatus: SaveStatus,
        isScaleRestorable: Boolean,
    ): EditRubricUIState {
        val draft = load.session.draft
        val gradeScale = EditorScaleResolver.resolve(scales, draft)
        val isGradeScaleDeleted = gradeScale == null && draft.rubric.gradeScaleId.isNotEmpty()
        return EditRubricUIState(
            isLoading = false,
            isMissing = false,
            rubricId = load.rubricId,
            name = draft.rubric.name,
            gradeScales = scales,
            gradeScale = gradeScale,
            levelsComeFromScale = ScaleLockRule.levelsComeFromScale(draft.levels),
            criteria = draft.rubric.criteria,
            levels = levelsOf(draft, gradeScale),
            descriptors = draft.rubric.descriptors,
            usage = usage,
            deleteImpacts = usageInputs.deleteImpacts,
            saveStatus = saveStatus,
            isBusy = load.session.isBusy,
            evaluationBlocker = evaluationBlocker(usage, draft, gradeScale),
            isGradeScaleDeleted = isGradeScaleDeleted,
            canRestoreScale = isGradeScaleDeleted && isScaleRestorable,
        )
    }

    private fun evaluationBlocker(usage: RubricUsage, draft: RubricDraft, gradeScale: GradeScale?): EvaluationBlocker? {
        val isLocked = ScaleLockRule.isLocked(usage, ScaleLockRule.levelsComeFromScale(draft.levels))
        return if (gradeScale == null && isLocked) EvaluationBlocker.LockedScaleDeleted else EvaluationBlockerRule.of(draft, gradeScale)
    }

    /** Without a scale only stored custom levels can be shown; one-per-grade levels need their scale. */
    private fun levelsOf(draft: RubricDraft, gradeScale: GradeScale?): ImmutableList<RubricLevel> = when {
        gradeScale != null -> draft.activeLevels(gradeScale)
        else -> draft.levels.customLevels?.let(Levels::forCustomLevels) ?: persistentListOf()
    }
}

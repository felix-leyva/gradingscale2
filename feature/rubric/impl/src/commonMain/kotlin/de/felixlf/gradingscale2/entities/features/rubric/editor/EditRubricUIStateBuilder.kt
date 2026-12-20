package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Pure projection of the editor's four inputs, so every derivation is tested without coroutines. */
internal object EditRubricUIStateBuilder {
    /**
     * Loading until the rubric, the scales AND the usage are known: before usage arrives the tree is not shown, so a
     * graded criterion can never be deleted without its confirmation. The scale resolves by exact id only (no wizard
     * fallback): a deleted scale shows as "no grading scale".
     */
    fun build(
        load: EditorLoad,
        scales: ImmutableList<GradeScale>?,
        usageInputs: UsageInputs,
        saveStatus: SaveStatus,
    ): EditRubricUIState = when (load) {
        EditorLoad.Loading -> EditRubricUIState(isLoading = true, isMissing = false, rubricId = "")
        is EditorLoad.Missing -> EditRubricUIState(isLoading = false, isMissing = true, rubricId = load.rubricId)
        is EditorLoad.Loaded -> if (scales == null || usageInputs.usage == null) {
            EditRubricUIState(isLoading = true, isMissing = false, rubricId = load.rubricId)
        } else {
            loadedState(load, scales, usageInputs, saveStatus)
        }
    }

    private fun loadedState(
        load: EditorLoad.Loaded,
        scales: ImmutableList<GradeScale>,
        usageInputs: UsageInputs,
        saveStatus: SaveStatus,
    ): EditRubricUIState {
        val draft = load.session.draft
        val gradeScale = scales.firstOrNull { it.id == draft.rubric.gradeScaleId }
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
            usage = usageInputs.usage,
            deleteImpacts = usageInputs.deleteImpacts,
            saveStatus = saveStatus,
            isBusy = load.session.isBusy,
        )
    }

    /** Without a scale only stored custom levels can be shown; one-per-grade levels need their scale. */
    private fun levelsOf(draft: RubricDraft, gradeScale: GradeScale?): ImmutableList<RubricLevel> = when {
        gradeScale != null -> draft.activeLevels(gradeScale)
        else -> draft.levels.customLevels?.let(Levels::forCustomLevels) ?: persistentListOf()
    }
}

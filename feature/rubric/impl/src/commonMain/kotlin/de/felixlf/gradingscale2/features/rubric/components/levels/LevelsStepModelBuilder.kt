package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.CustomLevelEdits
import de.felixlf.gradingscale2.entities.rubric.CustomLevelsValidationResult
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

/** Orchestrates the sub-builders; uses only 04's public resolution and validation plus whole-percent rounding. */
internal object LevelsStepModelBuilder {
    /**
     * While the draft still needs a suggestion, the rows show the same withSuggestion result the wizard is about to
     * emit, so nothing flickers; canProceed stays false until that draft comes back.
     */
    fun build(gradeScale: GradeScale, draft: LevelsDraft, names: LevelDefaultNames): LevelsStepModel {
        val mode = draft.resolvedMode(gradeScale)
        val needsSuggestion = draft.needsSuggestion(gradeScale)
        val levels = displayedLevels(gradeScale, draft, names, needsSuggestion)
        val gradeLevels = Levels.forGradeScale(gradeScale)
        val validation = Levels.validateCustomLevels(levels, gradeScale)
        val bounds = LevelBounds.of(levels)
        return LevelsStepModel(
            mode = mode,
            scaleName = gradeScale.gradeScaleName,
            gradeCount = gradeLevels.size,
            gradeRows = GradeLevelRowsBuilder.build(gradeLevels),
            customRows = CustomLevelRowsBuilder.build(levels, validation),
            barSegments = LevelBarBuilder.build(bounds),
            status = statusOf(levels, validation),
            canAddLevel = CustomLevelEdits.canAddLevel(levels),
            gradePreview = GradePreviewRowsBuilder.build(gradeLevels, mode, levels, bounds),
            canProceed = mode == LevelModeChoice.OnePerGrade || (!needsSuggestion && validation.isValid),
        )
    }

    private fun displayedLevels(
        gradeScale: GradeScale,
        draft: LevelsDraft,
        names: LevelDefaultNames,
        needsSuggestion: Boolean,
    ): PersistentList<CustomLevel> = if (needsSuggestion) {
        draft.withSuggestion(gradeScale, names::presetLabel).customLevels ?: persistentListOf()
    } else {
        draft.customLevels ?: persistentListOf()
    }

    private fun statusOf(levels: List<CustomLevel>, validation: CustomLevelsValidationResult): CustomLevelsStatus = when {
        levels.isEmpty() -> CustomLevelsStatus.NoLevels
        levels.size == 1 -> CustomLevelsStatus.OneLevel
        !validation.isValid -> CustomLevelsStatus.HasErrors
        else -> CustomLevelsStatus.Ready
    }
}

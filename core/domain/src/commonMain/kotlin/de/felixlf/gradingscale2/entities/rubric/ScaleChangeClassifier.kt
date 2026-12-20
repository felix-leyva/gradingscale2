package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale

/**
 * Decides [ScaleChangeOutcome] on the draft *before* the switch, with the same merge RubricDraft.withGradeScale runs
 * (DescriptorMapper.mergeMappedDescriptors), so the outcome always describes the draft the editor ends up with.
 * A mix of restored and copied criteria counts as copied, because "check them" is the safer message.
 */
internal object ScaleChangeClassifier {
    fun classify(draft: RubricDraft, gradeScale: GradeScale, previousScale: GradeScale?): ScaleChangeOutcome {
        if (draft.levels.modeChoice == LevelModeChoice.Custom) return ScaleChangeOutcome.LevelsUnchanged
        val targetLevels = draft.activeLevels(gradeScale)
        val targetKeys = targetLevels.map { it.key }.toSet()
        if (previousScale == null) return restoredOrNone(draft, targetKeys)
        val sourceLevels = draft.activeLevels(previousScale)
        if (sourceLevels.map { it.key } == targetLevels.map { it.key }) return ScaleChangeOutcome.LevelsUnchanged
        val descriptors = draft.rubric.descriptors
        val merged = DescriptorMapper.mergeMappedDescriptors(descriptors, sourceLevels, targetLevels)
        return if (merged.size > descriptors.size) ScaleChangeOutcome.DescriptorsCopied else restoredOrNone(draft, targetKeys)
    }

    private fun restoredOrNone(draft: RubricDraft, targetKeys: Set<String>): ScaleChangeOutcome {
        val leafIds = draft.rubric.leafCriterionIds
        val hasWrittenTargetText = draft.rubric.descriptors.any {
            it.text.isNotBlank() && it.levelKey in targetKeys && it.criterionId in leafIds
        }
        return if (hasWrittenTargetText) ScaleChangeOutcome.DescriptorsRestored else ScaleChangeOutcome.NoDescriptors
    }
}

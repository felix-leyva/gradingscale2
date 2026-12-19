package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.Levels
import kotlinx.collections.immutable.ImmutableList

/** Everything the stateless levels step renders; built once per (scale, draft, names) by [LevelsStepModelBuilder]. */
internal data class LevelsStepModel(
    val mode: LevelModeChoice,
    val scaleName: String,
    val gradeCount: Int,
    val gradeRows: ImmutableList<GradeLevelRow>,
    val customRows: ImmutableList<CustomLevelRow>,
    val barSegments: ImmutableList<LevelBarSegment>,
    val status: CustomLevelsStatus,
    val canAddLevel: Boolean,
    val gradePreview: ImmutableList<GradePreviewRow>,
    /** Equals LevelsDraft.canProceed, which the host reads for Next. */
    val canProceed: Boolean,
) {
    val showsManyGradesHint: Boolean = mode == LevelModeChoice.OnePerGrade && gradeCount > Levels.AUTO_CUSTOM_GRADE_THRESHOLD
    val hasCustomLevels: Boolean = customRows.isNotEmpty()
}

package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelPreset

/** Feature-private commands from the stateless levels step UI, reduced by [LevelsDraftReducer]. */
internal sealed interface LevelsStepCommand {
    data class SelectMode(val choice: LevelModeChoice) : LevelsStepCommand

    data class Rename(val levelId: String, val name: String) : LevelsStepCommand

    /** null = field cleared; stored as 0 % (design `num()`), so it is flagged until the teacher types a value. */
    data class SetStart(val levelId: String, val percent: Int?) : LevelsStepCommand

    data object AddLevel : LevelsStepCommand

    data class RemoveLevel(val levelId: String) : LevelsStepCommand

    data class ApplyPreset(val preset: LevelPreset) : LevelsStepCommand
}

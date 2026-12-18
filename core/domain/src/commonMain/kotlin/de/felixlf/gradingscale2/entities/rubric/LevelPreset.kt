package de.felixlf.gradingscale2.entities.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Suggested custom-level presets ordered best-first (spec §5.4).
 */
enum class LevelPreset(
    val count: Int,
    val labels: ImmutableList<LevelPresetLabel>,
) {
    THREE(
        count = 3,
        labels = persistentListOf(
            LevelPresetLabel.VERY_GOOD,
            LevelPresetLabel.SUFFICIENT,
            LevelPresetLabel.NOT_YET,
        ),
    ),
    FOUR(
        count = 4,
        labels = persistentListOf(
            LevelPresetLabel.EXCELLENT,
            LevelPresetLabel.GOOD,
            LevelPresetLabel.BASIC,
            LevelPresetLabel.NOT_YET,
        ),
    ),
    FIVE(
        count = 5,
        labels = persistentListOf(
            LevelPresetLabel.EXCELLENT,
            LevelPresetLabel.GOOD,
            LevelPresetLabel.SATISFACTORY,
            LevelPresetLabel.BASIC,
            LevelPresetLabel.NOT_YET,
        ),
    ),
}

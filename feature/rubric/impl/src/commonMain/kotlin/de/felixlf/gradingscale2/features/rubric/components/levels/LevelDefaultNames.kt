package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.rubric.LevelPresetLabel
import kotlinx.collections.immutable.ImmutableMap

/**
 * Localised default level names, resolved in composition so the pure reducer and builders never need string
 * resources: preset labels, "Level 1" for the first level added to an empty list and "New level" for later ones.
 */
internal data class LevelDefaultNames(
    val presetLabels: ImmutableMap<LevelPresetLabel, String>,
    val firstLevel: String,
    val newLevel: String,
) {
    /** Every label is resolved by [rememberLevelDefaultNames], so a missing one is a programmer error. */
    fun presetLabel(label: LevelPresetLabel): String = presetLabels.getValue(label)
}

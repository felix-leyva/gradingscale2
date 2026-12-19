package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_default_first
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_default_new
import de.felixlf.gradingscale2.entities.rubric.LevelPresetLabel
import de.felixlf.gradingscale2.entities.rubric.labelRes
import kotlinx.collections.immutable.toImmutableMap
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun rememberLevelDefaultNames(): LevelDefaultNames {
    val presetLabels = LevelPresetLabel.entries.map { stringResource(it.labelRes) }
    val firstLevel = stringResource(Res.string.rubric_levels_default_first)
    val newLevel = stringResource(Res.string.rubric_levels_default_new)
    return remember(presetLabels, firstLevel, newLevel) {
        LevelDefaultNames(
            presetLabels = LevelPresetLabel.entries.zip(presetLabels).toMap().toImmutableMap(),
            firstLevel = firstLevel,
            newLevel = newLevel,
        )
    }
}

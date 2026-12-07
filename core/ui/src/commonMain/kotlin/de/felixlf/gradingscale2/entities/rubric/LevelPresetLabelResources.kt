package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_level_preset_basic
import de.felixlf.gradingscale2.core.ui.resources.rubric_level_preset_excellent
import de.felixlf.gradingscale2.core.ui.resources.rubric_level_preset_good
import de.felixlf.gradingscale2.core.ui.resources.rubric_level_preset_not_yet
import de.felixlf.gradingscale2.core.ui.resources.rubric_level_preset_satisfactory
import de.felixlf.gradingscale2.core.ui.resources.rubric_level_preset_sufficient
import de.felixlf.gradingscale2.core.ui.resources.rubric_level_preset_very_good
import org.jetbrains.compose.resources.StringResource

/**
 * Localized Compose string resource corresponding to each [LevelPresetLabel].
 */
val LevelPresetLabel.labelRes: StringResource
    get() = when (this) {
        LevelPresetLabel.EXCELLENT -> Res.string.rubric_level_preset_excellent
        LevelPresetLabel.VERY_GOOD -> Res.string.rubric_level_preset_very_good
        LevelPresetLabel.GOOD -> Res.string.rubric_level_preset_good
        LevelPresetLabel.SATISFACTORY -> Res.string.rubric_level_preset_satisfactory
        LevelPresetLabel.SUFFICIENT -> Res.string.rubric_level_preset_sufficient
        LevelPresetLabel.BASIC -> Res.string.rubric_level_preset_basic
        LevelPresetLabel.NOT_YET -> Res.string.rubric_level_preset_not_yet
    }

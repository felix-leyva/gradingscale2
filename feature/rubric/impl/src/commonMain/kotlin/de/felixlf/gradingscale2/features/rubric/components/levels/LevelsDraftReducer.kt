package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.rubric.CustomLevelEdits
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import kotlinx.collections.immutable.PersistentList

/** Pure transitions of the host-held [LevelsDraft] for every [LevelsStepCommand]. */
internal object LevelsDraftReducer {
    private const val PERCENT: Double = 100.0

    /**
     * Every list edit first materialises the untouched suggestion (when needsSuggestion holds), then delegates to
     * [CustomLevelEdits] and clears suggestedForScaleId, so the edited list no longer follows scale changes.
     * AddLevel calls [createId] only when a level is really added. SelectMode brings the suggestion along when custom
     * levels are still missing: with old and new levels in one step the descriptors can move, and a save right after it
     * has levels (#77). Edited custom levels are never touched by it, so they survive a round trip through one-per-grade.
     */
    fun reduce(
        draft: LevelsDraft,
        command: LevelsStepCommand,
        gradeScale: GradeScale,
        names: LevelDefaultNames,
        createId: () -> String,
    ): LevelsDraft = when (command) {
        is LevelsStepCommand.SelectMode -> draft.copy(modeChoice = command.choice).withLevelsFor(gradeScale, names)
        is LevelsStepCommand.Rename -> draft.edited(gradeScale, names) { CustomLevelEdits.renameLevel(it, command.levelId, command.name) }
        is LevelsStepCommand.SetStart -> draft.edited(gradeScale, names) {
            CustomLevelEdits.setLevelStart(it, command.levelId, (command.percent ?: 0) / PERCENT)
        }
        is LevelsStepCommand.RemoveLevel -> draft.edited(gradeScale, names) { CustomLevelEdits.removeLevel(it, command.levelId) }
        is LevelsStepCommand.ApplyPreset -> draft.withLevels(Levels.preset(gradeScale, command.preset, names::presetLabel))
        LevelsStepCommand.AddLevel -> addLevel(draft, gradeScale, names, createId)
    }

    private fun addLevel(draft: LevelsDraft, gradeScale: GradeScale, names: LevelDefaultNames, createId: () -> String): LevelsDraft {
        val levels = draft.currentLevels(gradeScale, names)
        val name = if (levels.isEmpty()) names.firstLevel else names.newLevel
        return CustomLevelEdits.addLevel(levels, gradeScale, createId, name).fold(ifEmpty = { draft }, ifSome = { draft.withLevels(it) })
    }

    private fun LevelsDraft.edited(
        gradeScale: GradeScale,
        names: LevelDefaultNames,
        edit: (PersistentList<CustomLevel>) -> PersistentList<CustomLevel>,
    ): LevelsDraft = withLevels(edit(currentLevels(gradeScale, names)))

    private fun LevelsDraft.withLevelsFor(gradeScale: GradeScale, names: LevelDefaultNames): LevelsDraft =
        if (needsSuggestion(gradeScale)) withSuggestion(gradeScale, names::presetLabel) else this

    /** The list the teacher sees: the suggestion while it still needs materialising, else the stored list. */
    private fun LevelsDraft.currentLevels(gradeScale: GradeScale, names: LevelDefaultNames): PersistentList<CustomLevel> =
        customLevels?.takeUnless { needsSuggestion(gradeScale) }
            ?: Levels.preset(gradeScale, Levels.DEFAULT_PRESET, names::presetLabel)

    private fun LevelsDraft.withLevels(levels: PersistentList<CustomLevel>): LevelsDraft =
        copy(customLevels = levels, suggestedForScaleId = null)
}

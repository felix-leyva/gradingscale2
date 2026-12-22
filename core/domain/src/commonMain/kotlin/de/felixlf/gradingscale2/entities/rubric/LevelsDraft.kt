package de.felixlf.gradingscale2.entities.rubric

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.serializers.PersistentListSerializer
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Levels-step state the wizard keeps in its UIState (#18 references it from :feature:rubric:api, hence public and
 * pure). It is separate from Rubric.levelMode because the domain LevelMode cannot hold custom levels while
 * one-per-grade is selected, and the design keeps them across a switch. It holds no localised text beyond level
 * names already chosen, so a pure-Kotlin UIModel can validate and save it.
 * - [modeChoice] null = not chosen yet → Levels.defaultModeIsCustom(scale) (> 7 grades → custom).
 * - [customLevels] null = untouched, not yet materialised. An empty list is a real state ("No levels yet").
 * - [suggestedForScaleId] non-null = [customLevels] is the untouched 4-level suggestion for that scale; any edit
 *   clears it. It lets an untouched suggestion follow a scale change made in step 1.
 */
@Serializable
data class LevelsDraft(
    val modeChoice: LevelModeChoice? = null,
    @Serializable(with = PersistentListSerializer::class)
    val customLevels: PersistentList<CustomLevel>? = null,
    val suggestedForScaleId: String? = null,
) {
    /**
     * No explicit mode pick and no edited list: null or the untouched suggestion. The wizard's "nothing entered yet"
     * check (#18) needs it because scales with more than 7 grades materialise the suggestion without user input.
     */
    @Transient
    val isUntouched: Boolean = modeChoice == null && (customLevels == null || suggestedForScaleId != null)

    fun resolvedMode(gradeScale: GradeScale): LevelModeChoice = modeChoice
        ?: if (Levels.defaultModeIsCustom(gradeScale)) LevelModeChoice.Custom else LevelModeChoice.OnePerGrade

    /** Custom mode is shown but the list is missing or was suggested for another scale → the step must materialise it. */
    fun needsSuggestion(gradeScale: GradeScale): Boolean = resolvedMode(gradeScale) == LevelModeChoice.Custom &&
        (customLevels == null || (suggestedForScaleId != null && suggestedForScaleId != gradeScale.id))

    /** The default preset for [gradeScale], remembered as an untouched suggestion so a scale change can replace it. */
    fun withSuggestion(gradeScale: GradeScale, labelName: (LevelPresetLabel) -> String): LevelsDraft = copy(
        customLevels = Levels.preset(gradeScale, Levels.DEFAULT_PRESET, labelName),
        suggestedForScaleId = gradeScale.id,
    )

    /** Drives the host's Next button: splits only warn, so only validation errors and missing levels block. */
    fun canProceed(gradeScale: GradeScale): Boolean = when (resolvedMode(gradeScale)) {
        LevelModeChoice.OnePerGrade -> true
        LevelModeChoice.Custom -> materialisedLevels(gradeScale)?.let { Levels.validateCustomLevels(it, gradeScale).isValid } ?: false
    }

    /**
     * What the host stores in the rubric draft on Next/Save. None while custom levels still need materialising
     * (e.g. "Save as draft" before step 3 was ever shown); the host then keeps the rubric's current levelMode.
     */
    fun toLevelMode(gradeScale: GradeScale): Option<LevelMode> = when (resolvedMode(gradeScale)) {
        LevelModeChoice.OnePerGrade -> Some(LevelMode.OnePerGrade)
        LevelModeChoice.Custom -> materialisedLevels(gradeScale)?.let { Some(LevelMode.Custom(it)) } ?: None
    }

    private fun materialisedLevels(gradeScale: GradeScale): PersistentList<CustomLevel>? =
        customLevels.takeUnless { needsSuggestion(gradeScale) }

    companion object {
        /** "Start empty" entry (OQ-4): custom mode with an explicit empty list. */
        val StartEmpty: LevelsDraft = LevelsDraft(modeChoice = LevelModeChoice.Custom, customLevels = persistentListOf())
    }
}

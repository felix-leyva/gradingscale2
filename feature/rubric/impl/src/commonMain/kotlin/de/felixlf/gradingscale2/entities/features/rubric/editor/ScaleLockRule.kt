package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage

/**
 * When the scale may change, shared by the UIState (what the field shows) and the reducer (what it accepts), so the two
 * can never disagree. Grades of a one-per-grade rubric are keyed by the scale's grades, so switching would orphan them.
 */
internal object ScaleLockRule {
    /** From the stored mode choice (RubricDraft.fromRubric always sets one), so it holds even when the scale was deleted. */
    fun levelsComeFromScale(levels: LevelsDraft): Boolean = levels.modeChoice == LevelModeChoice.OnePerGrade

    fun isLocked(usage: RubricUsage?, levelsComeFromScale: Boolean): Boolean = usage?.isInUse == true && levelsComeFromScale

    /** Also false while usage is unknown, so a fast tap cannot change the scale of a rubric that turns out to be in use. */
    fun canChange(usage: RubricUsage?, levelsComeFromScale: Boolean): Boolean =
        usage != null && !isLocked(usage, levelsComeFromScale)
}

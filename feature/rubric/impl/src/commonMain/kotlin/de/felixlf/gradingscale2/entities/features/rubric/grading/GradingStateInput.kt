package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import kotlinx.collections.immutable.ImmutableCollection
import kotlinx.collections.immutable.ImmutableList

/** Everything the UIState is built from, named instead of a long parameter list. */
internal data class GradingStateInput(
    val stored: StoredEvaluation,
    val results: GradingResults,
    val studentId: String?,
    val sheet: GradingSheet?,
    /** Effective value: the screen's own toggle, else the remembered preference. */
    val autoAdvance: Boolean,
    val pending: ImmutableCollection<PendingGrade>,
    val rounding: ResultRounding,
    /** Effective "Swap axes" of the desktop grid; last and defaulted so the phone-only call sites stay unchanged. */
    val axesSwapped: Boolean = false,
    /**
     * The stored grade scales, where the name of a removed level is looked up. Null = the release switch is off, and a
     * grade whose level is gone reads as not graded (#122).
     */
    val goneLevelScales: ImmutableList<GradeScale>? = null,
)

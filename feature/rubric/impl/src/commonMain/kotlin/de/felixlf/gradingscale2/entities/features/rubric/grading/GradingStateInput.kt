package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableCollection

/** Everything the UIState is built from, named instead of a long parameter list. */
internal data class GradingStateInput(
    val stored: StoredEvaluation,
    val results: GradingResults,
    val studentId: String?,
    val sheet: GradingSheet?,
    /** Effective value: the screen's own toggle, else the remembered preference. */
    val autoAdvance: Boolean,
    val pending: ImmutableCollection<PendingGrade>,
    /** Effective "Swap axes" of the desktop grid; last and defaulted so the phone-only call sites stay unchanged. */
    val axesSwapped: Boolean = false,
)

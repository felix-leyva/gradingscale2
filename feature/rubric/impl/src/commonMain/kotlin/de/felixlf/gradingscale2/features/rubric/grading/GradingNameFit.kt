package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** How the normal header writes a student's name, so that a small phone keeps 280 dp for the criteria (issue #68, AC-4). */
internal enum class GradingNameFit(val fontSize: TextUnit) {
    /** Full size; [LongNameTextAutoSize] makes it smaller from the third line on. */
    Normal(22.sp),

    /** In full size one word would push previous / next onto a row of their own. */
    WideWord(14.sp),

    /** Needs a fourth line although its letters are small already, so the header saves room wherever it can. */
    VeryLong(12.sp),
}

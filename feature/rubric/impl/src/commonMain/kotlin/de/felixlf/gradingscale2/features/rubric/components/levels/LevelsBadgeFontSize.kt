package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadgeStyle

private const val MAX_FULL_SIZE_GRADE_BADGE_LENGTH = 2

/**
 * Levels-step badge type (design): 32 dp grade circles use 18 sp serif for "1"…"15" and 14 sp for 3+ characters
 * ("1,0", "E1+") so they never clip; 28 dp ramp squares use 13 sp.
 */
internal fun levelsBadgeFontSize(style: LevelBadgeStyle, text: String): TextUnit = when (style) {
    LevelBadgeStyle.Grade -> if (text.length <= MAX_FULL_SIZE_GRADE_BADGE_LENGTH) 18.sp else 14.sp
    is LevelBadgeStyle.Ramp -> 13.sp
}

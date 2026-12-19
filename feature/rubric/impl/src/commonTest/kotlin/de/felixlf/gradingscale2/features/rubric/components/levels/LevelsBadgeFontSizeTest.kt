package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadgeStyle
import kotlin.test.Test
import kotlin.test.assertEquals

class LevelsBadgeFontSizeTest {

    @Test
    fun levelsBadgeFontSize_table() {
        assertEquals(
            listOf(18.sp, 18.sp, 14.sp, 14.sp, 14.sp),
            listOf("1", "15", "1,0", "1,00", "15 (1+)").map { levelsBadgeFontSize(LevelBadgeStyle.Grade, it) },
        )
        assertEquals(13.sp, levelsBadgeFontSize(LevelBadgeStyle.Ramp(0), "1"))
        assertEquals(13.sp, levelsBadgeFontSize(LevelBadgeStyle.Ramp(7), "12"))
    }
}

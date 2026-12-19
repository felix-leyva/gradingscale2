package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

class DescriptorBadgeFontSizeTest {

    @Test
    fun descriptorBadgeFontSize_unchanged() {
        assertEquals(20.sp, descriptorBadgeFontSize(isGrade = true, isLarge = true, isLong = false))
        assertEquals(17.sp, descriptorBadgeFontSize(isGrade = true, isLarge = true, isLong = true))
        assertEquals(16.sp, descriptorBadgeFontSize(isGrade = true, isLarge = false, isLong = false))
        assertEquals(14.sp, descriptorBadgeFontSize(isGrade = true, isLarge = false, isLong = true))
        assertEquals(16.sp, descriptorBadgeFontSize(isGrade = false, isLarge = true, isLong = false))
        assertEquals(16.sp, descriptorBadgeFontSize(isGrade = false, isLarge = true, isLong = true))
        assertEquals(13.sp, descriptorBadgeFontSize(isGrade = false, isLarge = false, isLong = false))
        assertEquals(13.sp, descriptorBadgeFontSize(isGrade = false, isLarge = false, isLong = true))
    }
}

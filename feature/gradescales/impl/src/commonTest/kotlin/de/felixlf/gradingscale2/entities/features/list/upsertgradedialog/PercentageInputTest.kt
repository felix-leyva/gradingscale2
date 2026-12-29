package de.felixlf.gradingscale2.entities.features.list.upsertgradedialog

import de.felixlf.gradingscale2.entities.models.Grade
import kotlin.test.Test
import kotlin.test.assertEquals

class PercentageInputTest {
    private val aThird = Grade(namedGrade = "C", percentage = 1.0 / 3, idOfGradeScale = "s", nameOfScale = "S", uuid = "c")

    @Test
    fun theUntouchedText_keepsTheStoredFraction_withEitherSeparator() {
        val shown = aThird.percentageInputText()

        assertEquals(1.0 / 3, shown.toFraction(aThird))
        assertEquals(1.0 / 3, shown.replace('.', ',').toFraction(aThird))
    }

    @Test
    fun aChangedText_isParsed_withEitherSeparator() {
        assertEquals(0.725, "72,5".toFraction(aThird))
        assertEquals(0.725, "72.5".toFraction(aThird))
    }
}

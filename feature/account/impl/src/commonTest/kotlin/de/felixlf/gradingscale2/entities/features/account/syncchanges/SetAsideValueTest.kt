package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.features.account.common.setAsideGrade
import kotlin.test.Test
import kotlin.test.assertEquals

class SetAsideValueTest {
    @Test
    fun aChosenLevelIsItsNameAlone() =
        assertEquals(SetAsideValue.Level("Good", exactPercentText = null), SetAsideValue.of(setAsideGrade()))

    @Test
    fun aTypedPercentageStandsWithTheLevel_asItWasTyped() = assertEquals(
        SetAsideValue.Level("Good", exactPercentText = "91.99"),
        SetAsideValue.of(setAsideGrade(percent = 0.9198999999999999, exactPercent = 0.9198999999999999)),
    )

    @Test
    fun withoutALevelNameItIsThePercentage() {
        assertEquals(SetAsideValue.Percent("75"), SetAsideValue.of(setAsideGrade(levelName = null)))
        assertEquals(SetAsideValue.Percent("61"), SetAsideValue.of(setAsideGrade(levelName = null, percent = 0.61, exactPercent = 0.61)))
    }

    @Test
    fun aDamagedGradeIsUnreadable_alsoWithALevelName() =
        listOf(1.01, -0.5, Double.NaN, Double.POSITIVE_INFINITY).forEach { damaged ->
            assertEquals(SetAsideValue.Unreadable, SetAsideValue.of(setAsideGrade(percent = null, exactPercent = damaged)), "$damaged")
        }

    @Test
    fun aGradeOfWhichNothingIsKnownIsUnreadable() =
        assertEquals(SetAsideValue.Unreadable, SetAsideValue.of(setAsideGrade(levelName = null, percent = null)))
}

package de.felixlf.gradingscale2.entities.usecases

import app.cash.turbine.test
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CalculationSettingsUseCasesTest {
    private val repository = FakePreferencesRepository()
    private val getSettings = GetCalculationSettingsUseCaseImpl(repository)
    private val setChosenGrade = SetChosenGradePercentageUseCaseImpl(repository)
    private val getStrategy = GetChosenGradeStrategyUseCaseImpl(getSettings)
    private val setDecimals = SetShownDecimalsUseCaseImpl(repository)
    private val getRounding = GetResultRoundingUseCaseImpl(getSettings)
    private val scale = GradeScale(
        id = "s",
        gradeScaleName = "S",
        totalPoints = 10.0,
        grades = persistentListOf(
            Grade("1", 0.92, "s", "S", "g1"),
            Grade("2", 0.81, "s", "S", "g2"),
            Grade("3", 0.0, "s", "S", "g3"),
        ),
    )

    @Test
    fun chosenGrade_set_isObservedThroughTheFlow() = runTest {
        getSettings().test {
            assertEquals(CalculationSettings(ChosenGradePercentage.Lowest), awaitItem())
            assertEquals(Some(Unit), setChosenGrade(ChosenGradePercentage.Highest))
            assertEquals(CalculationSettings(ChosenGradePercentage.Highest), awaitItem())
        }
    }

    @Test
    fun chosenGrade_failedWrite_returnsNoneAndKeepsTheOption() = runTest {
        repository.shouldFail = true
        getSettings().test {
            assertEquals(CalculationSettings(), awaitItem())
            assertTrue(setChosenGrade(ChosenGradePercentage.Middle).isNone())
            expectNoEvents()
        }
    }

    @Test
    fun strategy_followsTheSetting() = runTest {
        getStrategy().test {
            assertEquals(0.81, awaitItem().percentageOrNull(scale, "2"))
            setChosenGrade(ChosenGradePercentage.Middle)
            assertEquals(0.86, awaitItem().percentageOrNull(scale, "2"))
            setChosenGrade(ChosenGradePercentage.Highest)
            assertEquals(0.9199, awaitItem().percentageOrNull(scale, "2"))
        }
    }

    @Test
    fun shownDecimals_set_areObservedAndKeepTheChosenGrade() = runTest {
        setChosenGrade(ChosenGradePercentage.Middle)
        getSettings().test {
            assertEquals(ShownDecimals.Two, awaitItem().decimals)
            assertEquals(Some(Unit), setDecimals(ShownDecimals.Whole))
            assertEquals(CalculationSettings(ChosenGradePercentage.Middle, ShownDecimals.Whole), awaitItem())
        }
    }

    @Test
    fun shownDecimals_failedWrite_returnsNoneAndKeepsTheOption() = runTest {
        repository.shouldFail = true
        getSettings().test {
            assertEquals(CalculationSettings(), awaitItem())
            assertTrue(setDecimals(ShownDecimals.One).isNone())
            expectNoEvents()
        }
    }

    @Test
    fun rounding_followsTheDecimalsAndIgnoresTheChosenGrade() = runTest {
        getRounding().test {
            assertEquals("56.67", awaitItem().percentText(17.0 / 30, scale))
            setChosenGrade(ChosenGradePercentage.Highest)
            expectNoEvents()
            setDecimals(ShownDecimals.One)
            assertEquals("56.7", awaitItem().percentText(17.0 / 30, scale))
            setDecimals(ShownDecimals.Whole)
            assertEquals("57", awaitItem().percentText(17.0 / 30, scale))
        }
    }

    @Test
    fun strategy_highestHasTheShownDecimals() = runTest {
        setChosenGrade(ChosenGradePercentage.Highest)
        getStrategy().test {
            assertEquals(0.9199, awaitItem().percentageOrNull(scale, "2"))
            setDecimals(ShownDecimals.Whole)
            assertEquals(0.91, awaitItem().percentageOrNull(scale, "2"))
        }
    }
}

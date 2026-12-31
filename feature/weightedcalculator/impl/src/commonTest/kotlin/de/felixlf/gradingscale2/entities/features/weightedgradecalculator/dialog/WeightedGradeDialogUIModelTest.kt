package de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.TestStateProducer
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class modelTest {

    // Test data
    private val testGradeScaleName = "Test Grade Scale"
    private val testGradeScaleId = "test-scale-id"
    private val testGrades = persistentListOf(
        Grade(namedGrade = "A", percentage = 0.9, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-A"),
        Grade(namedGrade = "B", percentage = 0.8, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-B"),
        Grade(namedGrade = "C", percentage = 0.7, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-C"),
        Grade(namedGrade = "D", percentage = 0.6, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-D"),
        Grade(namedGrade = "F", percentage = 0.5, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID-F"),
    )
    private val testGradeScale = GradeScale(
        id = testGradeScaleId,
        gradeScaleName = testGradeScaleName,
        grades = testGrades,
        totalPoints = 10.0,
    )

    private val testWeightedGrade = WeightedGrade(
        percentage = 0.75,
        weight = 2.0,
        uuid = "TEST-UUID",
    )

    private val strategies = MutableStateFlow(CalculationStrategies.default)

    private val roundings = MutableStateFlow(CalculationStrategies.defaultRounding)

    private fun choose(option: ChosenGradePercentage) {
        strategies.value = CalculationStrategies.chosenGrade(CalculationSettings(chosenGrade = option))
    }

    private fun TestScope.createModel(): WeightedGradeDialogUIModelWithEvents {
        return WeightedGradeDialogUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getChosenGradeStrategyUseCase = { strategies },
            getResultRoundingUseCase = { roundings },
        )
    }

    @Test
    fun initialStateHasNullValues() = runTest {
        val model = createModel()

        model.uiState.test {
            val state = awaitItem()

            // Check initial values are null
            assertNull(state.gradeScale)
            assertNull(state.percentage)
            assertNull(state.weight)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun initCommandSetsInitialValues() = runTest {
        val model = createModel()

        model.uiState.test {
            // Get initial state
            val initialState = awaitItem()

            // Send Init command
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )

            // Get updated state
            val state = awaitItem()

            // Verify values were set correctly
            assertEquals(testGradeScale, state.gradeScale)
            assertEquals(testWeightedGrade.percentage, state.percentage)
            assertEquals(testWeightedGrade.weight, state.weight)

            // Check derived values are correct
            assertEquals("C", state.gradeNameString) // 75% should be C
            assertEquals("75", state.percentageString)
            assertEquals("2", state.weightString)
            assertEquals("1.5", state.relativeWeightString) // 0.75 * 2.0 = 1.5

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectGradeNameUpdatesPercentage() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Select grade name "A"
            model.sendCommand(WeightedGradeDialogCommand.SelectGradeName("A"))

            // Get updated state
            val state = awaitItem()

            // Verify percentage was updated to match "A" grade (0.9)
            assertEquals(0.9, state.percentage)
            assertEquals("A", state.gradeNameString)
            assertEquals("90", state.percentageString)
            assertEquals("1.8", state.relativeWeightString) // 0.9 * 2.0 = 1.8

            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun anotherOptionChangesNothingUntilAGradeIsChosenAgain() = runTest {
        val model = createModel()

        model.uiState.test {
            awaitItem()
            model.sendCommand(WeightedGradeDialogCommand.Init(weightedGrade = testWeightedGrade, gradeScale = testGradeScale))
            awaitItem()
            model.sendCommand(WeightedGradeDialogCommand.SelectGradeName("B"))
            assertEquals(0.8, awaitItem().percentage)

            choose(ChosenGradePercentage.Highest)
            runCurrent()
            expectNoEvents()
            assertEquals(0.8, model.uiState.value.percentage)

            // The grade that is selected already can be chosen again.
            model.sendCommand(WeightedGradeDialogCommand.SelectGradeName("B"))
            with(awaitItem()) {
                assertEquals(0.8999, percentage)
                assertEquals("B", gradeNameString)
                assertEquals("89.99", percentageString)
                // 1.7998 of 2: "1.8" would already earn the A.
                assertEquals("1.79", relativeWeightString)
            }

            choose(ChosenGradePercentage.Middle)
            runCurrent()
            expectNoEvents()
            model.sendCommand(WeightedGradeDialogCommand.SelectGradeName("B"))
            assertEquals(0.845, awaitItem().percentage)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aStoredGradeKeepsItsPercentageWithEveryOption() = runTest {
        val model = createModel()

        model.uiState.test {
            awaitItem()
            choose(ChosenGradePercentage.Highest)
            runCurrent()
            model.sendCommand(WeightedGradeDialogCommand.Init(weightedGrade = testWeightedGrade, gradeScale = testGradeScale))
            assertEquals(0.75, awaitItem().percentage)

            choose(ChosenGradePercentage.Middle)
            runCurrent()

            expectNoEvents()
            assertEquals(0.75, model.uiState.value.percentage)
        }
    }

    @Test
    fun otherDecimalsChangeTheTextsAtOnceAndNoNumber() = runTest {
        val model = createModel()

        model.uiState.test {
            awaitItem()
            val exact = testWeightedGrade.copy(percentage = 17.0 / 30.0, weight = 27.5)
            model.sendCommand(WeightedGradeDialogCommand.Init(weightedGrade = exact, gradeScale = testGradeScale))
            val before = awaitItem()
            assertEquals(listOf("56.67", "15.58", "27.5"), before.fieldTexts())

            roundings.value = CalculationStrategies.resultRounding(CalculationSettings(decimals = ShownDecimals.Whole))
            val whole = awaitItem()
            assertEquals(listOf("57", "16", "27.5"), whole.fieldTexts())
            assertEquals(exact.percentage, whole.percentage)
            assertEquals(exact.weight, whole.weight)
            assertEquals(before.gradeNameString, whole.gradeNameString)

            roundings.value = CalculationStrategies.defaultRounding
            assertEquals(before, awaitItem())
        }
    }

    /** The fields tell their own text from a change elsewhere by these numbers. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun theStateHasTheNumbersThatAreAccepted() = runTest {
        val model = createModel()
        model.sendCommand(WeightedGradeDialogCommand.Init(weightedGrade = testWeightedGrade, gradeScale = testGradeScale))

        listOf("-50", "0", "0,005", "0.01", "33.333", "99.995", "100", "150").forEach { text ->
            model.sendCommand(WeightedGradeDialogCommand.SetPercentage(text))
            runCurrent()
            assertEquals(acceptedPercent(text)!!, model.uiState.value.percentage100!!, 1e-9, "percentage $text")

            // The points come before the total: those above it raise it.
            model.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight(text))
            runCurrent()
            assertEquals(acceptedAmount(text)!!, model.uiState.value.points!!, 1e-9, "points $text")

            model.sendCommand(WeightedGradeDialogCommand.SetWeight(text))
            runCurrent()
            assertEquals(acceptedAmount(text), model.uiState.value.weight, "total $text")
        }
    }

    private fun WeightedGradeDialogUIState.fieldTexts() = listOf(percentageString, relativeWeightString, weightString)

    @Test
    fun selectNonExistentGradeNameDoesNothing() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Select a grade name that doesn't exist
            model.sendCommand(WeightedGradeDialogCommand.SelectGradeName("Z"))

            // Try to get updated state, but there should be none
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setPercentageUpdatesPercentage() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set percentage to 85%
            model.sendCommand(WeightedGradeDialogCommand.SetPercentage("85"))

            // Get updated state
            val state = awaitItem()

            // Verify percentage was updated
            assertEquals(0.85, state.percentage)
            assertEquals("B", state.gradeNameString) // 85% should be B
            assertEquals("85", state.percentageString)
            assertEquals("1.7", state.relativeWeightString) // 0.85 * 2.0 = 1.7

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setInvalidPercentageDoesNothing() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set an invalid percentage
            model.sendCommand(WeightedGradeDialogCommand.SetPercentage("not a number"))

            // Verify no state update
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun percentageOutOfRangeIsCoerced() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set percentage too high (150%)
            model.sendCommand(WeightedGradeDialogCommand.SetPercentage("150"))

            // Get updated state
            val state = awaitItem()

            // Verify percentage was coerced to 100%
            assertEquals(1.0, state.percentage)
            assertEquals("A", state.gradeNameString) // 100% should be A
            assertEquals("100", state.percentageString)

            // Set percentage too low (-50%)
            model.sendCommand(WeightedGradeDialogCommand.SetPercentage("-50"))

            // Get updated state
            val state2 = awaitItem()

            // Verify percentage was coerced to 0%
            assertEquals(0.0, state2.percentage)
            assertEquals("F", state2.gradeNameString) // 0% should be F
            assertEquals("0", state2.percentageString)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setWeightUpdatesWeight() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set weight to 3.5
            model.sendCommand(WeightedGradeDialogCommand.SetWeight("3.5"))

            // Get updated state
            val state = awaitItem()

            // Verify weight was updated
            assertEquals(3.5, state.weight)
            assertEquals("C", state.gradeNameString) // Grade should not change
            assertEquals("75", state.percentageString) // Percentage should not change
            assertEquals("2.63", state.relativeWeightString) // 0.75 * 3.5 = 2.625, rounded to 2.63

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setInvalidWeightDoesNothing() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set an invalid weight
            model.sendCommand(WeightedGradeDialogCommand.SetWeight("not a number"))

            // Verify no state update
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun weightTooLowIsCoerced() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set weight too low (0)
            model.sendCommand(WeightedGradeDialogCommand.SetWeight("0"))

            // Get updated state
            val state = awaitItem()

            // Verify weight was coerced to 0.01 (minimum allowed)
            assertEquals(0.01, state.weight)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setRelativeWeightUpdatesPercentageWhenBelowWeight() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set relative weight to 1.0 (below current weight of 2.0)
            model.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight("1.0"))

            // Get updated state
            val state = awaitItem()

            // Verify percentage was updated to 0.5 (1.0/2.0)
            assertEquals(0.5, state.percentage)
            assertEquals(2.0, state.weight) // Weight should not change
            assertEquals("F", state.gradeNameString) // 50% should be F
            assertEquals("50", state.percentageString)
            assertEquals("1", state.relativeWeightString)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setRelativeWeightUpdatesWeightWhenAboveWeight() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set relative weight to 3.0 (above current weight of 2.0)
            model.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight("3.0"))

            // Get updated state
            val state = awaitItem()

            // Verify weight was updated to 3.0 and percentage to 100%
            assertEquals(1.0, state.percentage)
            assertEquals(3.0, state.weight)
            assertEquals("A", state.gradeNameString) // 100% should be A
            assertEquals("100", state.percentageString)
            assertEquals("3", state.relativeWeightString)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setInvalidRelativeWeightDoesNothing() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set an invalid relative weight
            model.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight("not a number"))

            // Verify no state update
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun relativeWeightTooLowIsCoerced() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Initialize model
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            // Set relative weight too low (0)
            model.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight("0"))

            // Get updated state
            val state = awaitItem()

            // Verify percentage was updated based on minimum 0.01 relative weight
            assertEquals(0.005, state.percentage) // 0.01/2.0
            assertEquals(2.0, state.weight)
            assertEquals("0.5", state.percentageString) // 0.5% (rounded)
            assertEquals("0.01", state.relativeWeightString)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setRelativeWeightWithNoWeightDoesNothing() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Don't initialize with weight

            // Try to set relative weight without weight set
            model.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight("1.0"))

            // Verify no state update
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectGradeNameWithNoGradeScale() = runTest {
        val model = createModel()

        model.uiState.test {
            // Skip initial state
            awaitItem()

            // Try to select a grade name without grade scale
            model.sendCommand(WeightedGradeDialogCommand.SelectGradeName("A"))

            // Verify no state update
            expectNoEvents()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setPercentageWithLocaleCommaUpdatesPercentage() = runTest {
        val model = createModel()

        model.uiState.test {
            awaitItem()
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            model.sendCommand(WeightedGradeDialogCommand.SetPercentage("85,5"))
            val state = awaitItem()
            assertEquals(0.855, state.percentage)
            assertEquals("85.5", state.percentageString)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setWeightAndRelativeWeightWithLocaleCommaUpdateState() = runTest {
        val model = createModel()

        model.uiState.test {
            awaitItem()
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            model.sendCommand(WeightedGradeDialogCommand.SetWeight("3,5"))
            val weightUpdated = awaitItem()
            assertEquals(3.5, weightUpdated.weight)

            model.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight("1,75"))
            val relUpdated = awaitItem()
            assertEquals(0.5, relUpdated.percentage)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun nonFiniteInputsAreIgnored() = runTest {
        val model = createModel()

        model.uiState.test {
            awaitItem()
            model.sendCommand(
                WeightedGradeDialogCommand.Init(
                    weightedGrade = testWeightedGrade,
                    gradeScale = testGradeScale,
                ),
            )
            awaitItem()

            listOf("NaN", "1e400", "Infinity", "-Infinity").forEach { nonFinite ->
                model.sendCommand(WeightedGradeDialogCommand.SetPercentage(nonFinite))
                model.sendCommand(WeightedGradeDialogCommand.SetWeight(nonFinite))
                model.sendCommand(WeightedGradeDialogCommand.SetRelativeWeight(nonFinite))
                testScheduler.runCurrent()
                expectNoEvents()
                assertEquals(testWeightedGrade.percentage, model.uiState.value.percentage)
                assertEquals(testWeightedGrade.weight, model.uiState.value.weight)
            }

            cancelAndIgnoreRemainingEvents()
        }
    }
}

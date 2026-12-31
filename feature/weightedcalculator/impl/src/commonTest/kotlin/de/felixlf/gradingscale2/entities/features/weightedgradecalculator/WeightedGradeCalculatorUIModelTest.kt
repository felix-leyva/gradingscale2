package de.felixlf.gradingscale2.entities.features.weightedgradecalculator

import app.cash.turbine.test
import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.TestStateProducer
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.DeleteWeightedGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllWeightedGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.UpsertWeightedGradeUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeightedGradeCalculatorUIModelTest {

    // Test data
    private val testGradeScaleName = "Test Grade Scale"
    private val testGradeScaleId = "test-scale-id"
    private val testGrades = persistentListOf(
        Grade(namedGrade = "A", percentage = 0.9, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID"),
        Grade(namedGrade = "B", percentage = 0.8, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID"),
        Grade(namedGrade = "C", percentage = 0.7, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID"),
        Grade(namedGrade = "D", percentage = 0.6, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID"),
        Grade(namedGrade = "F", percentage = 0.5, idOfGradeScale = testGradeScaleId, nameOfScale = testGradeScaleName, uuid = "UUID"),
    )
    private val testGradeScale = GradeScale(
        id = testGradeScaleId,
        gradeScaleName = testGradeScaleName,
        grades = testGrades,
        totalPoints = 10.0,
    )
    private val testGradeScaleNameAndId = GradeScaleNameAndId(
        name = testGradeScaleName,
        id = testGradeScaleId,
    )

    private val roundings = MutableStateFlow(CalculationStrategies.defaultRounding)

    // Track method calls
    private var getAllGradeScalesUseCaseCalled = false
    private var getGradeScaleByIdUseCaseCalled = false
    private var lastGradeScaleIdParam: String? = null
    private var lastSavedSelectedGradeScaleId: String? = null

    // Define functional interfaces
    private lateinit var getAllGradeScalesUseCase: GetAllGradeScalesUseCase
    private lateinit var getGradeScaleByIdUseCase: GetGradeScaleByIdUseCase

    private lateinit var getAllWeightedGradesUseCase: GetAllWeightedGradesUseCase

    private lateinit var upsertWeightedGradeUseCase: UpsertWeightedGradeUseCase

    private lateinit var deleteWeightedGradeUseCase: DeleteWeightedGradeUseCase

    // Subject under test
    private lateinit var weightedGradeCalculatorUIModel: WeightCalculatorUIModelWithEvents

    private lateinit var grades: MutableStateFlow<List<WeightedGrade>>

    @BeforeTest
    fun setup() {
        // Reset tracking variables
        getAllGradeScalesUseCaseCalled = false
        getGradeScaleByIdUseCaseCalled = false
        lastGradeScaleIdParam = null
        lastSavedSelectedGradeScaleId = null
        grades = MutableStateFlow(emptyList())

        // Create functional interface implementations
        getAllGradeScalesUseCase = GetAllGradeScalesUseCase {
            getAllGradeScalesUseCaseCalled = true
            flowOf(persistentListOf(testGradeScale))
        }

        getGradeScaleByIdUseCase = GetGradeScaleByIdUseCase { id ->
            getGradeScaleByIdUseCaseCalled = true
            lastGradeScaleIdParam = id
            flowOf(if (id == testGradeScaleId) testGradeScale else null)
        }

        getAllWeightedGradesUseCase = GetAllWeightedGradesUseCase {
            grades.map { it.toImmutableList() }
        }

        upsertWeightedGradeUseCase = UpsertWeightedGradeUseCase { grade ->
            option {
                // Update existing grade with same UUID, or add new grade
                val existingGradeIndex = grades.value.indexOfFirst { it.uuid == grade.uuid }
                if (existingGradeIndex >= 0) {
                    val updatedList = grades.value.toMutableList()
                    updatedList[existingGradeIndex] = grade
                    grades.value = updatedList
                    1
                } else {
                    grades.value = grades.value + grade
                    1
                }
            }
        }

        deleteWeightedGradeUseCase = DeleteWeightedGradeUseCase { id ->
            option {
                grades.value = grades.value.filterNot { it.uuid == id }
            }
        }
    }

    private fun TestScope.initSUT(initialSavedScaleId: String? = null) {
        // Create the model with test scope
        weightedGradeCalculatorUIModel = WeightCalculatorUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getAllGradeScales = getAllGradeScalesUseCase,
            getGradeScaleByIdUseCase = getGradeScaleByIdUseCase,
            getAllWeightedGradesUseCase = getAllWeightedGradesUseCase,
            upsertWeightedGradeUseCase = upsertWeightedGradeUseCase,
            deleteWeightedGradeUseCase = deleteWeightedGradeUseCase,
            getLastSelectedGradeScaleIdUseCase = { initialSavedScaleId },
            setLastSelectedGradeScaleIdUseCase = { id ->
                lastSavedSelectedGradeScaleId = id
                Option(Unit)
            },
            getResultRoundingUseCase = { roundings },
        )
    }

    @Test
    fun initialStateShouldLoadGradeScales() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // First emission might be the default state with isLoading=true
            val initialState = awaitItem()

            // Verify initial loading state
            assertTrue(initialState.isLoading)
            // Advance until the loading is done
            val intermediateState = awaitItem()

            // Verify
            assertTrue(getAllGradeScalesUseCaseCalled)
            assertEquals(1, intermediateState.gradeScaleNameAndIds.size)
            assertEquals(testGradeScaleNameAndId.name, intermediateState.gradeScaleNameAndIds[0].name)
            assertEquals(testGradeScaleNameAndId.id, intermediateState.gradeScaleNameAndIds[0].id)
            assertFalse(intermediateState.isLoading)
            assertNull(intermediateState.selectedGradeScale)
            assertTrue(intermediateState.grades.isEmpty())

            // Clean up any remaining emissions
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldSelectGradeScaleWhenSelectGradeScaleCommandIsSent() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // Get to stable state
            awaitItem() // Skip initial loading state
            awaitItem() // Get loaded state

            // Reset tracking
            getGradeScaleByIdUseCaseCalled = false
            lastGradeScaleIdParam = null

            // Act: select grade scale
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.SelectGradeScale(testGradeScaleId))
            awaitItem()
            // Get state after selection
            val state = awaitItem()

            // Verify
            assertTrue(getGradeScaleByIdUseCaseCalled)
            assertEquals(testGradeScaleId, lastGradeScaleIdParam)
            assertEquals(testGradeScaleId, lastSavedSelectedGradeScaleId)
            assertEquals(testGradeScaleId, state.selectedGradeScale?.id)
            assertEquals(testGradeScaleName, state.selectedGradeScale?.gradeScaleName)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldRestoreSavedSelectedGradeScaleIdOnLaunch() = runTest {
        initSUT(initialSavedScaleId = testGradeScaleId)

        weightedGradeCalculatorUIModel.uiState.test {
            awaitItem() // Skip initial loading
            var state = awaitItem()
            if (state.selectedGradeScale == null) {
                state = awaitItem()
            }
            assertEquals(testGradeScaleId, state.selectedGradeScale?.id)
            assertEquals(testGradeScaleName, state.selectedGradeScale?.gradeScaleName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldAddGradeAtEndWhenCommandIsSent() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // Get to stable state
            awaitItem() // Skip initial loading state
            awaitItem() // Get loaded state

            // Select the grade first to be able to see it in selectedGrade
            val newGrade = WeightedGrade(0.0, 0.0, "UUID")

            // Act: add grade at position 0 (beginning/end since list is empty)
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 0,
                    grade = newGrade,
                ),
            )

            // Get updated state after adding
            awaitItem()

            // Now select the grade
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.SelectGrade("UUID"))

            // Get updated state after selection
            val stateAfterSelection = awaitItem()

            // Verify
            assertEquals(1, stateAfterSelection.grades.size)
            assertEquals(newGrade, stateAfterSelection.grades[0])
            assertEquals(newGrade, stateAfterSelection.selectedGrade)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldAddGradeAtPositionWhenCommandIsSent() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // Get to stable state
            awaitItem() // Skip initial loading state
            awaitItem() // Get loaded state

            // Setup: Add two grades first to make room for insertion
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 0,
                    grade = WeightedGrade(0.85, 1.0, "UUID1"),
                ),
            )
            awaitItem()

            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 1,
                    grade = WeightedGrade(0.75, 2.0, "UUID2"),
                ),
            )
            awaitItem()

            // Act: add grade at specific position
            val position = 1
            val newGrade = WeightedGrade(0.8, 1.5, "UUID3")
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = position,
                    grade = newGrade,
                ),
            )

            // Get updated state after adding
            awaitItem()

            // Now select the newly added grade
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.SelectGrade("UUID3"))

            // Get updated state after selection
            val stateAfterSelection = awaitItem()

            // Verify the grade is in the expected state - we need to find it by UUID instead of position
            assertEquals(3, stateAfterSelection.grades.size)
            val addedGrade = stateAfterSelection.grades.first { it.uuid == "UUID3" }
            assertEquals(newGrade, addedGrade)
            assertEquals(newGrade, stateAfterSelection.selectedGrade)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldUpdateGradeWhenUpdateGradeCommandIsSent() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // Get to stable state
            awaitItem() // Skip initial loading state
            awaitItem() // Get loaded state

            // Setup: Add a grade first
            val initialGrade = WeightedGrade(0.0, 0.0, "UUID")
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 0,
                    grade = initialGrade,
                ),
            )
            awaitItem()

            // Select the grade first
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.SelectGrade("UUID"))
            val stateSelected = awaitItem()
            assertEquals("UUID", stateSelected.selectedGrade?.uuid)

            // Act: update the grade
            val updatedGrade = WeightedGrade(0.85, 2.0, "UUID")
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.UpdateGrade(updatedGrade),
            )

            // Get updated state
            val state = awaitItem()

            // Verify
            assertEquals(1, state.grades.size)
            assertEquals(0.85, state.grades[0].percentage)
            assertEquals(2.0, state.grades[0].weight)
            assertNull(state.selectedGrade)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldRemoveGradeWhenRemoveGradeCommandIsSent() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // Get to stable state
            awaitItem() // Skip initial loading state
            awaitItem() // Get loaded state

            // Setup: Add two grades first
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 0,
                    grade = WeightedGrade(0.85, 1.0, "UUID1"),
                ),
            )
            awaitItem()

            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 1,
                    grade = WeightedGrade(0.75, 2.0, "UUID2"),
                ),
            )
            // Get state after adding both grades
            val stateAfterAdd = awaitItem()

            // Verify initial state
            assertEquals(2, stateAfterAdd.grades.size)

            // Select the grade first
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.SelectGrade("UUID1"))
            val stateSelected = awaitItem()
            assertEquals("UUID1", stateSelected.selectedGrade?.uuid)

            // Act: remove the first grade
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.RemoveGrade("UUID1"))

            // Get updated state
            val state = awaitItem()

            // Verify
            assertEquals(1, state.grades.size)
            assertEquals(0.75, state.grades[0].percentage)
            assertEquals(2.0, state.grades[0].weight)
            assertNull(state.selectedGrade)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun weightedGradesShouldContainCorrectGradeNamesWhenGradeScaleIsSelected() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // Get to stable state
            awaitItem() // Skip initial loading state
            awaitItem() // Get loaded state

            // Setup: Select grade scale and add some grades
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.SelectGradeScale(testGradeScaleId))
            awaitItem()
            awaitItem()

            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 0,
                    grade = WeightedGrade(0.85, 1.0, "UUID1"),
                ),
            )
            awaitItem()

            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 1,
                    grade = WeightedGrade(0.75, 2.0, "UUID2"),
                ),
            )

            // Get updated state
            val state = awaitItem()

            // Verify weighted grades have correct names
            assertEquals(2, state.weightedGrades.size)
            assertEquals("B", state.weightedGrades[0].name) // 85% should be B
            assertEquals("C", state.weightedGrades[1].name) // 75% should be C

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun otherDecimalsChangeTheTextsAtOnceAndNoStoredGrade() = runTest {
        val stored = WeightedGrade(percentage = 17.0 / 30.0, weight = 30.0, uuid = "exact")
        grades.value = listOf(stored)
        initSUT(initialSavedScaleId = testGradeScaleId)
        val uiState = weightedGradeCalculatorUIModel.uiState
        fun texts() = uiState.value.weightedGrades.single().percentText to uiState.value.weightedGradeSummary?.weightedPercentage
        runCurrent()
        assertEquals("56.67" to "56.67 %", texts())

        roundings.value = CalculationStrategies.resultRounding(CalculationSettings(decimals = ShownDecimals.Whole))
        runCurrent()

        assertEquals("57" to "57 %", texts())
        assertEquals(listOf(stored), grades.value)
        assertEquals(stored, uiState.value.weightedGrades.single().grade)

        roundings.value = CalculationStrategies.defaultRounding
        runCurrent()
        assertEquals("56.67" to "56.67 %", texts())
    }

    @Test
    fun weightedGradesShouldBeEmptyWhenNoGradeScaleIsSelected() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // Get to stable state
            awaitItem() // Skip initial loading state
            awaitItem() // Get loaded state

            // Setup: Add grades without selecting a grade scale
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 0,
                    grade = WeightedGrade(0.85, 1.0, "UUID1"),
                ),
            )
            awaitItem()

            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 1,
                    grade = WeightedGrade(0.75, 2.0, "UUID2"),
                ),
            )

            // Get updated state
            val state = awaitItem()

            // Verify weighted grades list is empty when no grade scale is selected
            assertTrue(state.weightedGrades.isEmpty())

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldHandleMultipleUpdatesCorrectly() = runTest {
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            // Get to stable state
            awaitItem() // Skip initial loading state
            awaitItem() // Get loaded state

            // Select grade scale
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.SelectGradeScale(testGradeScaleId))
            awaitItem()
            awaitItem()

            // Add first grade
            val firstGrade = WeightedGrade(0.85, 1.0, "UUID1")
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 0,
                    grade = firstGrade,
                ),
            )
            val stateAfterFirstAdd = awaitItem()
            assertEquals(1, stateAfterFirstAdd.grades.size)
            assertEquals(0.85, stateAfterFirstAdd.grades[0].percentage)

            // Update the grade
            val updatedGrade = WeightedGrade(0.95, 3.0, "UUID1")
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.UpdateGrade(updatedGrade),
            )
            val stateAfterUpdate = awaitItem()
            assertEquals(0.95, stateAfterUpdate.grades[0].percentage)
            assertEquals(3.0, stateAfterUpdate.grades[0].weight)
            assertEquals("A", stateAfterUpdate.weightedGrades[0].name) // 95% should be A

            // Add second grade
            weightedGradeCalculatorUIModel.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 1,
                    grade = WeightedGrade(0.65, 2.0, "UUID2"),
                ),
            )
            val stateAfterSecondAdd = awaitItem()
            assertEquals(2, stateAfterSecondAdd.grades.size)

            // Remove first grade
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.RemoveGrade("UUID1"))
            val finalState = awaitItem()
            assertEquals(1, finalState.grades.size)
            assertEquals(0.65, finalState.grades[0].percentage)
            assertEquals("D", finalState.weightedGrades[0].name) // 65% should be D

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun recompositionsOnSelectGradeDoNotRecreateOrRecollectFlows() = runTest {
        var allGradeScalesCalls = 0
        var allGradeScalesCollections = 0
        var gradeScaleByIdCalls = 0
        var gradeScaleByIdCollections = 0
        var allWeightedGradesCalls = 0
        var allWeightedGradesCollections = 0
        var roundingCalls = 0
        var roundingCollections = 0

        val sut = WeightCalculatorUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getAllGradeScales = GetAllGradeScalesUseCase {
                allGradeScalesCalls++
                flowOf(persistentListOf(testGradeScale)).onStart { allGradeScalesCollections++ }
            },
            getGradeScaleByIdUseCase = GetGradeScaleByIdUseCase { id ->
                gradeScaleByIdCalls++
                flowOf(if (id == testGradeScaleId) testGradeScale else null).onStart { gradeScaleByIdCollections++ }
            },
            getAllWeightedGradesUseCase = GetAllWeightedGradesUseCase {
                allWeightedGradesCalls++
                grades.map { it.toImmutableList() }.onStart { allWeightedGradesCollections++ }
            },
            upsertWeightedGradeUseCase = upsertWeightedGradeUseCase,
            deleteWeightedGradeUseCase = deleteWeightedGradeUseCase,
            getResultRoundingUseCase = {
                roundingCalls++
                roundings.onStart { roundingCollections++ }
            },
            getLastSelectedGradeScaleIdUseCase = { null },
            setLastSelectedGradeScaleIdUseCase = { Option(Unit) },
        )

        sut.uiState.test {
            var current = awaitItem()
            while (current.isLoading) {
                current = awaitItem()
            }

            sut.sendCommand(WeightedCalculatorCommand.SelectGradeScale(testGradeScaleId))
            while (current.selectedGradeScale?.id != testGradeScaleId) {
                current = awaitItem()
            }

            sut.sendCommand(
                WeightedCalculatorCommand.AddGradeAtPos(
                    position = 0,
                    grade = WeightedGrade(0.85, 1.0, "UUID1"),
                ),
            )
            while (current.grades.isEmpty()) {
                current = awaitItem()
            }

            sut.sendCommand(WeightedCalculatorCommand.SelectGrade("UUID1"))
            assertEquals("UUID1", awaitItem().selectedGrade?.uuid)
            sut.sendCommand(WeightedCalculatorCommand.SelectGrade(null))
            assertNull(awaitItem().selectedGrade)
            sut.sendCommand(WeightedCalculatorCommand.SelectGrade("UUID1"))
            assertEquals("UUID1", awaitItem().selectedGrade?.uuid)

            assertEquals(1, allGradeScalesCalls)
            assertEquals(1, allGradeScalesCollections)
            assertEquals(1, gradeScaleByIdCalls)
            assertEquals(1, gradeScaleByIdCollections)
            assertEquals(1, allWeightedGradesCalls)
            assertEquals(1, allWeightedGradesCollections)
            assertEquals(1, roundingCalls)
            assertEquals(1, roundingCollections)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun slowPreferenceLoadDoesNotOverwriteEarlierScaleSelection() = runTest {
        val secondScaleId = "scale-2"
        val secondScale = testGradeScale.copy(id = secondScaleId, gradeScaleName = "Second Scale")
        val savedIdDeferred = CompletableDeferred<String?>()

        val sut = WeightCalculatorUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getAllGradeScales = { flowOf(persistentListOf(testGradeScale, secondScale)) },
            getGradeScaleByIdUseCase = { id ->
                flowOf(
                    when (id) {
                        testGradeScaleId -> testGradeScale
                        secondScaleId -> secondScale
                        else -> null
                    },
                )
            },
            getAllWeightedGradesUseCase = getAllWeightedGradesUseCase,
            upsertWeightedGradeUseCase = upsertWeightedGradeUseCase,
            deleteWeightedGradeUseCase = deleteWeightedGradeUseCase,
            getLastSelectedGradeScaleIdUseCase = { savedIdDeferred.await() },
            setLastSelectedGradeScaleIdUseCase = { Option(Unit) },
            getResultRoundingUseCase = { roundings },
        )

        sut.uiState.test {
            var current = awaitItem()
            while (current.isLoading) {
                current = awaitItem()
            }

            sut.sendCommand(WeightedCalculatorCommand.SelectGradeScale(secondScaleId))
            runCurrent()
            assertEquals(secondScaleId, sut.uiState.value.selectedGradeScale?.id)

            savedIdDeferred.complete(testGradeScaleId)
            runCurrent()
            assertEquals(secondScaleId, sut.uiState.value.selectedGradeScale?.id)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun withoutScalesLoadingEnds_andTheStoredGradesReturnWithAScale() = runTest {
        val scales = MutableStateFlow(persistentListOf<GradeScale>())
        val stored = WeightedGrade(0.85, 2.0, "UUID1")
        grades.value = listOf(stored)
        getAllGradeScalesUseCase = GetAllGradeScalesUseCase { scales }
        getGradeScaleByIdUseCase = GetGradeScaleByIdUseCase { id -> scales.map { list -> list.find { it.id == id } } }
        initSUT()

        weightedGradeCalculatorUIModel.uiState.test {
            assertTrue(awaitItem().isLoading)
            runCurrent()
            val withoutScales = expectMostRecentItem()
            assertFalse(withoutScales.isLoading)
            assertTrue(withoutScales.hasNoGradeScales)
            assertEquals(listOf(stored), withoutScales.grades)

            scales.value = persistentListOf(testGradeScale)
            weightedGradeCalculatorUIModel.sendCommand(WeightedCalculatorCommand.SelectGradeScale(testGradeScaleId))
            runCurrent()
            val withScale = expectMostRecentItem()
            assertFalse(withScale.hasNoGradeScales)
            assertEquals(listOf(stored), withScale.weightedGrades.map { it.grade })
            assertEquals(listOf(stored), grades.value)
        }
    }
}

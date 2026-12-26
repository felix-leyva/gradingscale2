package de.felixlf.gradingscale2.entities.features.list.upsertgradedialog

import app.cash.turbine.test
import arrow.core.Either
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.TestStateProducer
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.usecases.GetGradeByUUIDUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.InsertGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.InsertGradeUseCaseError
import de.felixlf.gradingscale2.entities.usecases.UpsertGradeUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpsertGradeUIFactoryTest {

    private val testScale = GradeScale(
        id = "scale-1",
        gradeScaleName = "Test Scale",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "A", percentage = 0.9, idOfGradeScale = "scale-1", nameOfScale = "Test Scale", uuid = "g-1"),
            Grade(namedGrade = "B", percentage = 0.8, idOfGradeScale = "scale-1", nameOfScale = "Test Scale", uuid = "g-2"),
        ),
    )

    private val sampleGrade = Grade(
        namedGrade = "A",
        percentage = 0.9,
        idOfGradeScale = "scale-1",
        nameOfScale = "Test Scale",
        uuid = "g-1",
    )

    private val gradeFlow = MutableStateFlow<Grade?>(sampleGrade)
    private val scaleFlow = MutableStateFlow<GradeScale?>(testScale)

    private var upsertedGrade: Grade? = null
    private var insertedGradeScaleId: String? = null
    private var insertedPercentage: Double? = null
    private var insertedNamedGrade: String? = null

    private lateinit var getGradeByUUIDUseCase: GetGradeByUUIDUseCase
    private lateinit var getGradeScaleByIdUseCase: GetGradeScaleByIdUseCase
    private lateinit var insertGradeUseCase: InsertGradeUseCase
    private lateinit var upsertGradeUseCase: UpsertGradeUseCase

    @BeforeTest
    fun setUp() {
        gradeFlow.value = sampleGrade
        scaleFlow.value = testScale
        upsertedGrade = null
        insertedGradeScaleId = null
        insertedPercentage = null
        insertedNamedGrade = null

        getGradeByUUIDUseCase = GetGradeByUUIDUseCase { uuid ->
            if (uuid == "g-1") gradeFlow else flowOf(null)
        }

        getGradeScaleByIdUseCase = GetGradeScaleByIdUseCase { id ->
            if (id == "scale-1") scaleFlow else flowOf(null)
        }

        insertGradeUseCase = InsertGradeUseCase { gradeScaleId, percentage, namedGrade ->
            insertedGradeScaleId = gradeScaleId
            insertedPercentage = percentage
            insertedNamedGrade = namedGrade
            Either.Right(Unit)
        }

        upsertGradeUseCase = UpsertGradeUseCase { grade ->
            upsertedGrade = grade
            Some(Unit)
        }
    }

    private fun TestScope.createSUT(): UpsertGradeUIFactory {
        return UpsertGradeUIFactory(
            getGradeByUUIDUseCase = getGradeByUUIDUseCase,
            insertGradeUseCase = insertGradeUseCase,
            upsertGradeUseCase = upsertGradeUseCase,
            getGradeScaleByIdUseCase = getGradeScaleByIdUseCase,
            stateProducer = TestStateProducer(backgroundScope),
        )
    }

    @Test
    fun initialState_hasNullFields() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            val state = awaitItem()
            assertNull(state.grade)
            assertNull(state.selectedGrade)
            assertNull(state.name)
            assertNull(state.percentage)
            assertNull(state.gradeScale)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setGradeScaleId_loadsGradeScale() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            awaitItem() // initial

            sut.sendCommand(UpsertGradeUIEvent.SetGradeScaleId("scale-1"))
            testScheduler.runCurrent()
            val state = awaitItem()

            assertEquals("scale-1", state.gradeScale?.id)
            assertEquals("Test Scale", state.gradeScale?.gradeScaleName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setGradeUUID_loadsGradeAndPopulatesFields() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            awaitItem() // initial

            sut.sendCommand(UpsertGradeUIEvent.SetGradeUUID("g-1"))
            testScheduler.runCurrent()
            var loadedState = awaitItem()
            while (loadedState.gradeScale == null) {
                loadedState = awaitItem()
            }

            assertEquals("g-1", loadedState.selectedGrade?.uuid)
            assertEquals("A", loadedState.name)
            assertEquals("90", loadedState.percentage)
            assertEquals("scale-1", loadedState.gradeScale.id)
            assertTrue(loadedState.isSaveButtonEnabled)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun setGradeNameAndPercentage_updatesState() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()

            sut.sendCommand(UpsertGradeUIEvent.SetGradeName("New Grade"))
            testScheduler.runCurrent()
            val nameState = awaitItem()
            assertEquals("New Grade", nameState.name)

            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("75"))
            testScheduler.runCurrent()
            val pctState = awaitItem()
            assertEquals("75", pctState.percentage)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun save_withLoadedGrade_updatesExistingGrade() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeUUID("g-1"))
            testScheduler.runCurrent()
            var state = awaitItem()
            while (!state.isSaveButtonEnabled) {
                state = awaitItem()
            }
            assertTrue(state.isSaveButtonEnabled)

            sut.sendCommand(UpsertGradeUIEvent.SetGradeName("A+"))
            testScheduler.runCurrent()
            awaitItem()

            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("95"))
            testScheduler.runCurrent()
            val stateBeforeSave = awaitItem()
            assertTrue(stateBeforeSave.isSaveButtonEnabled)

            sut.sendCommand(UpsertGradeUIEvent.Save)
            testScheduler.runCurrent()

            assertEquals("A+", upsertedGrade?.namedGrade)
            assertEquals(0.95, upsertedGrade?.percentage)
            assertEquals("g-1", upsertedGrade?.uuid)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun saveAsNew_savesNewGradeWithScaleId() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeScaleId("scale-1"))
            testScheduler.runCurrent()
            val scaleState = awaitItem()
            assertEquals("scale-1", scaleState.gradeScale?.id)

            sut.sendCommand(UpsertGradeUIEvent.SetGradeName("C"))
            testScheduler.runCurrent()
            val nameState = awaitItem()
            assertEquals("C", nameState.name)

            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("70"))
            testScheduler.runCurrent()
            val readyState = awaitItem()
            assertTrue(readyState.isSaveNewButtonEnabled)

            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            testScheduler.runCurrent()

            assertEquals("scale-1", insertedGradeScaleId)
            assertEquals("C", insertedNamedGrade)
            assertEquals(0.70, insertedPercentage)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun save_withValidationError_doesNotInvokeUseCase() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeUUID("g-1"))
            awaitItem()
            awaitItem()

            // Set percentage to invalid value > 100
            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("150"))
            val errorState = awaitItem()
            assertFalse(errorState.isSaveButtonEnabled)
            assertTrue(errorState.error.isNotEmpty())

            sut.sendCommand(UpsertGradeUIEvent.Save)

            assertNull(upsertedGrade)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun save_and_saveAsNew_withNonNumericOrOutOfRangeOrNullPercentage_doNotCrashOrInvokeUseCases() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeScaleId("scale-1"))
            sut.sendCommand(UpsertGradeUIEvent.SetGradeName("C"))
            runCurrent()

            // Null percentage
            sut.sendCommand(UpsertGradeUIEvent.Save)
            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            runCurrent()

            // Non-numeric percentage
            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("abc"))
            runCurrent()
            sut.sendCommand(UpsertGradeUIEvent.Save)
            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            runCurrent()

            // Out-of-range percentage
            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("150"))
            runCurrent()
            sut.sendCommand(UpsertGradeUIEvent.Save)
            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            runCurrent()

            assertNull(upsertedGrade)
            assertNull(insertedNamedGrade)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun rapidDoubleSaveAsNew_invokesInsertGradeUseCaseOnlyOnce() = runTest {
        var insertCount = 0
        insertGradeUseCase = InsertGradeUseCase { gradeScaleId, percentage, namedGrade ->
            kotlinx.coroutines.delay(10)
            insertCount++
            insertedGradeScaleId = gradeScaleId
            insertedPercentage = percentage
            insertedNamedGrade = namedGrade
            Either.Right(Unit)
        }
        val sut = createSUT()

        sut.uiState.test {
            var state = awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeScaleId("scale-1"))
            while (state.gradeScale == null) {
                state = awaitItem()
            }
            sut.sendCommand(UpsertGradeUIEvent.SetGradeName("C"))
            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("70"))
            while (!state.isSaveNewButtonEnabled) {
                state = awaitItem()
            }

            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            testScheduler.advanceTimeBy(50)
            testScheduler.runCurrent()

            assertEquals(1, insertCount)
            assertTrue(expectMostRecentItem().isSaved)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun rapidDoubleSave_invokesUpsertGradeUseCaseOnlyOnce() = runTest {
        var upsertCount = 0
        upsertGradeUseCase = UpsertGradeUseCase { grade ->
            kotlinx.coroutines.delay(10)
            upsertCount++
            upsertedGrade = grade
            Some(Unit)
        }
        val sut = createSUT()

        sut.uiState.test {
            var state = awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeUUID("g-1"))
            while (!state.isSaveButtonEnabled) {
                state = awaitItem()
            }
            sut.sendCommand(UpsertGradeUIEvent.SetGradeName("A+"))
            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("95"))
            while (state.name != "A+" || state.percentage != "95") {
                state = awaitItem()
            }

            sut.sendCommand(UpsertGradeUIEvent.Save)
            sut.sendCommand(UpsertGradeUIEvent.Save)
            testScheduler.advanceTimeBy(50)
            testScheduler.runCurrent()

            assertEquals(1, upsertCount)
            assertTrue(expectMostRecentItem().isSaved)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun dbReEmissionDuringEdit_doesNotOverwriteUnsavedUserEdits() = runTest {
        val sut = createSUT()

        sut.uiState.test {
            var state = awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeUUID("g-1"))
            while (!state.isSaveButtonEnabled) {
                state = awaitItem()
            }

            sut.sendCommand(UpsertGradeUIEvent.SetGradeName("A+"))
            sut.sendCommand(UpsertGradeUIEvent.SetPercentage("95"))
            runCurrent()
            assertEquals("A+", sut.uiState.value.name)
            assertEquals("95", sut.uiState.value.percentage)

            // Simulate background DB table emission updating the loaded grade row.
            gradeFlow.value = sampleGrade.copy(namedGrade = "A-external", percentage = 0.88)
            runCurrent()

            assertEquals("A+", sut.uiState.value.name)
            assertEquals("95", sut.uiState.value.percentage)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun prefill_showsThePercentageAsTyped() = runTest {
        // Every value whose ×100 carries binary noise, plus decimals that must survive.
        val typed = listOf("7", "14", "28", "29", "55", "56", "57", "58", "0", "100", "57.5", "57.125")
        typed.forEach { text ->
            gradeFlow.value = sampleGrade.copy(percentage = text.toDouble() / 100)
            val sut = createSUT()
            sut.uiState.test {
                awaitItem()
                sut.sendCommand(UpsertGradeUIEvent.SetGradeUUID("g-1"))
                runCurrent()
                assertEquals(text, expectMostRecentItem().percentage)
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun save_withUntouchedPercentage_keepsTheStoredFraction() = runTest {
        val third = 1.0 / 3.0
        gradeFlow.value = sampleGrade.copy(percentage = third)
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeUUID("g-1"))
            runCurrent()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeName("A+"))
            runCurrent()
            sut.sendCommand(UpsertGradeUIEvent.Save)
            runCurrent()

            assertEquals(third, upsertedGrade?.percentage)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun failedInsert_showsSaveFailed_andKeepsTheSaveButtonsEnabled() = runTest {
        insertGradeUseCase = InsertGradeUseCase { _, _, _ -> Either.Left(InsertGradeUseCaseError.ErrorInsertingGrade) }
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.enterNewGrade()
            runCurrent()
            assertFalse(sut.uiState.value.saveFailed)

            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            runCurrent()

            val state = expectMostRecentItem()
            assertTrue(state.saveFailed)
            assertFalse(state.isSaved)
            assertTrue(state.isSaveNewButtonEnabled)
            assertEquals("C", state.name)
            assertEquals("70", state.percentage)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun failedUpdate_showsSaveFailed_andKeepsTheSaveButtonsEnabled() = runTest {
        upsertGradeUseCase = UpsertGradeUseCase { None }
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.sendCommand(UpsertGradeUIEvent.SetGradeUUID("g-1"))
            runCurrent()

            sut.sendCommand(UpsertGradeUIEvent.Save)
            runCurrent()

            val state = expectMostRecentItem()
            assertTrue(state.saveFailed)
            assertFalse(state.isSaved)
            assertTrue(state.isSaveButtonEnabled)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun saveFailed_staysForUnchangedText_andClearsOnAChange() = runTest {
        insertGradeUseCase = InsertGradeUseCase { _, _, _ -> Either.Left(InsertGradeUseCaseError.ErrorInsertingGrade) }
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.enterNewGrade()
            runCurrent()

            listOf(UpsertGradeUIEvent.SetGradeName("D"), UpsertGradeUIEvent.SetPercentage("60")).forEach { change ->
                sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
                runCurrent()
                // A field that loses focus sends the text it already has.
                sut.sendCommand(UpsertGradeUIEvent.SetGradeName(sut.uiState.value.name.orEmpty()))
                sut.sendCommand(UpsertGradeUIEvent.SetPercentage(sut.uiState.value.percentage.orEmpty()))
                runCurrent()
                assertTrue(sut.uiState.value.saveFailed)

                sut.sendCommand(change)
                runCurrent()
                assertFalse(sut.uiState.value.saveFailed, "after $change")
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun saveFailed_clearsWhenARetrySucceeds() = runTest {
        var attempts = 0
        insertGradeUseCase = InsertGradeUseCase { _, _, _ ->
            if (++attempts == 1) Either.Left(InsertGradeUseCaseError.ErrorInsertingGrade) else Either.Right(Unit)
        }
        val sut = createSUT()

        sut.uiState.test {
            awaitItem()
            sut.enterNewGrade()
            runCurrent()
            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            runCurrent()
            assertTrue(sut.uiState.value.saveFailed)

            sut.sendCommand(UpsertGradeUIEvent.SaveAsNew)
            runCurrent()

            val state = expectMostRecentItem()
            assertFalse(state.saveFailed)
            assertTrue(state.isSaved)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun UpsertGradeUIFactory.enterNewGrade() {
        sendCommand(UpsertGradeUIEvent.SetGradeScaleId("scale-1"))
        sendCommand(UpsertGradeUIEvent.SetGradeName("C"))
        sendCommand(UpsertGradeUIEvent.SetPercentage("70"))
    }
}

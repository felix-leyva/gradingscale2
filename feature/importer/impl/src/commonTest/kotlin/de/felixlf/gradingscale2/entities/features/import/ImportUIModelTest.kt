package de.felixlf.gradingscale2.entities.features.import

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.left
import arrow.core.right
import arrow.core.some
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_grade_get_remote_grades_error
import de.felixlf.gradingscale2.core.ui.resources.import_grade_open_import_dialog_error
import de.felixlf.gradingscale2.entities.TestStateProducer
import de.felixlf.gradingscale2.entities.models.remote.CountryAndName
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.entities.usecases.FakeTrackerUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.ImportRemoteGradeScaleIntoDbUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ImportUIModelTest {

    // Test data
    private val testCountry = "Germany"
    private val testGradeScaleName = "German Grading Scale"
    private val testGrades = listOf(
        GradeDTO("A", 90.0),
        GradeDTO("B", 80.0),
        GradeDTO("C", 70.0),
    )
    private val testGradeScaleDTO = GradeScaleDTO(
        gradeScaleName = testGradeScaleName,
        country = testCountry,
        grades = testGrades,
    )
    private val testCountryGradingScales = CountryGradingScales(
        country = testCountry,
        gradesScalesNames = listOf(testGradeScaleName),
    )
    private val testCountryAndName = CountryAndName(
        country = testCountry,
        name = testGradeScaleName,
    )
    private val testRemoteError = RemoteError(404, "Not Found")

    // Track method calls
    private var getRemoteGradeScalesUseCaseCalled = false
    private var getRemoteGradeScaleUseCaseCalled = false
    private var importRemoteGradeScaleIntoDbUseCaseCalled = false
    private var lastCountryAndNameParam: CountryAndName? = null
    private var lastGradeScaleDTOParam: GradeScaleDTO? = null

    // Define functional interfaces
    private lateinit var getRemoteGradeScalesUseCase: GetRemoteGradeScalesUseCase
    private lateinit var getRemoteGradeScaleUseCase: GetRemoteGradeScaleUseCase
    private lateinit var importRemoteGradeScaleIntoDbUseCase: ImportRemoteGradeScaleIntoDbUseCase

    private lateinit var showSnackbarUseCase: ShowSnackbarUseCase

    private lateinit var fakeTrackerUseCase: FakeTrackerUseCase

    // Subject under test
    private lateinit var importUIModel: ImportUIModelWithEvents

    @BeforeTest
    fun setup() {
        // Reset tracking variables
        getRemoteGradeScalesUseCaseCalled = false
        getRemoteGradeScaleUseCaseCalled = false
        importRemoteGradeScaleIntoDbUseCaseCalled = false
        lastCountryAndNameParam = null
        lastGradeScaleDTOParam = null

        // Create functional interface implementations
        getRemoteGradeScalesUseCase = GetRemoteGradeScalesUseCase {
            getRemoteGradeScalesUseCaseCalled = true
            persistentListOf(testCountryGradingScales).right()
        }

        getRemoteGradeScaleUseCase = GetRemoteGradeScaleUseCase { countryAndName ->
            getRemoteGradeScaleUseCaseCalled = true
            lastCountryAndNameParam = countryAndName
            testGradeScaleDTO.right()
        }

        importRemoteGradeScaleIntoDbUseCase = ImportRemoteGradeScaleIntoDbUseCase { gradeScaleDTO ->
            importRemoteGradeScaleIntoDbUseCaseCalled = true
            lastGradeScaleDTOParam = gradeScaleDTO
            "Success".some()
        }

        showSnackbarUseCase = ShowSnackbarUseCase { _, _, _ ->
            ShowSnackbarUseCase.SnackbarResult.Dismissed
        }

        fakeTrackerUseCase = FakeTrackerUseCase()
    }

    private fun TestScope.initSUT() {
        // Create the model with test scope from TestDispatcherProvider
        importUIModel = ImportUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getRemoteGradeScalesUseCase = getRemoteGradeScalesUseCase,
            getRemoteGradeScaleUseCase = getRemoteGradeScaleUseCase,
            importRemoteGradeScaleIntoDbUseCase = importRemoteGradeScaleIntoDbUseCase,
            showSnackbarUseCase = showSnackbarUseCase,
            trackErrorUseCase = fakeTrackerUseCase,
        )
    }

    @Test
    fun initialStateShouldLoadCountriesAndGrades() = runTest {
        initSUT()
        // We first need to observe the state to trigger molecule evaluation
        importUIModel.uiState.test {
            // First emission might be the default state with isLoading=true
            awaitItem()
            // Advance until the loading is done
            // testDispatcherProvider.testDispatcher.scheduler.advanceUntilIdle()

            // If there's another emission, get it
            val finalState = awaitItem()

            // Verify
            assertTrue(getRemoteGradeScalesUseCaseCalled)
            assertEquals(persistentListOf(testCountryGradingScales), finalState.countryGradingScales)
            assertFalse(finalState.isLoading)
            assertNull(finalState.error)

            // Clean up any remaining emissions
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldHandleErrorWhenLoadingGradesFails() = runTest {
        // Create custom error case
        val errorUseCase = GetRemoteGradeScalesUseCase {
            getRemoteGradeScalesUseCaseCalled = true
            testRemoteError.left()
        }

        // Create new model with error case
        val errorModel = ImportUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getRemoteGradeScalesUseCase = errorUseCase,
            getRemoteGradeScaleUseCase = getRemoteGradeScaleUseCase,
            importRemoteGradeScaleIntoDbUseCase = importRemoteGradeScaleIntoDbUseCase,
            showSnackbarUseCase = showSnackbarUseCase,
            trackErrorUseCase = fakeTrackerUseCase,
        )

        // Observe states
        errorModel.uiState.test {
            // First emission might be the default state with isLoading=true
            val loadingState = awaitItem()

            // Get the error state if it's not the first emission
            val errorState = if (loadingState.error == null) awaitItem() else loadingState

            // Verify error is captured
            assertEquals(testRemoteError.message, fakeTrackerUseCase.reportedErrors.value?.message)
            assertEquals(Res.string.import_grade_get_remote_grades_error, errorState.error)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldSelectCountryWhenSelectCountryCommandIsSent() = runTest {
        initSUT()
        importUIModel.uiState.test {
            // First get to stable state
            val initialState = awaitItem()

            // Skip loading state if necessary
            if (initialState.isLoading) {
                awaitItem()
            }

            // Act: select country
            importUIModel.sendCommand(ImportCommand.SelectCountry(testCountry))

            // Get state after selection
            val state = awaitItem()

            // Verify
            assertEquals(testCountry, state.selectedCountry)
            val selectedGradingScales = state.shownCountryGradingScales
            assertEquals(1, selectedGradingScales.size)
            assertEquals(testCountry, selectedGradingScales[0]?.country)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldLoadGradeScaleWhenOpenImportDialogCommandIsSent() = runTest {
        initSUT()
        importUIModel.uiState.test {
            // First get to stable state
            val initialState = awaitItem()

            // Skip loading state if necessary
            if (initialState.isLoading) {
                awaitItem()
            }

            // Reset tracking for this test
            getRemoteGradeScaleUseCaseCalled = false
            lastCountryAndNameParam = null

            // Act: open import dialog
            importUIModel.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))

            // Loading state might be emitted
            val loadingState = awaitItem()

            // Get final state if needed
            val finalState = if (loadingState.isLoading) awaitItem() else loadingState

            // Verify
            assertTrue(getRemoteGradeScaleUseCaseCalled)
            assertEquals(testCountryAndName, lastCountryAndNameParam)
            assertEquals(testGradeScaleDTO, finalState.displayedGradeScaleDTO)
            assertFalse(finalState.isLoading)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldHandleErrorWhenLoadingGradeScaleFails() = runTest {
        // Create custom error case
        val errorUseCase = GetRemoteGradeScaleUseCase { countryAndName ->
            lastCountryAndNameParam = countryAndName
            testRemoteError.left()
        }

        // Create new model with error case
        val errorModel = ImportUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getRemoteGradeScalesUseCase = getRemoteGradeScalesUseCase,
            getRemoteGradeScaleUseCase = errorUseCase,
            importRemoteGradeScaleIntoDbUseCase = importRemoteGradeScaleIntoDbUseCase,
            showSnackbarUseCase = showSnackbarUseCase,
            trackErrorUseCase = fakeTrackerUseCase,
        )

        errorModel.uiState.test {
            // Get to stable state
            val initialState = awaitItem()

            // Skip loading state if necessary
            if (initialState.isLoading) {
                awaitItem()
            }

            // Act: open import dialog
            errorModel.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))

            // May get loading state
            val nextState = awaitItem()

            // Get error state if not already received
            val errorState = if (nextState.error == null) awaitItem() else nextState

            // Verify
            assertEquals(testRemoteError.message, fakeTrackerUseCase.reportedErrors.value?.message)
            assertEquals(Res.string.import_grade_open_import_dialog_error, errorState.error)
            assertFalse(errorState.isLoading)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldImportGradeScaleWhenImportGradeScaleCommandIsSent() = runTest {
        initSUT()
        importUIModel.uiState.test {
            // Get to stable state
            awaitItem()

            // Given a displayed grade scale
            importUIModel.displayedGradeScaleDTO = testGradeScaleDTO

            // Act: import grade scale
            importUIModel.sendCommand(ImportCommand.ImportGradeScale)
            runCurrent()

            // Verify
            assertTrue(importRemoteGradeScaleIntoDbUseCaseCalled)
            assertEquals(testGradeScaleDTO, lastGradeScaleDTOParam)

            // Check event was dispatched - this might need to be a separate check

            // Final state should have isLoading=false
            val finalState = awaitItem()
            assertFalse(finalState.isLoading)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun shouldNotAttemptImportWhenNoGradeScaleIsDisplayed() = runTest {
        initSUT()
        importUIModel.uiState.test {
            // Get to stable state
            val initialState = awaitItem()

            // Skip loading state if necessary
            if (initialState.isLoading) {
                awaitItem()
            }

            // Given no displayed grade scale
            importUIModel.displayedGradeScaleDTO = null

            // Act: import grade scale
            importUIModel.sendCommand(ImportCommand.ImportGradeScale)

            // Verify
            assertFalse(importRemoteGradeScaleIntoDbUseCaseCalled)
            assertNull(lastGradeScaleDTOParam)

            // Check no event was dispatched
            assertTrue(importUIModel.events.isEmpty)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shownCountryGradingScalesShouldReturnFilteredListWhenCountryIsSelected() = runTest {
        // Given multiple countries
        val anotherCountry = "France"
        val anotherCountryScales = CountryGradingScales(
            country = anotherCountry,
            gradesScalesNames = listOf("French Grading Scale"),
        )

        // Custom implementation for multiple countries
        val multipleCountriesUseCase = GetRemoteGradeScalesUseCase {
            persistentListOf(testCountryGradingScales, anotherCountryScales).right()
        }

        // Create model with multiple countries
        val multiCountryModel = ImportUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getRemoteGradeScalesUseCase = multipleCountriesUseCase,
            getRemoteGradeScaleUseCase = getRemoteGradeScaleUseCase,
            importRemoteGradeScaleIntoDbUseCase = importRemoteGradeScaleIntoDbUseCase,
            showSnackbarUseCase = showSnackbarUseCase,
            trackErrorUseCase = fakeTrackerUseCase,
        )

        multiCountryModel.uiState.test {
            // Get initial state
            val initialState = awaitItem()

            // Skip loading state if necessary
            val stableState = if (initialState.isLoading) awaitItem() else initialState

            // Initially, all countries should be shown
            assertEquals(2, stableState.countryGradingScales.size)
            assertEquals(2, stableState.shownCountryGradingScales.size)

            // Act: select a country
            multiCountryModel.sendCommand(ImportCommand.SelectCountry(testCountry))

            // Get updated state
            val filteredState = awaitItem()

            // Verify filtered list
            assertEquals(testCountry, filteredState.selectedCountry)
            assertEquals(1, filteredState.shownCountryGradingScales.size)
            assertEquals(testCountry, filteredState.shownCountryGradingScales[0]?.country)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun shouldSetLoadingStateDuringOperations() = runTest {
        initSUT()
        // Track loading state changes

        importUIModel.uiState.test {
            // Get initial state
            val initialState = awaitItem()

            // Skip initial loading state if necessary
            assertTrue(initialState.isLoading)
            val loaded = awaitItem()
            assertFalse { loaded.isLoading }
            importUIModel.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            // Should have final state with loading=false
            val finalState = awaitItem()
            assertFalse(finalState.isLoading)

            // Clean up
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun refresh_retries_after_loadGrades_failure_and_recovers() = runTest {
        var loadCalls = 0
        val flakyUseCase = GetRemoteGradeScalesUseCase {
            loadCalls++
            if (loadCalls == 1) {
                testRemoteError.left()
            } else {
                persistentListOf(testCountryGradingScales).right()
            }
        }
        val sut = ImportUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getRemoteGradeScalesUseCase = flakyUseCase,
            getRemoteGradeScaleUseCase = getRemoteGradeScaleUseCase,
            importRemoteGradeScaleIntoDbUseCase = importRemoteGradeScaleIntoDbUseCase,
            showSnackbarUseCase = showSnackbarUseCase,
            trackErrorUseCase = fakeTrackerUseCase,
        )

        sut.uiState.test {
            runCurrent()
            val errorState = expectMostRecentItem()
            assertEquals(Res.string.import_grade_get_remote_grades_error, errorState.error)
            assertEquals(1, loadCalls)

            sut.sendCommand(ImportCommand.Refresh)
            runCurrent()

            val recoveredState = expectMostRecentItem()
            assertEquals(2, loadCalls)
            assertNull(recoveredState.error)
            assertFalse(recoveredState.isLoading)
            assertEquals(persistentListOf(testCountryGradingScales), recoveredState.countryGradingScales)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun dismissImportDialog_when_error_is_set_does_not_reload_remote_scales() = runTest {
        var loadCalls = 0
        val countingLoadUseCase = GetRemoteGradeScalesUseCase {
            loadCalls++
            persistentListOf(testCountryGradingScales).right()
        }
        val failingDetailUseCase = GetRemoteGradeScaleUseCase {
            testRemoteError.left()
        }
        val sut = ImportUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getRemoteGradeScalesUseCase = countingLoadUseCase,
            getRemoteGradeScaleUseCase = failingDetailUseCase,
            importRemoteGradeScaleIntoDbUseCase = importRemoteGradeScaleIntoDbUseCase,
            showSnackbarUseCase = showSnackbarUseCase,
            trackErrorUseCase = fakeTrackerUseCase,
        )

        sut.uiState.test {
            runCurrent()
            val loadedState = expectMostRecentItem()
            assertFalse(loadedState.isLoading)
            assertEquals(1, loadCalls)

            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            val errorState = expectMostRecentItem()
            assertEquals(Res.string.import_grade_open_import_dialog_error, errorState.error)

            sut.sendCommand(ImportCommand.DismissImportDialog)
            runCurrent()
            val dismissedState = expectMostRecentItem()
            assertNull(dismissedState.error)
            assertNull(dismissedState.displayedGradeScaleDTO)
            assertEquals(1, loadCalls)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun importGradeScale_guards_duplicate_submissions_and_clears_dialog_before_loading_ends() = runTest {
        val gate = CompletableDeferred<Option<String>>()
        var importCalls = 0
        val gatedImportUseCase = ImportRemoteGradeScaleIntoDbUseCase {
            importCalls++
            gate.await()
        }
        val sut = ImportUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getRemoteGradeScalesUseCase = getRemoteGradeScalesUseCase,
            getRemoteGradeScaleUseCase = getRemoteGradeScaleUseCase,
            importRemoteGradeScaleIntoDbUseCase = gatedImportUseCase,
            showSnackbarUseCase = showSnackbarUseCase,
            trackErrorUseCase = fakeTrackerUseCase,
        )

        sut.uiState.test {
            runCurrent()
            expectMostRecentItem()

            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            val openState = expectMostRecentItem()
            assertEquals(testGradeScaleDTO, openState.displayedGradeScaleDTO)

            sut.sendCommand(ImportCommand.ImportGradeScale)
            sut.sendCommand(ImportCommand.ImportGradeScale)
            runCurrent()

            assertEquals(1, importCalls)
            val loadingState = expectMostRecentItem()
            assertTrue(loadingState.isLoading)

            gate.complete("scale-1".some())
            runCurrent()

            val doneState = awaitItem()
            assertFalse(doneState.isLoading)
            assertNull(doneState.displayedGradeScaleDTO)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openImportDialog_resets_isLoading_when_useCase_throws_exception() = runTest {
        var caughtError: Throwable? = null
        val handler = CoroutineExceptionHandler { _, throwable -> caughtError = throwable }
        val isolatedScope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler) + handler)
        val gate = CompletableDeferred<Unit>()
        try {
            val throwingDetailUseCase = GetRemoteGradeScaleUseCase {
                gate.await()
                throw IllegalStateException("Offline")
            }
            val sut = ImportUIModelWithEvents(
                stateProducer = TestStateProducer(isolatedScope),
                getRemoteGradeScalesUseCase = getRemoteGradeScalesUseCase,
                getRemoteGradeScaleUseCase = throwingDetailUseCase,
                importRemoteGradeScaleIntoDbUseCase = importRemoteGradeScaleIntoDbUseCase,
                showSnackbarUseCase = showSnackbarUseCase,
                trackErrorUseCase = fakeTrackerUseCase,
            )

            sut.uiState.test {
                runCurrent()
                val loadedState = expectMostRecentItem()
                assertFalse(loadedState.isLoading)

                sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
                runCurrent()
                val loadingState = expectMostRecentItem()
                assertTrue(loadingState.isLoading)

                gate.complete(Unit)
                runCurrent()

                assertNotNull(caughtError)
                val afterFailure = awaitItem()
                assertFalse(afterFailure.isLoading)
                assertFalse(sut.uiState.value.isLoading)

                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            isolatedScope.cancel()
        }
    }

    @Test
    fun refusedSave_keepsDialogOpenAndReportsFailureWithoutSuccessSnackbar() = runTest {
        var snackbars = 0
        val sut = saveModel(
            importUseCase = { None },
            snackbar = { _, _, _ ->
                snackbars++
                ShowSnackbarUseCase.SnackbarResult.Dismissed
            },
        )

        sut.uiState.test {
            runCurrent()
            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            assertFalse(expectMostRecentItem().saveFailed)

            sut.sendCommand(ImportCommand.ImportGradeScale)
            runCurrent()

            val failed = expectMostRecentItem()
            assertTrue(failed.saveFailed)
            assertEquals(testGradeScaleDTO, failed.displayedGradeScaleDTO)
            assertNull(failed.error)
            assertFalse(failed.isLoading)
            assertEquals(0, snackbars)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun retryAfterRefusedSave_clearsFailureWhileSavingAndSucceeds() = runTest {
        val retryGate = CompletableDeferred<Option<String>>()
        var importCalls = 0
        var snackbars = 0
        val sut = saveModel(
            importUseCase = { if (++importCalls == 1) None else retryGate.await() },
            snackbar = { _, _, _ ->
                snackbars++
                ShowSnackbarUseCase.SnackbarResult.Dismissed
            },
        )

        sut.uiState.test {
            runCurrent()
            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            sut.sendCommand(ImportCommand.ImportGradeScale)
            runCurrent()
            assertTrue(expectMostRecentItem().saveFailed)

            sut.sendCommand(ImportCommand.ImportGradeScale)
            runCurrent()
            val saving = expectMostRecentItem()
            assertFalse(saving.saveFailed)
            assertTrue(saving.isLoading)

            retryGate.complete("scale-1".some())
            runCurrent()

            val saved = expectMostRecentItem()
            assertNull(saved.displayedGradeScaleDTO)
            assertFalse(saved.saveFailed)
            assertEquals(2, importCalls)
            assertEquals(1, snackbars)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun dismissingTheDialog_clearsTheSaveFailure() = runTest {
        val sut = saveModel(importUseCase = { None })

        sut.uiState.test {
            runCurrent()
            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            sut.sendCommand(ImportCommand.ImportGradeScale)
            runCurrent()
            assertTrue(expectMostRecentItem().saveFailed)

            sut.sendCommand(ImportCommand.DismissImportDialog)
            runCurrent()

            assertFalse(expectMostRecentItem().saveFailed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openingADialog_clearsTheSaveFailure() = runTest {
        val sut = saveModel(importUseCase = { None })

        sut.uiState.test {
            runCurrent()
            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            sut.sendCommand(ImportCommand.ImportGradeScale)
            runCurrent()
            assertTrue(expectMostRecentItem().saveFailed)

            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()

            assertFalse(expectMostRecentItem().saveFailed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun refusedSaveOfADismissedScale_doesNotReportFailureOnTheNextOne() = runTest {
        val saveGate = CompletableDeferred<Option<String>>()
        val otherScale = testGradeScaleDTO.copy(gradeScaleName = "Other Scale")
        val sut = saveModel(
            importUseCase = { saveGate.await() },
            detailUseCase = { (if (it.name == testGradeScaleName) testGradeScaleDTO else otherScale).right() },
        )

        sut.uiState.test {
            runCurrent()
            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            sut.sendCommand(ImportCommand.ImportGradeScale)
            runCurrent()

            sut.sendCommand(ImportCommand.DismissImportDialog)
            sut.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName.copy(name = otherScale.gradeScaleName)))
            runCurrent()
            saveGate.complete(None)
            runCurrent()

            val state = expectMostRecentItem()
            assertEquals(otherScale, state.displayedGradeScaleDTO)
            assertFalse(state.saveFailed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSecondTapWhileAScaleIsOpening_isIgnored_andTheNextOneWorks() = runTest {
        val answers = mutableListOf<CompletableDeferred<Unit>>()
        getRemoteGradeScaleUseCase = GetRemoteGradeScaleUseCase { countryAndName ->
            CompletableDeferred<Unit>().also { answers += it }.await()
            testGradeScaleDTO.copy(gradeScaleName = countryAndName.name).right()
        }
        initSUT()
        importUIModel.uiState.test {
            importUIModel.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName.copy(name = "first")))
            runCurrent()
            importUIModel.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName.copy(name = "second")))
            runCurrent()
            assertEquals(1, answers.size)

            answers.single().complete(Unit)
            runCurrent()
            assertEquals("first", expectMostRecentItem().displayedGradeScaleDTO?.gradeScaleName)

            importUIModel.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            assertEquals(2, answers.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openingAgainAfterAFailure_clearsTheError() = runTest {
        var isBroken = true
        getRemoteGradeScaleUseCase = GetRemoteGradeScaleUseCase {
            if (isBroken) testRemoteError.left() else testGradeScaleDTO.right()
        }
        initSUT()
        importUIModel.uiState.test {
            importUIModel.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            assertEquals(Res.string.import_grade_open_import_dialog_error, expectMostRecentItem().error)

            isBroken = false
            importUIModel.sendCommand(ImportCommand.OpenImportDialog(testCountryAndName))
            runCurrent()
            val opened = expectMostRecentItem()
            assertNull(opened.error)
            assertNotNull(opened.displayedGradeScaleDTO)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectingNoCountry_showsAllCountriesAgain() = runTest {
        val france = CountryGradingScales(country = "France", gradesScalesNames = listOf("French Grading Scale"))
        val sut = ImportUIModelWithEvents(
            stateProducer = TestStateProducer(backgroundScope),
            getRemoteGradeScalesUseCase = { persistentListOf(testCountryGradingScales, france).right() },
            getRemoteGradeScaleUseCase = getRemoteGradeScaleUseCase,
            importRemoteGradeScaleIntoDbUseCase = importRemoteGradeScaleIntoDbUseCase,
            showSnackbarUseCase = showSnackbarUseCase,
            trackErrorUseCase = fakeTrackerUseCase,
        )

        sut.uiState.test {
            runCurrent()
            sut.sendCommand(ImportCommand.SelectCountry(france.country))
            runCurrent()
            assertEquals(listOf(france), expectMostRecentItem().shownCountryGradingScales)

            sut.sendCommand(ImportCommand.SelectCountry(null))
            runCurrent()

            val unfiltered = expectMostRecentItem()
            assertNull(unfiltered.selectedCountry)
            assertEquals(listOf(testCountryGradingScales, france), unfiltered.shownCountryGradingScales)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun TestScope.saveModel(
        importUseCase: ImportRemoteGradeScaleIntoDbUseCase,
        snackbar: ShowSnackbarUseCase = showSnackbarUseCase,
        detailUseCase: GetRemoteGradeScaleUseCase = getRemoteGradeScaleUseCase,
    ) = ImportUIModelWithEvents(
        stateProducer = TestStateProducer(backgroundScope),
        getRemoteGradeScalesUseCase = getRemoteGradeScalesUseCase,
        getRemoteGradeScaleUseCase = detailUseCase,
        importRemoteGradeScaleIntoDbUseCase = importUseCase,
        showSnackbarUseCase = snackbar,
        trackErrorUseCase = fakeTrackerUseCase,
    )
}

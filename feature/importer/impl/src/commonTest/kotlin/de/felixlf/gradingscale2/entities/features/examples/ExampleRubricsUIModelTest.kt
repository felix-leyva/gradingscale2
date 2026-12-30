package de.felixlf.gradingscale2.entities.features.examples

import app.cash.turbine.test
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleError
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ExampleRubricsUIModelTest {
    private val essay = example(order = 1, name = "Essay")
    private val oral = example(order = 2, name = "Oral presentation")
    private val api = FakeExampleRubricApi().apply { answer = persistentListOf(essay, oral).right() }

    /** Null while the database has not answered yet. */
    private val scales = MutableStateFlow<PersistentList<GradeScale>?>(persistentListOf(scale("first"), scale("second"), scale("third")))
    private var lastSelectedId: String? = "second"
    private val imports = mutableListOf<Pair<String, String>>()
    private var importResult = CompletableDeferred<Either<ImportExampleError, String>>()

    private fun example(order: Int, name: String) = ExampleRubric(
        order = order,
        name = name,
        levels = persistentListOf(ExampleRubric.Level("Good", 50), ExampleRubric.Level("Not yet", 0)),
        criteria = persistentListOf(ExampleRubric.Criterion("Content", 100, persistentListOf("Correct", "Wrong"))),
    )

    private fun scale(id: String) = GradeScale(id = id, gradeScaleName = "Scale $id", totalPoints = 10.0, grades = persistentListOf())

    private fun TestScope.model(): ExampleRubricsUIModel {
        val model = ExampleRubricsUIModel(
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            api = api,
            appLanguage = { "de" },
            importExampleRubric = { example, gradeScaleId ->
                imports += example.name to gradeScaleId
                importResult.await()
            },
            getAllGradeScales = { scales.filterNotNull() },
            getLastSelectedGradeScaleId = { lastSelectedId },
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }
        return model
    }

    private val ExampleRubricsUIModel.preview: ExamplePreviewState? get() = uiState.value.preview

    private fun ExampleRubricsUIModel.open(example: ExampleRubric) = sendCommand(ExampleRubricsCommand.Open(example))

    private fun ExampleRubricsUIModel.import() = sendCommand(ExampleRubricsCommand.Import)

    @Test
    fun theExamplesAreAskedForInTheLanguageOfTheApp_andStayInTheirOrder() = runTest {
        api.gate = CompletableDeferred()
        val model = model()
        assertEquals(ExampleListState.Loading, model.uiState.value.list)

        api.gate?.complete(Unit)

        assertEquals(ExampleListState.Loaded(persistentListOf(essay, oral)), model.uiState.value.list)
        assertEquals(listOf("de"), api.requests)
    }

    @Test
    fun nothingStoredYet_isEmptyAndNotAFailure_andRetryFindsWhatWasUploadedSince() = runTest {
        api.answer = persistentListOf<ExampleRubric>().right()
        val model = model()
        assertEquals(ExampleListState.Empty, model.uiState.value.list)

        api.answer = persistentListOf(oral).right()
        model.sendCommand(ExampleRubricsCommand.Retry)

        assertEquals(ExampleListState.Loaded(persistentListOf(oral)), model.uiState.value.list)
    }

    @Test
    fun aFailedRequest_canBeRetried_andLoadsMeanwhile() = runTest {
        api.answer = RemoteError(401, "Unauthorized").left()
        val model = model()
        assertEquals(ExampleListState.Failed, model.uiState.value.list)

        api.gate = CompletableDeferred()
        api.answer = persistentListOf(essay).right()
        model.sendCommand(ExampleRubricsCommand.Retry)
        assertEquals(ExampleListState.Loading, model.uiState.value.list)
        api.gate?.complete(Unit)

        assertEquals(ExampleListState.Loaded(persistentListOf(essay)), model.uiState.value.list)
        assertEquals(2, api.requests.size)
    }

    @Test
    fun thePreviewNamesTheLastSelectedScale() = runTest {
        val model = model()

        model.open(oral)

        assertEquals(ExamplePreviewState(oral, ExampleScaleState.Chosen("second", "Scale second")), model.preview)
        assertTrue(assertNotNull(model.preview).canImport)
    }

    @Test
    fun aLastSelectedScaleThatIsGone_orNone_givesTheFirstOne() = runTest {
        listOf("deleted", null).forEach { id ->
            lastSelectedId = id
            val model = model()

            model.open(oral)

            assertEquals(ExampleScaleState.Chosen("first", "Scale first"), model.preview?.scale)
        }
    }

    @Test
    fun withoutAScale_nothingIsImported() = runTest {
        scales.value = persistentListOf()
        val model = model()
        model.open(oral)

        model.import()

        assertEquals(ExampleScaleState.Missing, model.preview?.scale)
        assertFalse(assertNotNull(model.preview).canImport)
        assertTrue(imports.isEmpty())
    }

    @Test
    fun whileTheScalesAreRead_theListShowsAndNothingIsImported() = runTest {
        scales.value = null
        val model = model()
        assertEquals(ExampleListState.Loaded(persistentListOf(essay, oral)), model.uiState.value.list)
        model.open(oral)

        model.import()

        assertEquals(ExampleScaleState.Loading, model.preview?.scale)
        assertTrue(imports.isEmpty())
    }

    @Test
    fun aScaleDeletedWhileThePreviewIsOpen_isReplaced_andTheImportTakesTheOneShown() = runTest {
        val model = model()
        model.open(oral)

        scales.value = persistentListOf(scale("third"), scale("first"))
        assertEquals(ExampleScaleState.Chosen("third", "Scale third"), model.preview?.scale)
        model.import()

        assertEquals(listOf("Oral presentation" to "third"), imports)
    }

    @Test
    fun anImport_closesThePreview_andSaysOnceWhatWasMade() = runTest {
        val model = model()
        model.open(oral)

        model.eventFlow().test {
            model.import()
            assertTrue(assertNotNull(model.preview).isImporting)
            assertFalse(assertNotNull(model.preview).canImport)
            expectNoEvents()
            importResult.complete("example-copy".right())

            assertEquals(ExampleRubricsEvent.Imported("example-copy"), awaitItem())
            assertNull(model.preview)
            expectNoEvents()
        }
    }

    @Test
    fun aDoubleTap_makesOneCopy_andALaterImportAnother() = runTest {
        val model = model()
        model.open(oral)

        model.import()
        model.import()
        assertEquals(1, imports.size)
        importResult.complete("example-copy".right())
        model.import()
        assertEquals(1, imports.size)

        model.open(oral)
        model.import()
        assertEquals(2, imports.size)
    }

    @Test
    fun aFailedImport_staysOpenWithoutAnEvent_andCanBeRepeated() = runTest {
        val model = model()
        model.open(oral)

        model.eventFlow().test {
            model.import()
            importResult.complete(ImportExampleError.NotSaved.left())
            assertEquals(ImportExampleError.NotSaved, model.preview?.error)
            assertTrue(assertNotNull(model.preview).canImport)
            expectNoEvents()

            importResult = CompletableDeferred()
            model.import()
            assertNull(model.preview?.error)
            importResult.complete("example-copy".right())

            assertEquals(ExampleRubricsEvent.Imported("example-copy"), awaitItem())
        }
    }

    @Test
    fun aFailure_isForgottenWhenAnExampleIsOpenedAgain() = runTest {
        val model = model()
        model.open(oral)
        model.import()
        importResult.complete(ImportExampleError.ScaleMissing.left())
        assertEquals(ImportExampleError.ScaleMissing, model.preview?.error)

        model.sendCommand(ExampleRubricsCommand.Close)
        assertNull(model.preview)
        model.open(oral)

        assertNull(model.preview?.error)
    }

    @Test
    fun closedWhileItImports_theAppStaysWhereTheTeacherIs() = runTest {
        val model = model()
        model.open(oral)

        model.eventFlow().test {
            model.import()
            model.sendCommand(ExampleRubricsCommand.Close)
            model.open(essay)
            importResult.complete("example-copy".right())

            expectNoEvents()
            assertEquals(essay, model.preview?.example)
            assertTrue(assertNotNull(model.preview).canImport)
        }
    }

    @Test
    fun aFailureOfAnExampleThatWasClosed_doesNotShowWithTheNextOne() = runTest {
        val model = model()
        model.open(oral)
        model.import()
        model.open(essay)

        importResult.complete(ImportExampleError.NotSaved.left())

        assertNull(model.preview?.error)
    }
}

package de.felixlf.gradingscale2.entities.features.shared

import app.cash.turbine.test
import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedError
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SharedImportUIModelTest {
    private val catalog = FakeSharedCatalog().apply {
        entries += SharedTestData.entry(1, "Essay")
        entries += SharedTestData.entry(2, "Oral exam")
        entries += SharedTestData.entry(3, "Spanish", country = "ES")
        entries += SharedTestData.entry(4, "Points", type = SharedType.GradeScales)
        items[SharedTestData.id(1)] = SharedTestData.rubricItem(1)
        items[SharedTestData.id(2)] = SharedTestData.rubricItem(2)
    }

    private val imports = mutableListOf<Pair<ShareId, String>>()
    private val importedItems = MutableStateFlow(persistentListOf<ImportedItem>())
    private val ownScales = MutableStateFlow(persistentListOf<GradeScale>())
    private var importResult = CompletableDeferred<Either<ImportSharedError, ImportedItem>>()
    private val acceptedRules = MutableSharedFlow<Int?>(replay = 1).apply { tryEmit(SharingRules.VERSION) }

    private fun TestScope.model(): SharedImportUIModel {
        val model = SharedImportUIModel(
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            catalog = catalog,
            importSharedItem = { id, countryName ->
                imports += id to countryName
                importResult.await()
            },
            getImportedItems = { importedItems },
            getAllGradeScales = { ownScales },
            getAcceptedSharingRules = { acceptedRules },
            moderation = FakeModerationStore().moderation,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }
        return model
    }

    private fun SharedImportUIModel.show(country: String?, type: SharedType = SharedType.Rubrics) =
        sendCommand(SharedImportCommand.Show(type, country))

    private fun SharedImportUIModel.open(number: Int) = sendCommand(SharedImportCommand.Open(SharedTestData.id(number)))

    private fun SharedImportUIModel.names(): List<String> =
        assertIs<SharedListState.Results>(uiState.value.list).entries.map { it.name }

    @Test
    fun withoutACountry_nothingIsAsked() = runTest {
        val model = model()

        model.show(null)

        assertEquals(SharedListState.NoCountry, model.uiState.value.list)
        assertEquals(emptyList(), catalog.searches)
    }

    @Test
    fun theListIsOfTheTypeAndTheCountry_andIsAskedOnce() = runTest {
        val model = model()

        model.show("DE")
        assertEquals(listOf("Essay", "Oral exam"), model.names())
        model.show("DE", SharedType.GradeScales)
        assertEquals(listOf("Points"), model.names())
        model.show("DE")
        assertEquals(listOf("Essay", "Oral exam"), model.names())

        assertEquals(listOf(SharedType.Rubrics to "DE", SharedType.GradeScales to "DE"), catalog.searches)
    }

    @Test
    fun aLateAnswerOfAnEarlierCountry_isDropped() = runTest {
        val model = model()
        val german = CompletableDeferred<Unit>().also { catalog.hold = it }
        model.show("DE")
        assertEquals(SharedListState.Loading, model.uiState.value.list)

        catalog.hold = null
        model.show("ES")
        german.complete(Unit)

        assertEquals(listOf("Spanish"), model.names())
    }

    @Test
    fun aFailedSearch_canBeRetried() = runTest {
        val model = model()
        catalog.error = SharingError.Unreachable

        model.show("DE")
        assertEquals(SharedListState.Failed(SharingError.Unreachable), model.uiState.value.list)
        catalog.error = null
        model.sendCommand(SharedImportCommand.RetryList)

        assertEquals(listOf("Essay", "Oral exam"), model.names())
    }

    @Test
    fun theQueryFiltersWithoutAskingAgain() = runTest {
        val model = model()
        model.show("DE")

        model.sendCommand(SharedImportCommand.Search("oral"))

        assertEquals(listOf("Oral exam"), model.names())
        assertEquals("oral", model.uiState.value.query)
        assertEquals(1, catalog.searches.size)
    }

    @Test
    fun openingShowsThePreview_andARepeatedShowKeepsIt() = runTest {
        val model = model()
        model.show("DE")

        model.open(1)
        model.show("DE")

        val shown = assertIs<SharedPreviewState.Shown>(model.uiState.value.preview)
        assertEquals(SharedTestData.id(1), shown.id)
        assertEquals("Oral exam", shown.preview.name)
        assertEquals(listOf(SharedTestData.id(1)), catalog.asked)
    }

    @Test
    fun anotherCountryOrPart_closesThePreview() = runTest {
        val model = model()
        model.show("DE")
        model.open(1)

        model.show("ES")
        assertEquals(SharedPreviewState.None, model.uiState.value.preview)

        model.open(1)
        model.show("ES", SharedType.GradeScales)
        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
    }

    @Test
    fun aLateItem_isDroppedAfterCloseOrAnotherTap() = runTest {
        val model = model()
        model.show("DE")
        val first = CompletableDeferred<Unit>().also { catalog.hold = it }
        model.open(1)
        assertEquals(SharedPreviewState.Loading(SharedTestData.id(1)), model.uiState.value.preview)

        model.sendCommand(SharedImportCommand.Close)
        first.complete(Unit)
        assertEquals(SharedPreviewState.None, model.uiState.value.preview)

        val second = CompletableDeferred<Unit>().also { catalog.hold = it }
        model.open(1)
        catalog.hold = null
        model.open(2)
        second.complete(Unit)
        assertEquals(SharedTestData.id(2), assertIs<SharedPreviewState.Shown>(model.uiState.value.preview).id)
    }

    @Test
    fun closeGoesFromTheDescriptorsToThePreview_thenToTheList() = runTest {
        val model = model()
        model.show("DE")
        model.open(1)

        model.sendCommand(SharedImportCommand.OpenDescriptors)
        assertEquals(true, assertIs<SharedPreviewState.Shown>(model.uiState.value.preview).showsDescriptors)
        model.sendCommand(SharedImportCommand.Close)
        assertEquals(false, assertIs<SharedPreviewState.Shown>(model.uiState.value.preview).showsDescriptors)
        model.sendCommand(SharedImportCommand.Close)

        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
    }

    @Test
    fun anotherItem_startsWithoutTheDescriptors() = runTest {
        val model = model()
        model.show("DE")
        model.open(1)
        model.sendCommand(SharedImportCommand.OpenDescriptors)

        model.open(2)

        assertEquals(false, assertIs<SharedPreviewState.Shown>(model.uiState.value.preview).showsDescriptors)
    }

    @Test
    fun aGoneItem_saysSo_andRetryAsksAgain() = runTest {
        val model = model()
        model.show("DE")

        model.open(9)
        assertEquals(
            SharedPreviewState.Failed(SharedTestData.id(9), SharingError.NotFound),
            model.uiState.value.preview,
        )
        model.sendCommand(SharedImportCommand.RetryPreview)

        assertEquals(2, catalog.asked.size)
    }

    private fun imported(number: Int, itemId: String = "mine", importedAt: Long? = 5) =
        ImportedItem(SharedType.Rubrics, itemId, SharedTestData.id(number).value, "DE", null, importedAt)

    private fun SharedImportUIModel.copy(): SharedCopyState? = assertIs<SharedPreviewState.Shown>(uiState.value.preview).copy

    private fun SharedImportUIModel.import() = sendCommand(SharedImportCommand.Import("Germany"))

    @Test
    fun aPreview_saysWhatTheTeacherHasAlready() = runTest {
        val model = model()
        model.show("DE")

        model.open(1)
        assertNull(model.copy()?.own)

        importedItems.value = persistentListOf(imported(2), imported(1, "newer", 9), imported(1, "older", 9))
        assertEquals(OwnCopy("newer", 9), model.copy()?.own)
    }

    @Test
    fun anImport_runsOnce_closesThePreview_andSaysSo() = runTest {
        val model = model()
        model.show("DE")
        model.open(1)

        model.import()
        model.import()
        assertEquals(true, model.copy()?.isImporting)

        model.eventFlow().test {
            importResult.complete(Either.Right(imported(1)))

            assertEquals(SharedImportEvent.Imported(imported(1)), awaitItem())
        }
        assertEquals(listOf(SharedTestData.id(1) to "Germany"), imports)
        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
    }

    @Test
    fun aFailedImport_isShown_untilAnItemIsOpenedAgain() = runTest {
        val model = model()
        model.show("DE")
        model.open(1)
        importResult.complete(Either.Left(ImportSharedError.NotSaved))

        model.import()
        assertEquals(ImportSharedError.NotSaved, model.copy()?.error)
        assertEquals(false, model.copy()?.isImporting)

        model.sendCommand(SharedImportCommand.Close)
        model.open(1)
        assertNull(model.copy()?.error)
    }

    @Test
    fun anImportWhichEndsAfterTheTeacherLeft_doesNotJumpToTheCopy() = runTest {
        val model = model()
        model.show("DE")
        model.open(1)
        model.import()

        model.open(2)
        model.eventFlow().test {
            importResult.complete(Either.Right(imported(1)))

            expectNoEvents()
        }
        assertEquals(SharedTestData.id(2), assertIs<SharedPreviewState.Shown>(model.uiState.value.preview).id)
    }

    private fun SharedImportUIModel.awaited(): ShareId? = uiState.value.awaitingRules

    @Test
    fun beforeTheFirstItem_theRulesAreAskedFor_andNothingIsFetched() = runTest {
        acceptedRules.emit(null)
        val model = model()
        model.show("DE")

        model.open(2)

        assertEquals(SharedTestData.id(2), model.awaited())
        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
        assertEquals(emptyList(), catalog.asked)
    }

    @Test
    fun acceptingOpensTheItemWhichWasTapped() = runTest {
        acceptedRules.emit(null)
        val model = model()
        model.show("DE")
        model.open(2)

        model.sendCommand(SharedImportCommand.RulesAccepted)

        assertEquals(SharedTestData.id(2), assertIs<SharedPreviewState.Shown>(model.uiState.value.preview).id)
        assertNull(model.awaited())
        assertEquals(listOf(SharedTestData.id(2)), catalog.asked)
    }

    @Test
    fun leavingTheRulesOpensNothing_andTheNextTapAsksAgain() = runTest {
        acceptedRules.emit(null)
        val model = model()
        model.show("DE")
        model.open(1)

        model.sendCommand(SharedImportCommand.RulesDismissed)
        model.sendCommand(SharedImportCommand.RulesAccepted)

        assertNull(model.awaited())
        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
        assertEquals(emptyList(), catalog.asked)

        model.open(1)
        assertEquals(SharedTestData.id(1), model.awaited())
    }

    @Test
    fun anOlderVersionIsAskedForAgain() = runTest {
        acceptedRules.emit(SharingRules.VERSION - 1)
        val model = model()
        model.show("DE")

        model.open(1)

        assertEquals(SharedTestData.id(1), model.awaited())
        assertEquals(emptyList(), catalog.asked)
    }

    @Test
    fun aNewerVersionIsNotAskedForAgain() = runTest {
        acceptedRules.emit(SharingRules.VERSION + 1)
        val model = model()
        model.show("DE")

        model.open(1)

        assertNull(model.awaited())
        assertEquals(listOf(SharedTestData.id(1)), catalog.asked)
    }

    @Test
    fun anotherCountry_dropsTheTapWhichWaits() = runTest {
        acceptedRules.emit(null)
        val model = model()
        model.show("DE")
        model.open(1)

        model.show("ES")
        model.sendCommand(SharedImportCommand.RulesAccepted)

        assertNull(model.awaited())
        assertEquals(emptyList(), catalog.asked)
    }

    /** The stored version is read from a file: a teacher can have gone elsewhere before it is there. */
    @Test
    fun aTapWhoseRulesAreStillBeingRead_opensNothingInAnotherCountry() = runTest {
        acceptedRules.resetReplayCache()
        val model = model()
        model.show("DE")
        model.open(1)

        model.show("ES")
        acceptedRules.emit(SharingRules.VERSION)

        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
        assertNull(model.awaited())
        assertEquals(emptyList(), catalog.asked)
    }
}

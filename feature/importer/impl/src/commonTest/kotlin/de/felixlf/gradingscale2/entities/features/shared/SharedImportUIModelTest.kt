package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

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

    private fun TestScope.model(): SharedImportUIModel {
        val model = SharedImportUIModel(CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)), catalog)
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
}

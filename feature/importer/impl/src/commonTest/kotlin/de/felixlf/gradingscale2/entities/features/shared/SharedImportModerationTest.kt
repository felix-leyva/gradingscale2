package de.felixlf.gradingscale2.entities.features.shared

import arrow.core.left
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_undo_failed
import de.felixlf.gradingscale2.core.ui.resources.moderation_blocked_snackbar
import de.felixlf.gradingscale2.core.ui.resources.moderation_blocked_unnamed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.moderation_hidden_snackbar
import de.felixlf.gradingscale2.core.ui.resources.moderation_not_saved
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedError
import de.felixlf.gradingscale2.uicomponents.uitext.uiTextOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Hiding and blocking (#298). The fake catalogue fails on any report, so these also show that neither sends one. */
@OptIn(ExperimentalCoroutinesApi::class)
class SharedImportModerationTest {
    private val other = SharedTestData.otherSharer

    /** Of one person: 1, 3, 4 and 5, over two types and two countries. Of another: 2 and 6. */
    private val catalog = FakeSharedCatalog().apply {
        entries += SharedTestData.entry(2, "Essay", by = other)
        entries += SharedTestData.entry(1, "Oral exam")
        entries += SharedTestData.entry(3, "Oral talk")
        entries += SharedTestData.entry(4, "Spanish", country = "ES")
        entries += SharedTestData.entry(6, "Points of another", type = SharedType.GradeScales, by = other)
        entries += SharedTestData.entry(5, "Points", type = SharedType.GradeScales)
        items[SharedTestData.id(1)] = SharedTestData.rubricItem(1)
        items[SharedTestData.id(2)] = SharedTestData.rubricItem(2, by = other, sharedBy = null)
        items[SharedTestData.id(3)] = SharedTestData.rubricItem(3)
    }
    private val store = FakeModerationStore()

    private fun TestScope.model(): SharedImportUIModel {
        val model = SharedImportUIModel(
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            catalog = catalog,
            importSharedItem = { _, _ -> ImportSharedError.NotSaved.left() },
            getImportedItems = { flowOf(persistentListOf<ImportedItem>()) },
            getAllGradeScales = { flowOf(persistentListOf()) },
            getAcceptedSharingRules = { flowOf(SharingRules.VERSION) },
            moderation = store.moderation,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }
        model.show("DE")
        return model
    }

    private fun SharedImportUIModel.show(country: String, type: SharedType = SharedType.Rubrics) =
        sendCommand(SharedImportCommand.Show(type, country))

    private fun SharedImportUIModel.open(number: Int) = sendCommand(SharedImportCommand.Open(SharedTestData.id(number)))

    /** The names shown, and how many more are left out. */
    private fun SharedImportUIModel.shown(): Pair<List<String>, Int> {
        val results = assertIs<SharedListState.Results>(uiState.value.list)
        return results.entries.map { it.name } to results.hiddenCount
    }

    private suspend fun undo() = assertNotNull(store.snackbars.last().second).invoke()

    @Test
    fun hidingTakesOneItemOut_closesItsPreview_andUndoBringsItBackToTheListOnly() = runTest {
        val model = model()
        model.open(1)

        model.sendCommand(SharedImportCommand.Hide)

        assertEquals(listOf("Essay", "Oral talk") to 1, model.shown())
        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
        assertEquals(uiTextOf(Res.string.moderation_hidden_snackbar, "Oral exam"), store.snackbars.single().first)

        undo()
        assertEquals(listOf("Essay", "Oral exam", "Oral talk") to 0, model.shown())
        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
        assertEquals(1, catalog.searches.size)
    }

    @Test
    fun blockingTakesOutAllOfThatPerson_inBothTypesAndEveryCountry() = runTest {
        val model = model()
        model.open(1)

        model.sendCommand(SharedImportCommand.Block)

        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
        assertEquals(uiTextOf(Res.string.moderation_blocked_snackbar, "R. K."), store.snackbars.single().first)
        assertEquals(listOf("Essay") to 2, model.shown())
        model.show("DE", SharedType.GradeScales)
        assertEquals(listOf("Points of another") to 1, model.shown())
        model.show("ES")
        assertEquals(emptyList<String>() to 1, model.shown())

        undo()
        assertEquals(listOf("Spanish") to 0, model.shown())
    }

    /** As from a link, or a list which is older than the block. */
    @Test
    fun anItemOfSomeoneBlocked_neverShowsItsPreview() = runTest {
        val model = model()
        model.open(1)
        model.sendCommand(SharedImportCommand.Block)

        model.open(3)

        assertEquals(SharedPreviewState.None, model.uiState.value.preview)
    }

    @Test
    fun someoneWithoutAName_isBlockedToo() = runTest {
        val model = model()
        model.open(2)

        model.sendCommand(SharedImportCommand.Block)

        assertEquals(uiTextOf(Res.string.moderation_blocked_unnamed_snackbar), store.snackbars.single().first)
        assertEquals(listOf("Oral exam", "Oral talk") to 1, model.shown())
    }

    @Test
    fun theHiddenItemsAreCounted_onlyWhereTheSearchWouldFindThem() = runTest {
        val model = model()
        model.open(1)
        model.sendCommand(SharedImportCommand.Block)

        model.sendCommand(SharedImportCommand.Search("exam"))
        assertEquals(emptyList<String>() to 1, model.shown())
        model.sendCommand(SharedImportCommand.Search("essay"))
        assertEquals(listOf("Essay") to 0, model.shown())
    }

    /** Hidden and blocked at once counts once, and is back only when both are taken back. */
    @Test
    fun theListTakesBothBack() = runTest {
        val model = model()
        model.open(1)
        model.sendCommand(SharedImportCommand.Hide)
        model.open(3)
        model.sendCommand(SharedImportCommand.Block)
        assertEquals(listOf("Essay") to 2, model.shown())
        assertEquals(2, model.uiState.value.moderation.size)

        model.sendCommand(SharedImportCommand.Unblock(SharedTestData.sharer))
        assertEquals(listOf("Essay", "Oral talk") to 1, model.shown())
        model.sendCommand(SharedImportCommand.ShowAgain(SharedTestData.id(1)))

        assertEquals(listOf("Essay", "Oral exam", "Oral talk") to 0, model.shown())
        assertEquals(0, model.uiState.value.moderation.size)
    }

    @Test
    fun aHideOrBlockWhichIsNotStored_saysSo_andKeepsThePreview() = runTest {
        val model = model()
        model.open(1)
        store.isBroken = true

        model.sendCommand(SharedImportCommand.Hide)
        model.sendCommand(SharedImportCommand.Block)

        assertIs<SharedPreviewState.Shown>(model.uiState.value.preview)
        assertEquals(List(2) { uiTextOf(Res.string.moderation_not_saved) }, store.snackbars.map { it.first })
        assertNull(store.snackbars.last().second)
    }

    @Test
    fun anUndoWhichIsNotStored_saysSo() = runTest {
        val model = model()
        model.open(1)
        model.sendCommand(SharedImportCommand.Hide)
        store.isBroken = true

        undo()

        assertEquals(uiTextOf(Res.string.classes_undo_failed), store.snackbars.last().first)
        assertEquals(1, model.shown().second)
    }

    /** The list is over the snackbars on a wide window, so it says it itself, until it works or is opened again. */
    @Test
    fun anUnblockWhichIsNotStored_isSaidInTheList() = runTest {
        val model = model()
        model.open(1)
        model.sendCommand(SharedImportCommand.Block)
        store.isBroken = true

        model.sendCommand(SharedImportCommand.Unblock(SharedTestData.sharer))
        assertEquals(true, model.uiState.value.moderation.hasFailed)
        assertEquals(1, store.snackbars.size)

        model.sendCommand(SharedImportCommand.HiddenAndBlockedOpened)
        assertEquals(false, model.uiState.value.moderation.hasFailed)
    }

    @Test
    fun beforeTheDeviceListsAreRead_noItemIsShown() = runTest {
        store.isRead.value = false
        val model = model()
        assertEquals(SharedImportUIState().list, model.uiState.value.list)

        store.isRead.value = true

        assertEquals(3, model.shown().first.size)
    }
}

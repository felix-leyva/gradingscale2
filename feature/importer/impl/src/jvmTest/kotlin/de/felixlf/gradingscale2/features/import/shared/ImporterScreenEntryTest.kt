package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.cash.molecule.RecompositionMode
import arrow.core.left
import arrow.core.right
import arrow.core.some
import de.felixlf.gradingscale2.entities.features.examples.FakeExampleRubricApi
import de.felixlf.gradingscale2.entities.features.shared.FakeModerationStore
import de.felixlf.gradingscale2.entities.features.shared.FakeSharedCatalog
import de.felixlf.gradingscale2.entities.features.shared.SharedTestData
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.entities.network.ExampleRubricApi
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.uimodel.StateProducer
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.ImportRemoteGradeScaleIntoDbUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.TrackErrorUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.BlockSharerUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HideShareUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ObserveBlockedSharersUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ObserveHiddenSharesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ShowShareUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.UnblockSharerUseCase
import de.felixlf.gradingscale2.entities.util.AppLanguage
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
import de.felixlf.gradingscale2.feature.importer.api.ImporterScreenEntry
import de.felixlf.gradingscale2.feature.importer.api.ModerationSlots
import de.felixlf.gradingscale2.feature.importer.api.PreviewedShare
import de.felixlf.gradingscale2.feature.importer.di.importerFeatureModule
import de.felixlf.gradingscale2.features.import.examples.ExamplePreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.koinInject
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** The screen as the app gets it: from the Koin module, with the real models behind it. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ImporterScreenEntryTest {
    private val catalog = FakeSharedCatalog().apply {
        entries += SharedTestData.entry(1, "Oral exam")
        items[SharedTestData.id(1)] = SharedTestData.rubricItem(1)
    }
    private val exampleApi = FakeExampleRubricApi().apply { answer = ExamplePreviewData.examples.right() }
    private val ownScales = MutableStateFlow(persistentListOf<GradeScale>())
    private val exampleImports = mutableListOf<String>()
    private val host = TestScreenHost()
    private var isOpenBroken = false
    private val importedItems = MutableStateFlow(persistentListOf<ImportedItem>())
    private val importedCopies = mutableListOf<String>()
    private val openedCopies = mutableListOf<String>()
    private val reports = mutableListOf<String>()
    private val menus = mutableListOf<PreviewedShare>()
    private var offersModeration = true
    private val store = FakeModerationStore()
    private val acceptedRules = MutableStateFlow<Int?>(SharingRules.VERSION)
    private val rulesWindows = mutableListOf<String>()
    private var place by mutableStateOf(ImportPlace(ImportPart.Rubrics, "DE"))
    private val deviceLocale = Locale.getDefault()

    @BeforeTest
    fun setMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun reset() {
        Dispatchers.resetMain()
        Locale.setDefault(deviceLocale)
    }

    private val fakes = module {
        single<DispatcherProvider> { TestDispatchers }
        single<SharedCatalog> { catalog }
        single<StateProducer> {
            object : StateProducer {
                override val scope = CoroutineScope(Dispatchers.Unconfined)
                override val recompositionMode = RecompositionMode.Immediate
            }
        }
        single {
            GetRemoteGradeScalesUseCase {
                persistentListOf(CountryGradingScales("Germany", listOf("German grades"))).right()
            }
        }
        single {
            GetRemoteGradeScaleUseCase {
                if (isOpenBroken) {
                    RemoteError(500, "down").left()
                } else {
                    GradeScaleDTO("German grades", "Germany", listOf(GradeDTO("sehr gut", 0.9))).right()
                }
            }
        }
        single { ImportRemoteGradeScaleIntoDbUseCase { "id".some() } }
        single { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
        single { TrackErrorUseCase { _, _, _ -> } }
        single { GetAllGradeScalesUseCase { ownScales } }
        single { GetLastSelectedGradeScaleIdUseCase { null } }
        single<ExampleRubricApi> { exampleApi }
        single { AppLanguage { "en" } }
        single {
            ImportExampleRubricUseCase { example, gradeScaleId ->
                exampleImports += "${example.name} on $gradeScaleId"
                "example-copy".right()
            }
        }
        single { GetImportedItemsUseCase { importedItems } }
        single { GetAcceptedSharingRulesUseCase { acceptedRules } }
        single { ObserveHiddenSharesUseCase { store.hidden } }
        single { ObserveBlockedSharersUseCase { store.blocked } }
        single { HideShareUseCase(store::hide) }
        single { ShowShareUseCase(store::show) }
        single { BlockSharerUseCase(store::block) }
        single { UnblockSharerUseCase(store::unblock) }
        single { ShowTextSnackbarUseCase { _, _ -> } }
        single {
            ImportSharedItemUseCase { id, _ ->
                val item = ImportedItem(SharedType.Rubrics, "copy", id.value, "DE", null, 0)
                importedItems.value = persistentListOf(item)
                item.right()
            }
        }
    }

    private fun screen(isSharingAvailable: Boolean, width: Int = 400, block: ComposeUiTest.() -> Unit) {
        val app = koinApplication().apply {
            koin.loadModules(
                listOf(importerFeatureModule, fakes, module { single { SharingAvailability(isSharingAvailable) } }),
            )
        }
        runDesktopComposeUiTest(width = width, height = 1000) {
            setContent {
                CompositionLocalProvider(
                    LocalLifecycleOwner provides host,
                    LocalViewModelStoreOwner provides host,
                    LocalNavigationEventDispatcherOwner provides host,
                ) {
                    KoinIsolatedContext(app) {
                        AppTheme {
                            koinInject<ImporterScreenEntry>()(
                                Modifier,
                                place,
                                { place = it },
                                { part, itemId -> importedCopies += "$part $itemId" },
                                { part, itemId -> openedCopies += "$part $itemId" },
                                moderationSlots().takeIf { offersModeration },
                                rulesWindow(),
                            )
                        }
                    }
                }
            }
            waitForIdle()
            block()
        }
        host.viewModelStore.clear()
        app.close()
    }

    /** Stands for the menu and the windows of the sharing feature: they note what they were opened for. */
    private fun moderationSlots() = ModerationSlots(
        reportWindow = { part, shareId, onDismiss ->
            LaunchedEffect(shareId) { reports += "$part $shareId" }
            Text("Close the report", Modifier.clickable(onClick = onDismiss))
        },
        menu = { share, expanded, onDismiss, onReportItem, onHide, onReportPerson, onBlock ->
            if (expanded) {
                LaunchedEffect(share) { menus += share }
                Column {
                    listOf("item" to onReportItem, "hide" to onHide, "person" to onReportPerson, "block" to onBlock)
                        .forEach { (name, choose) ->
                            Text(
                                text = "Choose $name",
                                modifier = Modifier.clickable {
                                    onDismiss()
                                    choose()
                                },
                            )
                        }
                }
            }
        },
        personReportWindow = { share, onDismiss ->
            Text("Close the report of ${share.sharedBy}", Modifier.clickable(onClick = onDismiss))
        },
        blockQuestion = { share, onBlock, onDismiss ->
            Column {
                Text("Yes, block ${share.sharerCode}", Modifier.clickable(onClick = onBlock))
                Text("No", Modifier.clickable(onClick = onDismiss))
            }
        },
    )

    /** Stands for the sharing rules of the sharing feature. */
    private fun rulesWindow(): @Composable (Boolean, () -> Unit, () -> Unit) -> Unit = { isReading, onAccepted, onDismiss ->
        LaunchedEffect(isReading) { rulesWindows += if (isReading) "to read" else "to accept" }
        Column {
            if (!isReading) Text("Accept the rules", Modifier.clickable(onClick = onAccepted))
            Text("Leave the rules", Modifier.clickable(onClick = onDismiss))
        }
    }

    @Test
    fun theFirstSharedItemOpens_onlyAfterTheRulesAreAccepted() {
        acceptedRules.value = null

        screen(isSharingAvailable = true) {
            onNodeWithText("Oral exam").performClick()
            waitForIdle()
            onNodeWithText("Leave the rules").performClick()
            waitForIdle()
            onNodeWithText("Import a copy").assertDoesNotExist()
            assertTrue(catalog.asked.isEmpty())

            onNodeWithText("Oral exam").performClick()
            waitForIdle()
            onNodeWithText("Accept the rules").performClick()
            waitForIdle()

            onNodeWithText("Import a copy").assertExists()
            onNodeWithText("Accept the rules").assertDoesNotExist()
            assertEquals(listOf("to accept", "to accept"), rulesWindows)
        }
    }

    @Test
    fun officialScalesAskForNoRules() {
        acceptedRules.value = null
        place = ImportPlace(ImportPart.GradeScales, "DE")

        screen(isSharingAvailable = true) {
            onNodeWithText("German grades").performClick()
            waitForIdle()

            onNodeWithText("sehr gut", substring = true).assertExists()
            assertTrue(rulesWindows.isEmpty())
        }
    }

    @Test
    fun theRulesAreReadAgain_fromTheLinkAtTheEndOfTheList() = screen(isSharingAvailable = true) {
        onNodeWithText("Privacy policy").assertExists()
        onNodeWithText("Sharing rules").performClick()
        waitForIdle()

        assertEquals(listOf("to read"), rulesWindows)
        onNodeWithText("Accept the rules").assertDoesNotExist()
        onNodeWithText("Leave the rules").performClick()
        waitForIdle()
        onNodeWithText("Leave the rules").assertDoesNotExist()
    }

    /** Opens the first item and chooses from its menu. */
    private fun ComposeUiTest.choose(action: String) {
        onNodeWithText("Oral exam").performClick()
        waitForIdle()
        onNode(hasContentDescription(MENU) or hasText(MENU)).performClick()
        waitForIdle()
        onNodeWithText("Choose $action").performClick()
        waitForIdle()
        onNodeWithText("Choose $action").assertDoesNotExist()
    }

    @Test
    fun theMenuGetsTheItem_andOpensItsReport_untilItIsClosed() = screen(isSharingAvailable = true) {
        choose("item")
        val item = SharedTestData.id(1).value
        assertEquals(PreviewedShare(ImportPart.Rubrics, item, SharedTestData.sharer.value, "R. K.", "Oral exam"), menus.single())
        assertEquals(listOf("Rubrics $item"), reports)

        onNodeWithText("Close the report").performClick()
        waitForIdle()
        onNodeWithText("Close the report").assertDoesNotExist()
    }

    @Test
    fun theReportOfThePerson_isAnotherWindow() = screen(isSharingAvailable = true) {
        choose("person")
        assertTrue(reports.isEmpty())

        onNodeWithText("Close the report of R. K.").performClick()
        waitForIdle()
        onNodeWithText("Close the report of R. K.").assertDoesNotExist()
        onNodeWithText("Import a copy").assertExists()
    }

    /** As after the process was killed: the window is remembered, the preview is not. */
    @Test
    fun theWindowGoesWithItsPreview_andDoesNotComeBack() = screen(isSharingAvailable = true) {
        choose("item")

        place = ImportPlace(ImportPart.Rubrics, "AT")
        waitForIdle()
        onNodeWithText("Close the report").assertDoesNotExist()

        place = ImportPlace(ImportPart.Rubrics, "DE")
        waitForIdle()
        onNodeWithText("Oral exam").performClick()
        waitForIdle()
        onNodeWithText("Close the report").assertDoesNotExist()
    }

    @Test
    fun hidingAsksNothing_andTheListBringsItBack_onAPhone() = screen(isSharingAvailable = true) {
        choose("hide")
        onNodeWithText("Import a copy").assertDoesNotExist()
        onNodeWithText("Oral exam").assertDoesNotExist()
        onNodeWithText("1 item is hidden.").assertExists()

        onNodeWithText("Hidden and blocked (1)").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Hidden on this device only.").assertExists()
        onNodeWithText("1 item is hidden.").assertDoesNotExist()
        onNodeWithContentDescription("Show “Oral exam” again").performClick()
        waitForIdle()
        onNodeWithText("Nothing hidden or blocked").assertExists()

        back()
        onNodeWithText("Oral exam").assertExists()
        assertEquals(0, host.leftAppCount)
        back()
        assertEquals(1, host.leftAppCount)
    }

    @Test
    fun blockingAsksFirst_andTheListUnblocks_onADesktop() = screen(isSharingAvailable = true, width = 1400) {
        choose("block")
        assertTrue(store.blocked.value.isEmpty())
        onNodeWithText("No").performClick()
        waitForIdle()
        assertTrue(store.blocked.value.isEmpty())

        onNodeWithText(MENU).performClick()
        waitForIdle()
        onNodeWithText("Choose block").performClick()
        waitForIdle()
        onNodeWithText("Yes, block ${SharedTestData.sharer.value}").performClick()
        waitForIdle()
        onNodeWithText("1 item is hidden.").assertExists()
        onNodeWithText("Choose an item to see it here.").assertExists()

        onNodeWithText("Hidden and blocked (1)").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("R. K.").assertExists()
        onNodeWithContentDescription("Unblock R. K., blocked from “Oral exam”").performClick()
        waitForIdle()
        onNodeWithText("Done").performClick()
        waitForIdle()

        onNodeWithText("Nothing hidden or blocked").assertDoesNotExist()
        onNodeWithText("Oral exam").assertExists()
    }

    @Test
    fun withoutSlots_thePreviewHasNoMenu_andTheListNoLink() {
        offersModeration = false

        screen(isSharingAvailable = true) {
            onNodeWithText("Hidden and blocked").assertDoesNotExist()
            onNodeWithText("Oral exam").performClick()
            waitForIdle()

            onNodeWithText("Import a copy").assertExists()
            onNodeWithContentDescription(MENU).assertDoesNotExist()
        }
    }

    private fun onPublicPart(part: ImportPart, block: ComposeUiTest.() -> Unit) {
        place = ImportPlace(part, "DE")
        screen(isSharingAvailable = false, block = block)
    }

    @Test
    fun withoutAServer_theScalesAreTheOldScreen_andNothingIsAsked() = onPublicPart(ImportPart.GradeScales) {
        onNodeWithText("German grades").assertExists()
        onNodeWithText("Official").assertDoesNotExist()
        onNodeWithText("Sharing rules").assertDoesNotExist()
        onNodeWithText("Hidden and blocked").assertDoesNotExist()

        onNodeWithText("German grades").performClick()
        waitForIdle()
        onNodeWithText("sehr gut", substring = true).assertExists()
        onNodeWithText(MENU).assertDoesNotExist()
        onNodeWithContentDescription(MENU).assertDoesNotExist()

        assertTrue(menus.isEmpty())
        assertTrue(catalog.searches.isEmpty())
        assertTrue(exampleApi.requests.isEmpty())
        assertTrue(rulesWindows.isEmpty())
    }

    @Test
    fun withoutAServer_theExamplesAreTheOtherPart_andAreReadWhenItShows() = onPublicPart(ImportPart.GradeScales) {
        onNodeWithText("Rubrics").performClick()
        waitForIdle()

        assertEquals(ImportPlace(ImportPart.Rubrics, "DE"), place)
        assertEquals(listOf("en"), exampleApi.requests)
        onNodeWithText("Oral presentation").assertExists()
        onNodeWithText("German grades").assertDoesNotExist()
        onNodeWithText("Privacy policy").assertExists()

        onNodeWithText("Grade scales").performClick()
        waitForIdle()
        onNodeWithText("German grades").assertExists()
        assertTrue(catalog.searches.isEmpty())
    }

    @Test
    fun anImportedExample_opensTheCopy_andIsNotReportedAsAShare() {
        ownScales.value = persistentListOf(GradeScale("s1", "Points", 10.0, persistentListOf()))
        onPublicPart(ImportPart.Rubrics) {
            onNodeWithText("Argumentative text").performClick()
            waitForIdle()
            onNodeWithText("not endorsed by any school", substring = true).assertExists()

            onNodeWithText("Import").performClick()
            waitForIdle()

            assertEquals(listOf("Argumentative text on s1"), exampleImports)
            assertEquals(listOf("Rubrics example-copy"), openedCopies)
            assertTrue(importedCopies.isEmpty())
            onNodeWithText("Cancel").assertDoesNotExist()
        }
    }

    /** The rules are for what teachers shared. */
    @Test
    fun withAServer_anExampleIsReadAndImported_withoutTheSharingRules() {
        ownScales.value = persistentListOf(GradeScale("s1", "Points", 10.0, persistentListOf()))
        acceptedRules.value = null
        listOf(400, 1400).forEach { width ->
            screen(isSharingAvailable = true, width = width) {
                onNodeWithText("Oral exam").assertExists()
                onNodeWithText("Argumentative text").performClick()
                waitForIdle()
                onNodeWithText("not endorsed by any school", substring = true).assertExists()

                onNode(hasText("Import") and hasClickAction()).performClick()
                waitForIdle()
                onNodeWithText("Cancel").assertDoesNotExist()
            }
        }

        assertEquals(List(2) { "Argumentative text on s1" }, exampleImports)
        assertEquals(List(2) { "Rubrics example-copy" }, openedCopies)
        assertTrue(importedCopies.isEmpty())
        assertTrue(rulesWindows.isEmpty())
        assertTrue(catalog.asked.isEmpty())
    }

    @Test
    fun withAServer_theScalesDoNotAskForTheExamples_andTheRubricsAskOnce() {
        place = ImportPlace(ImportPart.GradeScales, "DE")
        screen(isSharingAvailable = true) {
            assertTrue(exampleApi.requests.isEmpty())

            onNodeWithText("Rubrics").performClick()
            waitForIdle()
            onNodeWithText("Oral presentation").assertExists()

            onNodeWithText("Grade scales").performClick()
            waitForIdle()
            onNodeWithText("Example rubrics").assertDoesNotExist()
            onNodeWithText("Rubrics").performClick()
            waitForIdle()
            onNodeWithText("Oral presentation").assertExists()
            assertEquals(listOf("en"), exampleApi.requests)
        }
    }

    @Test
    fun withAServer_theSearchFiltersTheExamplesToo() = screen(isSharingAvailable = true) {
        onNode(hasSetTextAction()).performTextInput("TEXT argum")
        waitForIdle()
        onNodeWithText("Argumentative text").assertExists()
        onNodeWithText("Oral presentation").assertDoesNotExist()
        onNodeWithText("Oral exam").assertDoesNotExist()
        onNodeWithText("Nothing found").assertDoesNotExist()

        onNode(hasSetTextAction()).performTextInput(" zzz")
        waitForIdle()
        onNodeWithText("Example rubrics").assertDoesNotExist()
        onNodeWithText("Nothing found").assertExists()
    }

    @Test
    fun withAServer_failedExamplesAreAskedForAgain() {
        exampleApi.answer = RemoteError(500, "down").left()

        screen(isSharingAvailable = true) {
            onNodeWithText("Oral exam").assertExists()
            exampleApi.answer = ExamplePreviewData.examples.right()
            onNodeWithText("Retry").performClick()
            waitForIdle()

            onNodeWithText("Oral presentation").assertExists()
            assertEquals(1, catalog.searches.size)
        }
    }

    @Test
    fun backClosesTheDescriptors_thenThePreview_thenLeavesTheTab() = screen(isSharingAvailable = true) {
        onNodeWithText("Oral exam").performClick()
        waitForIdle()
        onNodeWithText("2 of 6 written").performClick()
        waitForIdle()
        onNodeWithText("Right tenses").assertExists()

        back()
        onNodeWithText("Right tenses").assertDoesNotExist()
        onNodeWithText("2 of 6 written").assertExists()

        back()
        onNodeWithText("2 of 6 written").assertDoesNotExist()
        onNodeWithText("Shared by teachers").assertExists()
        assertEquals(0, host.leftAppCount)

        back()
        assertEquals(1, host.leftAppCount)
    }

    @Test
    fun withoutAChosenCountry_theOneOfTheDeviceIsUsed() {
        Locale.setDefault(Locale.forLanguageTag("de-CH"))
        place = ImportPlace(ImportPart.Rubrics, null)

        screen(isSharingAvailable = true) {
            // A German device reads German texts, so the country is named in German too.
            onNodeWithText("Schweiz").assertExists()
            assertEquals(listOf(SharedType.Rubrics to "CH"), catalog.searches.toList())
        }
    }

    @Test
    fun anOfficialScaleWhichCannotBeRead_isSaidInADialog_andTheNextTryWorks() {
        place = ImportPlace(ImportPart.GradeScales, "DE")
        isOpenBroken = true

        screen(isSharingAvailable = true) {
            onNodeWithText("German grades").performClick()
            waitForIdle()
            onNodeWithText(OPEN_FAILED).assertExists()

            onNodeWithText("Close").performClick()
            waitForIdle()
            onNodeWithText(OPEN_FAILED).assertDoesNotExist()

            isOpenBroken = false
            onNodeWithText("German grades").performClick()
            waitForIdle()
            onNodeWithText("sehr gut", substring = true).assertExists()
            onNodeWithText(OPEN_FAILED).assertDoesNotExist()
        }
    }

    @Test
    fun aRubricIsImported_andThenCanBeOpened() = screen(isSharingAvailable = true) {
        onNodeWithText("Oral exam").performClick()
        waitForIdle()
        onNodeWithText("Import a copy").performClick()
        waitForIdle()
        assertEquals(listOf("Rubrics copy"), importedCopies)

        onNodeWithText("Oral exam").performClick()
        waitForIdle()
        onNodeWithText("You already have this").assertExists()
        onNodeWithText("Imported on 1 January 1970. Your copy may be different now.").assertExists()
        onNodeWithText("Import a copy").assertDoesNotExist()
        onNodeWithText("Import again").assertExists()
        onNodeWithText("Open mine").performClick()
        waitForIdle()

        assertEquals(listOf("Rubrics copy"), openedCopies)
    }

    private fun ComposeUiTest.back() {
        runOnIdle { host.pressBack() }
        waitForIdle()
    }

    private companion object {
        const val MENU = "Report or block"
        const val OPEN_FAILED = "An error occurred while trying to load the selected grade scale"
    }
}

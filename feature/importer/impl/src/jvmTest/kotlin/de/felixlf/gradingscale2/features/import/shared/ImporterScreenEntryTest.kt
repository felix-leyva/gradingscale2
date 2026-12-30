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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.cash.molecule.RecompositionMode
import arrow.core.left
import arrow.core.right
import arrow.core.some
import de.felixlf.gradingscale2.entities.features.shared.FakeSharedCatalog
import de.felixlf.gradingscale2.entities.features.shared.SharedTestData
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.uimodel.StateProducer
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.ImportRemoteGradeScaleIntoDbUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.TrackErrorUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
import de.felixlf.gradingscale2.feature.importer.api.ImporterScreenEntry
import de.felixlf.gradingscale2.feature.importer.di.importerFeatureModule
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
import kotlinx.coroutines.flow.flowOf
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
    private val host = TestScreenHost()
    private var isOpenBroken = false
    private val importedItems = MutableStateFlow(persistentListOf<ImportedItem>())
    private val importedCopies = mutableListOf<String>()
    private val openedCopies = mutableListOf<String>()
    private val reports = mutableListOf<String>()
    private var offersReport = true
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
        single { GetAllGradeScalesUseCase { flowOf(persistentListOf()) } }
        single { GetImportedItemsUseCase { importedItems } }
        single { GetAcceptedSharingRulesUseCase { acceptedRules } }
        single {
            ImportSharedItemUseCase { id, _ ->
                val item = ImportedItem(SharedType.Rubrics, "copy", id.value, "DE", null, 0)
                importedItems.value = persistentListOf(item)
                item.right()
            }
        }
    }

    private fun screen(isSharingAvailable: Boolean, block: ComposeUiTest.() -> Unit) {
        val app = koinApplication().apply {
            koin.loadModules(
                listOf(importerFeatureModule, fakes, module { single { SharingAvailability(isSharingAvailable) } }),
            )
        }
        runDesktopComposeUiTest(width = 400, height = 1000) {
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
                                reportWindow(),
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

    /** Stands for the window of the sharing feature: it notes what it was opened for and closes on a tap. */
    private fun reportWindow(): (@Composable (ImportPart, String, () -> Unit) -> Unit)? {
        if (!offersReport) return null
        return { part, shareId, onDismiss ->
            LaunchedEffect(shareId) { reports += "$part $shareId" }
            Text("Close the report", Modifier.clickable(onClick = onDismiss))
        }
    }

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

    @Test
    fun aPreviewOpensTheReportWindow_forItsItem_untilItIsClosed() = screen(isSharingAvailable = true) {
        onNodeWithText("Oral exam").performClick()
        waitForIdle()
        onNodeWithContentDescription("Report").performClick()
        waitForIdle()
        assertEquals(listOf("Rubrics ${SharedTestData.id(1).value}"), reports)

        onNodeWithText("Close the report").performClick()
        waitForIdle()
        onNodeWithText("Close the report").assertDoesNotExist()
    }

    /** As after the process was killed: the window is remembered, the preview is not. */
    @Test
    fun theReportWindowGoesWithItsPreview_andDoesNotComeBack() = screen(isSharingAvailable = true) {
        onNodeWithText("Oral exam").performClick()
        waitForIdle()
        onNodeWithContentDescription("Report").performClick()
        waitForIdle()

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
    fun withoutAReportWindow_thePreviewHasNoReport() {
        offersReport = false

        screen(isSharingAvailable = true) {
            onNodeWithText("Oral exam").performClick()
            waitForIdle()

            onNodeWithText("Import a copy").assertExists()
            onNodeWithContentDescription("Report").assertDoesNotExist()
        }
    }

    @Test
    fun withoutAServer_theScreenIsTheOldOne_andNothingIsAsked() = screen(isSharingAvailable = false) {
        onNodeWithText("German grades").assertExists()
        onNodeWithText("Rubrics").assertDoesNotExist()
        onNodeWithText("Official").assertDoesNotExist()
        onNodeWithText("Sharing rules").assertDoesNotExist()

        assertTrue(catalog.searches.isEmpty())
        assertTrue(rulesWindows.isEmpty())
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
        onNodeWithText("1 shared rubric").assertExists()
        assertEquals(0, host.leftAppCount)

        back()
        assertEquals(1, host.leftAppCount)
    }

    @Test
    fun withoutAChosenCountry_theOneOfTheDeviceIsUsed() {
        Locale.setDefault(Locale.forLanguageTag("de-CH"))
        place = ImportPlace(ImportPart.Rubrics, null)

        screen(isSharingAvailable = true) {
            onNodeWithText("Switzerland").assertExists()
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
        const val OPEN_FAILED = "An error occurred while trying to load the selected grade scale"
    }
}

package de.felixlf.gradingscale2.export

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import arrow.core.right
import de.felixlf.gradingscale2.account.AccountProbes
import de.felixlf.gradingscale2.account.accountTripwires
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import de.felixlf.gradingscale2.entities.features.export.GradesCsvExport
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.usecases.ExportDataAsJsonUseCase
import de.felixlf.gradingscale2.entities.usecases.ExportGradesAsCsvUseCase
import de.felixlf.gradingscale2.entities.usecases.GetExportSummaryUseCase
import de.felixlf.gradingscale2.feature.export.di.exportFeatureModule
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.RubricPart
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Export my data" in the whole app; only the database and the dialogs of the system are missing. */
@OptIn(ExperimentalTestApi::class)
class ExportInAppTest {
    private val savedNames = mutableListOf<String>()

    private inner class FakeSaver : ExportFileSaver {
        override suspend fun save(files: ImmutableList<ExportFile>): ExportSaveResult {
            savedNames += files.map { it.name }
            return ExportSaveResult(
                saved = files.map { SavedExportFile(it.name, it.mimeType) }.toImmutableList(),
                place = SavedPlace.Chosen,
                stop = null,
            )
        }
    }

    private val storedData = module {
        single<ExportFileSaver> { FakeSaver() }
        single { GetExportSummaryUseCase { ExportSummary(1, 1, 1, 1).right() } }
        single { ExportDataAsJsonUseCase { ExportFile("all.json", "application/json", "{}").right() } }
        single {
            ExportGradesAsCsvUseCase { _, _ -> GradesCsvExport(ExportFile("grades.csv", "text/csv", ""), 0, 0, 0).right() }
        }
    }

    private fun app(vararg modules: Module) = NavTestApp(EvaluationTestWorld("Ana").modules + exportFeatureModule + storedData + modules)

    /** A release: anything of accounts which is asked for fails the test. */
    private fun release() = app(accountTripwires)

    private val isExportButton = hasContentDescription(TITLE) and hasClickAction()

    private fun ComposeUiTest.countOfButtons() = onAllNodes(isExportButton).fetchSemanticsNodes().size

    private fun ComposeUiTest.onEveryPlace(app: NavTestApp, check: (Destinations, RubricPart?) -> Unit) {
        Destinations.entries.forEach { tab ->
            with(app) { navigate { selectTab(tab) } }
            val parts = if (tab == Destinations.RubricsAndClasses) RubricPart.entries else listOf(null)
            parts.forEach { part ->
                part?.let { with(app) { navigate { selectPart(it) } } }
                check(tab, part)
            }
        }
    }

    private fun ComposeUiTest.openExport() {
        onNode(isExportButton).performClick()
        waitForIdle()
    }

    @Test
    fun onAPhone_theButtonIsInTheTitleOfTheLists() = release().let { app ->
        app.run(widthDp = 400, heightDp = 900) {
            onEveryPlace(app) { tab, part ->
                assertEquals(if (part == null) 0 else 1, countOfButtons(), "$tab $part")
                if (part != null) onNode(isExportButton).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            }
        }
    }

    @Test
    fun withARail_theButtonIsOnlyThere_onEveryScreen() = listOf(1280 to 800, 640 to 360).forEach { (width, height) ->
        val app = release()
        app.run(widthDp = width, heightDp = height) {
            onEveryPlace(app) { tab, part ->
                assertEquals(1, countOfButtons(), "$tab $part, $width x $height")
                onNode(isExportButton).assertHeightIsAtLeast(48.dp)
            }
        }
    }

    @Test
    fun theButton_opensTheWindow_whichSavesWithoutAnyAccount() = release().let { app ->
        app.run(widthDp = 1280, heightDp = 800) {
            openExport()
            onNodeWithText("Contains student names and grades").assertExists()

            onNodeWithText("Export").performClick()
            waitForIdle()

            assertEquals(listOf("all.json", "grades.csv"), savedNames)
            onNodeWithText("Your files are saved").assertExists()
            onNodeWithText("Done").performClick()
            waitForIdle()
            onNode(isDialog()).assertDoesNotExist()
        }
    }

    @Test
    fun theWindow_survivesAResizeAndATabChange_andIsAFreshFormAfterTheProcessEnded() = release().let { app ->
        app.run(widthDp = 1280, heightDp = 800) {
            with(app) {
                openExport()
                onNodeWithText("Export").performClick()
                waitForIdle()

                resizeWindow(400, 900)
                navigate { selectTab(Destinations.RubricsAndClasses) }
                onNodeWithText("Your files are saved").assertExists()

                endProcessAndReopen()
                onNodeWithText("Contains student names and grades").assertExists()
                assertEquals(2, savedNames.size)
            }
        }
    }

    @Test
    fun withAccounts_theAppHasNoButtonOfItsOwn() = AccountProbes().let { account ->
        listOf(400 to 900, 1280 to 800).forEach { (width, height) ->
            val app = app(account.entries, account.switchedOn)
            app.run(widthDp = width, heightDp = height) {
                onEveryPlace(app) { tab, part ->
                    val found = onAllNodes(hasText(TITLE) or hasContentDescription(TITLE)).fetchSemanticsNodes().size
                    assertEquals(0, found, "$tab $part, $width x $height")
                }
            }
        }
    }

    private companion object {
        const val TITLE = "Export my data"
    }
}

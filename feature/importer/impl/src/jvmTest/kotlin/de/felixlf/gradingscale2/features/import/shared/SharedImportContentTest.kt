package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_grade_get_remote_grades_error
import de.felixlf.gradingscale2.entities.features.shared.OfficialScale
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalTestApi::class)
class SharedImportContentTest {
    private val commands = mutableListOf<SharedImportCommand>()
    private val openedOfficial = mutableListOf<OfficialScale>()
    private val entry = SharedPreviewData.rubricEntries.first()

    private fun state(
        part: ImportPart = ImportPart.Rubrics,
        list: SharedListState = SharedListState.Results(SharedPreviewData.rubricEntries),
        preview: SharedPreviewState = SharedPreviewState.None,
        query: String = "",
        official: OfficialListState = OfficialListState(),
    ) = SharedScreenState(part, "DE", SharedImportUIState(query, list, preview), official)

    private fun screen(
        state: SharedScreenState,
        layout: AdaptiveLayout = AdaptiveLayout.Phone,
        onReport: ((ShareId) -> Unit)? = null,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = if (layout == AdaptiveLayout.Desktop) 1200 else 400, height = 1000) {
        setContent {
            AppTheme(darkTheme = false) {
                SharedImportContent(
                    state = state,
                    layout = layout,
                    callbacks = SharedScreenCallbacks(
                        onCommand = { commands += it },
                        onOpenOfficial = { openedOfficial += it },
                        onReport = onReport,
                    ),
                )
            }
        }
        block()
    }

    /** The entry is named with its size and month, and a tap opens it. */
    @Test
    fun aSharedRubric_isListedAndOpens() = screen(state()) {
        onNodeWithText("2 shared rubrics").assertExists()
        onNodeWithText("Spanish · Berlin · 4 criteria · 6 levels · Dec 2026").assertExists()

        onNodeWithText(entry.name).performClick()

        assertEquals(listOf<SharedImportCommand>(SharedImportCommand.Open(entry.id)), commands)
    }

    @Test
    fun officialScalesComeFirst_andOpenTodaysDialog() = screen(
        state(
            part = ImportPart.GradeScales,
            list = SharedListState.Results(SharedPreviewData.scaleEntries),
            official = OfficialListState(SharedPreviewData.officialScales),
        ),
    ) {
        onNodeWithText("Shared by teachers").assertExists()

        onNodeWithText("German grades 1–6").performClick()

        assertEquals(listOf(SharedPreviewData.officialScales.first()), openedOfficial)
    }

    @Test
    fun offline_saysSoAndRetries_withTheOfficialScalesStillThere() = screen(
        state(
            part = ImportPart.GradeScales,
            list = SharedListState.Failed(SharingError.Unreachable),
            official = OfficialListState(SharedPreviewData.officialScales),
        ),
    ) {
        onNodeWithText("German grades 1–6").assertExists()
        onNodeWithText("Could not reach the server. Check your connection.").assertExists()

        onNodeWithText("Retry").performClick()

        assertEquals(listOf<SharedImportCommand>(SharedImportCommand.RetryList), commands)
    }

    @Test
    fun nothingFound_onlyWhenBothSectionsAreEmpty() {
        val noResults = SharedListState.Results(persistentListOf())
        screen(state(part = ImportPart.GradeScales, list = noResults, query = "x")) {
            onNodeWithText("Nothing found").assertExists()
        }
        val official = OfficialListState(SharedPreviewData.officialScales)
        screen(state(part = ImportPart.GradeScales, list = noResults, query = "x", official = official)) {
            onNodeWithText("Nothing found").assertDoesNotExist()
        }
        screen(state(list = noResults)) { onNodeWithText("Nothing shared yet for this country").assertExists() }
    }

    @Test
    fun thePreviewOnAPhone_coversTheList_andOffersNoImportOrReportUnasked() = screen(
        state(preview = SharedPreviewState.Shown(entry.id, SharedPreviewData.rubric)),
    ) {
        onNodeWithText("Shared rubric · Dec 2026").assertExists()
        onNodeWithText("Germany · Berlin").assertExists()
        onNodeWithText("Shared by R. Klein").assertExists()
        onNodeWithText("Grade scale: German grades 1–6").assertExists()
        onNodeWithText("2 shared rubrics").assertDoesNotExist()
        onNodeWithText("Import", substring = true).assertDoesNotExist()
        onNodeWithContentDescription("Report").assertDoesNotExist()

        onNodeWithText("32 of 36 written").performClick()
        onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf(SharedImportCommand.OpenDescriptors, SharedImportCommand.Close), commands)
    }

    @Test
    fun aShownPreview_canBeReported_fromTheFlagOnAPhone_andTheButtonOnADesktop() {
        val reported = mutableListOf<ShareId>()
        val shown = state(preview = SharedPreviewState.Shown(entry.id, SharedPreviewData.rubric))

        screen(shown, onReport = { reported += it }) { onNodeWithContentDescription("Report").performClick() }
        screen(shown, layout = AdaptiveLayout.Desktop, onReport = { reported += it }) {
            onNodeWithText("Report").performClick()
        }

        assertEquals(listOf(entry.id, entry.id), reported)
    }

    @Test
    fun aPreviewWhichShowsNothing_canNotBeReported() {
        listOf(SharedPreviewState.Loading(entry.id), SharedPreviewState.Failed(entry.id, SharingError.Unreachable)).forEach {
            screen(state(preview = it), onReport = {}) { onNodeWithContentDescription("Report").assertDoesNotExist() }
        }
    }

    @Test
    fun theDescriptors_showEveryLevel_alsoTheUnwritten() = screen(
        state(preview = SharedPreviewState.Shown(entry.id, SharedPreviewData.rubric, showsDescriptors = true)),
    ) {
        onNodeWithText("Range").assertExists()
        onNodeWithText("Not written").assertExists()
    }

    @Test
    fun aWideWindow_showsListAndPreviewSideBySide_andMarksTheRow() = screen(
        state(preview = SharedPreviewState.Shown(entry.id, SharedPreviewData.rubric)),
        layout = AdaptiveLayout.Desktop,
    ) {
        onNodeWithText("2 shared rubrics").assertExists()
        onNodeWithText("Shared by R. Klein").assertExists()
        onNode(hasText(entry.name) and hasText("Spanish", substring = true)).assertIsSelected()
    }

    @Test
    fun aWideWindowWithoutAChoice_saysWhereThePreviewComes() = screen(state(), layout = AdaptiveLayout.Desktop) {
        onNodeWithText("Choose an item to see it here.").assertExists()
    }

    @Test
    fun aGoneItem_saysSo_andOffersNoRetry() = screen(
        state(preview = SharedPreviewState.Failed(entry.id, SharingError.NotFound)),
    ) {
        onNodeWithText("This item is no longer shared").assertExists()
        onNodeWithText(entry.name).assertExists()
        onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun aPreviewWhichCouldNotBeFetched_canBeRetried() = screen(
        state(preview = SharedPreviewState.Failed(entry.id, SharingError.Unreachable)),
    ) {
        onNodeWithText("Retry").performClick()

        assertEquals(listOf<SharedImportCommand>(SharedImportCommand.RetryPreview), commands)
    }

    @Test
    fun aListOfANewerApp_offersNoRetry() = screen(state(list = SharedListState.Failed(SharingError.NewerApp))) {
        onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun nothingFound_isNotClaimedWhileTheOfficialScalesAreNotKnown() = screen(
        state(
            part = ImportPart.GradeScales,
            list = SharedListState.Results(persistentListOf()),
            query = "x",
            official = OfficialListState(isLoading = true),
        ),
    ) {
        onNodeWithText("Nothing found").assertDoesNotExist()
    }

    @Test
    fun nothingFound_isNotClaimedWhenTheOfficialScalesCouldNotBeRead() = screen(
        state(
            part = ImportPart.GradeScales,
            list = SharedListState.Results(persistentListOf()),
            query = "x",
            official = OfficialListState(error = Res.string.import_grade_get_remote_grades_error),
        ),
    ) {
        onNodeWithText("Nothing found").assertDoesNotExist()
    }

    @Test
    fun theNoteAtTheEnd_isReachedByScrolling() = screen(state()) {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("No account needed."))
        onNodeWithText("No account needed.").assertExists()
    }
}

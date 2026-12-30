package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_grade_get_remote_grades_error
import de.felixlf.gradingscale2.entities.features.shared.ModerationLists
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
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SharedImportContentTest {
    private val commands = mutableListOf<SharedImportCommand>()
    private val openedOfficial = mutableListOf<OfficialScale>()
    private var openedLists = 0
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
        menu: SharedModerationMenu? = null,
        moderation: ModerationLists = ModerationLists(),
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = if (layout == AdaptiveLayout.Desktop) 1200 else 400, height = 1000) {
        setContent {
            AppTheme(darkTheme = false) {
                SharedImportContent(
                    state = state.copy(shared = state.shared.copy(moderation = moderation)),
                    layout = layout,
                    callbacks = SharedScreenCallbacks(
                        onCommand = { commands += it },
                        onOpenOfficial = { openedOfficial += it },
                        moderationMenu = menu,
                        onHiddenAndBlocked = { openedLists++ },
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
        state(preview = SharedPreviewData.shownRubric),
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

    /** The app's menu is a stand-in, which tells what it was opened for. */
    @Test
    fun aShownPreview_opensTheMenu_fromTheFlagOnAPhone_andTheButtonOnADesktop() {
        val opened = mutableListOf<ShareId>()
        val menu = SharedModerationMenu { shown, expanded, onDismiss ->
            if (expanded) {
                LaunchedEffect(Unit) { opened += shown.id }
                Text("Leave the menu", Modifier.clickable(onClick = onDismiss))
            }
        }
        val shown = state(preview = SharedPreviewData.shownRubric)

        screen(shown, menu = menu) {
            onNodeWithContentDescription("Report or block").performClick()
            onNodeWithText("Leave the menu").performClick()
            onNodeWithText("Leave the menu").assertDoesNotExist()
        }
        screen(shown, layout = AdaptiveLayout.Desktop, menu = menu) {
            onNodeWithText("Report or block").performClick()
            onNodeWithText("Leave the menu").assertExists()
        }

        assertEquals(listOf(entry.id, entry.id), opened)
    }

    @Test
    fun aPreviewWhichShowsNothing_hasNoMenu() {
        listOf(SharedPreviewState.Loading(entry.id), SharedPreviewState.Failed(entry.id, SharingError.Unreachable)).forEach {
            screen(state(preview = it), menu = { _, _, _ -> }) {
                onNodeWithContentDescription("Report or block").assertDoesNotExist()
            }
        }
    }

    @Test
    fun hiddenItemsAreCounted_overTheRest() {
        screen(state(list = SharedListState.Results(SharedPreviewData.rubricEntries, hiddenCount = 1))) {
            onNodeWithText("2 shared rubrics").assertExists()
            onNodeWithText("1 item is hidden.").assertExists()
        }
        screen(state(list = SharedListState.Results(SharedPreviewData.rubricEntries, hiddenCount = 3))) {
            onNodeWithText("3 items are hidden.").assertExists()
        }
        screen(state()) { onNodeWithText("hidden.", substring = true).assertDoesNotExist() }
    }

    /** "Nothing found" would be wrong: something is there, but hidden. */
    @Test
    fun whenEverythingIsHidden_onlyThatIsSaid() = listOf("", "x").forEach { query ->
        screen(state(list = SharedListState.Results(persistentListOf(), hiddenCount = 2), query = query)) {
            onNodeWithText("2 items are hidden.").assertExists()
            onNodeWithText("Nothing", substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun theLinkToTheList_countsWhatIsInIt() {
        screen(state(), moderation = SharedPreviewData.moderation) {
            onNodeWithText("Hidden and blocked (2)").performScrollTo().performClick()
        }
        screen(state()) { onNodeWithText("Hidden and blocked").performScrollTo().performClick() }

        assertEquals(2, openedLists)
    }

    @Test
    fun theDescriptors_showEveryLevel_alsoTheUnwritten() = screen(
        state(preview = SharedPreviewData.shownRubric.copy(showsDescriptors = true)),
    ) {
        onNodeWithText("Range").assertExists()
        onNodeWithText("Not written").assertExists()
    }

    @Test
    fun aWideWindow_showsListAndPreviewSideBySide_andMarksTheRow() = screen(
        state(preview = SharedPreviewData.shownRubric),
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

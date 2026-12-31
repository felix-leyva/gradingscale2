package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_grade_get_remote_grades_error
import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.entities.features.shared.ModerationLists
import de.felixlf.gradingscale2.entities.features.shared.OfficialScale
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.features.import.examples.ExamplePreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SharedImportContentTest {
    private val commands = mutableListOf<SharedImportCommand>()
    private val exampleCommands = mutableListOf<ExampleRubricsCommand>()
    private val examples = ExampleListState.Loaded(ExamplePreviewData.examples)
    private val noResults = SharedListState.Results(persistentListOf())
    private val openedOfficial = mutableListOf<OfficialScale>()
    private var openedLists = 0
    private val entry = SharedPreviewData.rubricEntries.first()

    private fun state(
        part: ImportPart = ImportPart.Rubrics,
        list: SharedListState = SharedListState.Results(SharedPreviewData.rubricEntries),
        preview: SharedPreviewState = SharedPreviewState.None,
        query: String = "",
        official: OfficialListState = OfficialListState(),
        examples: ExampleListState = ExampleListState.Empty,
        country: String? = "DE",
    ) = SharedScreenState(part, country, SharedImportUIState(query, list, preview), official, examples)

    private fun screen(
        state: SharedScreenState,
        layout: AdaptiveLayout = AdaptiveLayout.Phone,
        menu: SharedModerationMenu? = null,
        moderation: ModerationLists = ModerationLists(),
        fontScale: Float = 1f,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = if (layout == AdaptiveLayout.Desktop) 1200 else 400, height = 1000) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                AppTheme(darkTheme = false) {
                    SharedImportContent(
                        state = state.copy(shared = state.shared.copy(moderation = moderation)),
                        layout = layout,
                        callbacks = SharedScreenCallbacks(
                            onCommand = { commands += it },
                            onExampleCommand = { exampleCommands += it },
                            onOpenOfficial = { openedOfficial += it },
                            moderationMenu = menu,
                            onHiddenAndBlocked = { openedLists++ },
                        ),
                    )
                }
            }
        }
        block()
    }

    /** The entry is named with its size and month, and a tap opens it. */
    @Test
    fun aSharedRubric_isListedAndOpens() = screen(state()) {
        onNodeWithText("Shared by teachers").assertExists()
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
        onNodeWithText("Shared by teachers").assertDoesNotExist()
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
            onNodeWithText("Shared by teachers").assertExists()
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
        onNodeWithText("Shared by teachers").assertExists()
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

    private fun ComposeUiTest.topOf(text: String) = onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    @Test
    fun theExamplesComeFirst_andOpen() = listOf(AdaptiveLayout.Phone, AdaptiveLayout.Desktop).forEach { layout ->
        exampleCommands.clear()
        screen(state(examples = examples), layout = layout) {
            val tops = listOf(
                "Example rubrics",
                "Oral presentation",
                "Argumentative text",
                "Shared by teachers",
                entry.name,
            ).map { topOf(it) }
            assertEquals(tops.sorted(), tops)

            onNodeWithText("Argumentative text").performClick()

            assertEquals(listOf<ExampleRubricsCommand>(ExampleRubricsCommand.Open(ExamplePreviewData.examples[1])), exampleCommands)
            assertTrue(commands.isEmpty())
        }
    }

    @Test
    fun twoExamplesOfTheSameName_areBothThere() {
        val twins = persistentListOf(ExamplePreviewData.oralPresentation, ExamplePreviewData.oralPresentation)
        screen(state(examples = ExampleListState.Loaded(twins))) {
            onAllNodesWithText("Oral presentation").assertCountEquals(2)
        }
    }

    @Test
    fun theExamplesDoNotBelongToTheScales() = screen(
        state(part = ImportPart.GradeScales, list = SharedListState.Results(SharedPreviewData.scaleEntries), examples = examples),
    ) {
        onNodeWithText("Example rubrics").assertDoesNotExist()
        onNodeWithText("Oral presentation").assertDoesNotExist()
    }

    @Test
    fun withoutExamples_thereIsNoHeading() = screen(state()) {
        onNodeWithText("Example rubrics").assertDoesNotExist()
        onNodeWithText("Shared by teachers").assertExists()
    }

    @Test
    fun failedExamples_areRetriedAlone_withTheSharedRubricsStillThere() = screen(state(examples = ExampleListState.Failed)) {
        onNodeWithText("Example rubrics").assertExists()
        onNodeWithText(EXAMPLES_FAILED).assertExists()
        onNodeWithText(entry.name).assertExists()

        onNodeWithText("Retry").performClick()

        assertEquals(listOf<ExampleRubricsCommand>(ExampleRubricsCommand.Retry), exampleCommands)
        assertTrue(commands.isEmpty())
    }

    @Test
    fun loadingExamples_showUnderTheirHeading_withTheSharedRubricsStillThere() = screen(state(examples = ExampleListState.Loading)) {
        onNodeWithText("Example rubrics").assertExists()
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertExists()
        onNodeWithText(entry.name).assertExists()
    }

    /** The examples belong to no country. */
    @Test
    fun theExamplesShow_alsoWhereNothingIsShared_orNoCountryIsChosen_orOffline() = listOf(
        state(list = noResults, examples = examples) to "Nothing shared yet for this country",
        state(list = SharedListState.NoCountry, examples = examples, country = null) to "Choose a country to see",
        state(list = SharedListState.Failed(SharingError.Unreachable), examples = examples) to "Could not reach the server",
    ).forEach { (state, message) ->
        screen(state) {
            onNodeWithText("Oral presentation").assertExists()
            onNodeWithText(message, substring = true).assertExists()
        }
    }

    @Test
    fun nothingFound_isOnlyClaimedWhenTheExamplesHaveNothingEither() {
        listOf(examples, ExampleListState.Loading, ExampleListState.Failed).forEach {
            screen(state(list = noResults, query = "x", examples = it)) {
                onNodeWithText("Nothing found").assertDoesNotExist()
            }
        }
        // The official scales are not in this part, so they do not count.
        val official = OfficialListState(SharedPreviewData.officialScales)
        screen(state(list = noResults, query = "x", official = official)) { onNodeWithText("Nothing found").assertExists() }
        screen(state(part = ImportPart.GradeScales, list = noResults, query = "x", examples = examples)) {
            onNodeWithText("Nothing found").assertExists()
        }
    }

    @Test
    fun withTheLargestText_theSharedRubricsAreReachedBelowTheExamples() = screen(state(examples = examples), fontScale = 2f) {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(entry.name))
        onNodeWithText(entry.name).performClick()

        assertEquals(listOf<SharedImportCommand>(SharedImportCommand.Open(entry.id)), commands)
    }

    private companion object {
        const val EXAMPLES_FAILED = "The example rubrics could not be loaded."
    }
}

package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.shared.OwnCopy
import de.felixlf.gradingscale2.entities.features.shared.SharedCopyState
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.features.import.examples.ExamplePreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout

@Composable
private fun ContentPreview(state: SharedScreenState, darkTheme: Boolean, layout: AdaptiveLayout = AdaptiveLayout.Phone) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SharedImportContent(state = state, layout = layout, callbacks = SharedScreenCallbacks(moderationMenu = { _, _, _ -> }))
        }
    }

private val scalesState = SharedScreenState(
    part = ImportPart.GradeScales,
    country = "DE",
    shared = SharedImportUIState(list = SharedListState.Results(SharedPreviewData.scaleEntries)),
    official = OfficialListState(SharedPreviewData.officialScales),
)

private val rubricState = SharedScreenState(
    part = ImportPart.Rubrics,
    country = "DE",
    shared = SharedImportUIState(
        query = "oral",
        list = SharedListState.Results(SharedPreviewData.rubricEntries),
        preview = SharedPreviewData.shownRubric.copy(
            copy = SharedCopyState(reusesScale = true),
        ),
    ),
    examples = ExampleListState.Loaded(ExamplePreviewData.examples),
)

private val rubricListState = rubricState.copy(
    shared = SharedImportUIState(list = SharedListState.Results(SharedPreviewData.rubricEntries)),
)

private val ownedState = rubricState.copy(
    shared = rubricState.shared.copy(
        preview = SharedPreviewData.shownRubric.copy(
            copy = SharedCopyState(own = OwnCopy("r", 1_797_000_000_000)),
        ),
    ),
)

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun SharedImportScalesPreview() = ContentPreview(scalesState, darkTheme = false)

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun SharedImportRubricsPreview() = ContentPreview(rubricListState, darkTheme = false)

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun SharedImportExamplesFailedPreview() =
    ContentPreview(rubricListState.copy(examples = ExampleListState.Failed), darkTheme = true)

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun SharedImportRubricPreviewPreview() = ContentPreview(rubricState, darkTheme = true)

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun SharedImportOwnedPreview() = ContentPreview(ownedState, darkTheme = false)

@Preview(widthDp = 1200, heightDp = 800)
@Composable
private fun SharedImportDesktopPreview() = ContentPreview(rubricState, darkTheme = false, layout = AdaptiveLayout.Desktop)

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun SharedImportOfflinePreview() = ContentPreview(
    state = SharedScreenState(
        part = ImportPart.Rubrics,
        country = "DE",
        shared = SharedImportUIState(list = SharedListState.Failed(SharingError.Unreachable)),
    ),
    darkTheme = false,
)

package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.example_rubrics_empty
import de.felixlf.gradingscale2.core.ui.resources.example_rubrics_failed
import de.felixlf.gradingscale2.core.ui.resources.example_rubrics_title
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.LocalHazeState
import de.felixlf.gradingscale2.uicomponents.LoadingContent
import de.felixlf.gradingscale2.uicomponents.PrivacyPolicyLink
import dev.chrisbanes.haze.hazeSource
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ExampleRubricsContent(list: ExampleListState, onCommand: (ExampleRubricsCommand) -> Unit, modifier: Modifier = Modifier) {
    val onRetry = { onCommand(ExampleRubricsCommand.Retry) }
    Column(
        modifier = modifier.hazeSource(LocalHazeState.current).fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (list) {
                ExampleListState.Loading -> LoadingContent()

                ExampleListState.Empty -> ExampleRubricsMessage(stringResource(Res.string.example_rubrics_empty), onRetry)

                ExampleListState.Failed -> ExampleRubricsMessage(stringResource(Res.string.example_rubrics_failed), onRetry)

                is ExampleListState.Loaded -> ExampleList(
                    examples = list.examples,
                    onOpen = { onCommand(ExampleRubricsCommand.Open(it)) },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
        // Outside the states above: the policy must be readable while the examples load or fail too.
        PrivacyPolicyLink()
    }
}

@Composable
private fun ExampleList(examples: ImmutableList<ExampleRubric>, onOpen: (ExampleRubric) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.widthIn(max = 760.dp).fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = stringResource(Res.string.example_rubrics_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(examples) { example -> ExampleRubricRow(example, onClick = { onOpen(example) }) }
    }
}

@Composable
private fun ExampleRubricsContentPreview(list: ExampleListState, darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface { ExampleRubricsContent(list, onCommand = {}) }
}

@Preview(widthDp = 390, heightDp = 700)
@Composable
private fun ExampleRubricsContentLoadedPreview() =
    ExampleRubricsContentPreview(ExampleListState.Loaded(ExamplePreviewData.examples), darkTheme = false)

@Preview(widthDp = 320, heightDp = 700, fontScale = 2f)
@Composable
private fun ExampleRubricsContentHugePreview() =
    ExampleRubricsContentPreview(ExampleListState.Loaded(ExamplePreviewData.examples), darkTheme = true)

@Preview(widthDp = 390, heightDp = 500)
@Composable
private fun ExampleRubricsContentEmptyPreview() = ExampleRubricsContentPreview(ExampleListState.Empty, darkTheme = false)

@Preview(widthDp = 390, heightDp = 500)
@Composable
private fun ExampleRubricsContentFailedPreview() = ExampleRubricsContentPreview(ExampleListState.Failed, darkTheme = true)

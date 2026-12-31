package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.example_rubrics_failed
import de.felixlf.gradingscale2.core.ui.resources.example_rubrics_title
import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.features.import.examples.ExampleRubricRow
import org.jetbrains.compose.resources.stringResource

/** Nothing at all when there is none for the search, so that no empty heading is left. The country does not matter to them. */
internal fun LazyListScope.exampleSection(state: ExampleListState, callbacks: SharedScreenCallbacks) {
    if (state == ExampleListState.Empty) return
    item(key = "examples") { SharedSectionTitle(stringResource(Res.string.example_rubrics_title)) }
    when (state) {
        ExampleListState.Empty -> Unit

        ExampleListState.Loading -> item(key = "examples-loading") {
            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }

        ExampleListState.Failed -> item(key = "examples-error") {
            SharedMessage(
                text = stringResource(Res.string.example_rubrics_failed),
                onRetry = { callbacks.onExampleCommand(ExampleRubricsCommand.Retry) },
            )
        }

        // By place: two examples may have the same name.
        is ExampleListState.Loaded -> itemsIndexed(state.examples, key = { index, _ -> "example-$index" }) { _, example ->
            ExampleRubricRow(example, onClick = { callbacks.onExampleCommand(ExampleRubricsCommand.Open(example)) })
        }
    }
}

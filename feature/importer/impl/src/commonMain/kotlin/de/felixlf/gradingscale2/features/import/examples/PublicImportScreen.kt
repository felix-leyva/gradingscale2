package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.example_part_group
import de.felixlf.gradingscale2.core.ui.resources.example_part_rubrics
import de.felixlf.gradingscale2.core.ui.resources.example_part_scales
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSegmentedButtonRow
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowHeight
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

private val LOW_WINDOW_HEIGHT = 480.dp

/** Import without sharing: what the app itself offers, one slot for each part. Only the slot in view is composed, so only it loads. */
@Composable
internal fun PublicImportScreen(
    part: ImportPart,
    onSelectPart: (ImportPart) -> Unit,
    gradeScales: @Composable () -> Unit,
    rubrics: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        PartSelector(part, onSelectPart)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (part) {
                ImportPart.GradeScales -> gradeScales()
                ImportPart.Rubrics -> rubrics()
            }
        }
    }
}

@Composable
private fun PartSelector(part: ImportPart, onSelectPart: (ImportPart) -> Unit) {
    val scales = stringResource(Res.string.example_part_scales)
    val rubrics = stringResource(Res.string.example_part_rubrics)
    // On a phone on its side every line above the list costs a row of it.
    val padding = if (currentWindowHeight() < LOW_WINDOW_HEIGHT) {
        PaddingValues(horizontal = 16.dp)
    } else {
        PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp)
    }
    AppSegmentedButtonRow(
        labels = remember(scales, rubrics) { persistentListOf(scales, rubrics) },
        selectedIndex = part.ordinal,
        onSelect = { onSelectPart(ImportPart.entries[it]) },
        groupLabel = stringResource(Res.string.example_part_group),
        modifier = Modifier.widthIn(max = 760.dp).padding(padding),
    )
}

@Composable
private fun PublicImportScreenPreview(part: ImportPart, darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        PublicImportScreen(
            part = part,
            onSelectPart = {},
            gradeScales = { Text("Grade scales", Modifier.padding(16.dp)) },
            rubrics = { Text("Rubrics", Modifier.padding(16.dp)) },
        )
    }
}

@Preview(widthDp = 390, heightDp = 300)
@Composable
private fun PublicImportScreenScalesPreview() = PublicImportScreenPreview(ImportPart.GradeScales, darkTheme = false)

@Preview(widthDp = 390, heightDp = 300)
@Composable
private fun PublicImportScreenRubricsPreview() = PublicImportScreenPreview(ImportPart.Rubrics, darkTheme = true)

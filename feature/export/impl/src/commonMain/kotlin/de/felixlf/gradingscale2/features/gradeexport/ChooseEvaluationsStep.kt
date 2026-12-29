package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_cancel
import de.felixlf.gradingscale2.core.ui.resources.export_class_choose
import de.felixlf.gradingscale2.core.ui.resources.export_class_continue
import de.felixlf.gradingscale2.core.ui.resources.export_class_deselect_all
import de.felixlf.gradingscale2.core.ui.resources.export_class_select_all
import de.felixlf.gradingscale2.core.ui.resources.export_class_selected
import de.felixlf.gradingscale2.core.ui.resources.export_grades_title
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportCommand
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.currentWindowHeight
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/** From here the title would leave no room for the list, so it scrolls with it. */
private const val LARGE_FONT_SCALE = 1.3f
private val LowWindowHeight = 480.dp

/** First step: which evaluations become columns. */
@Composable
internal fun ChooseEvaluationsStep(
    uiState: ClassExportUIState,
    layout: AdaptiveLayout,
    modifier: Modifier = Modifier,
    onCommand: (ClassExportCommand) -> Unit = {},
    onCancel: () -> Unit = {},
) {
    val isHeaderFixed = LocalDensity.current.fontScale < LARGE_FONT_SCALE && currentWindowHeight() >= LowWindowHeight
    val header: @Composable () -> Unit = { ChoiceHeader(uiState = uiState, onCommand = onCommand) }
    Column(modifier = modifier.fillMaxWidth().padding(exportContentPadding(layout)), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (isHeaderFixed) header()
        LazyColumn(modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
            if (!isHeaderFixed) item(key = "header", contentType = "header") { header() }
            items(items = uiState.evaluations, key = { it.evaluationId }, contentType = { "evaluation" }) { item ->
                ClassExportRow(item = item, onToggle = { onCommand(ClassExportCommand.Toggle(item.evaluationId)) })
            }
        }
        ChoiceFooter(
            layout = layout,
            canContinue = uiState.canContinue,
            onContinue = { onCommand(ClassExportCommand.Continue) },
            onCancel = onCancel,
        )
    }
}

@Composable
private fun ChoiceHeader(uiState: ClassExportUIState, onCommand: (ClassExportCommand) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExportWindowTitle(
            title = stringResource(Res.string.export_grades_title),
            subtitle = if (uiState.isLoading) "" else stringResource(Res.string.export_class_choose, nameOrMissing(uiState.className)),
        )
        FlowRow(modifier = Modifier.fillMaxWidth(), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.export_class_selected, uiState.selectedCount, uiState.evaluations.size),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            SelectButton(stringResource(Res.string.export_class_select_all)) { onCommand(ClassExportCommand.SelectAll) }
            SelectButton(stringResource(Res.string.export_class_deselect_all)) { onCommand(ClassExportCommand.DeselectAll) }
        }
        HorizontalDivider()
    }
}

@Composable
private fun SelectButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(text) }
}

@Composable
private fun ChoiceFooter(layout: AdaptiveLayout, canContinue: Boolean, onContinue: () -> Unit, onCancel: () -> Unit) {
    val button: @Composable (Modifier) -> Unit = { modifier ->
        Button(onClick = onContinue, enabled = canContinue, modifier = modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.export_class_continue))
        }
    }
    when (layout) {
        AdaptiveLayout.Phone -> button(Modifier.fillMaxWidth())
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) { Text(stringResource(Res.string.export_cancel)) }
            button(Modifier)
        }
    }
}

@Composable
private fun ChooseEvaluationsStepPreview(darkTheme: Boolean, layout: AdaptiveLayout) = AppTheme(darkTheme = darkTheme) {
    Surface { ChooseEvaluationsStep(uiState = GradeExportPreviewData.chooseEvaluations, layout = layout) }
}

@Preview(widthDp = 390, heightDp = 700)
@Composable
private fun ChooseEvaluationsStepPhonePreview() = ChooseEvaluationsStepPreview(darkTheme = false, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 320, heightDp = 700, fontScale = 2f)
@Composable
private fun ChooseEvaluationsStepHugeFontPreview() = ChooseEvaluationsStepPreview(darkTheme = false, layout = AdaptiveLayout.Phone)

@Preview(widthDp = 560, heightDp = 650)
@Composable
private fun ChooseEvaluationsStepDesktopDarkPreview() = ChooseEvaluationsStepPreview(darkTheme = true, layout = AdaptiveLayout.Desktop)

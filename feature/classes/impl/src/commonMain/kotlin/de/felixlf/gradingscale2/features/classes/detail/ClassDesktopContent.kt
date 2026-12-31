package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_class_missing
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop class body (boards 61/69): the coloured title, which stays, then the header, the members table (2 parts)
 * beside the Evaluations card (1 part, min 260 dp). A FlowRow puts them side by side in a wide pane (1280 dp window)
 * and stacks them at 840 dp, where the pane is ≈ 450 dp. Stateless: rendered inside ClassPane, or full width on a
 * ClassRoute at desktop width, which has an [onBack].
 */
@Composable
internal fun ClassDesktopContent(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    onExportGrades: () -> Unit,
    onCopyToNewClass: () -> Unit,
    onOpenStudent: (studentId: String) -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        EditingClassTopBar(uiState = uiState, layout = AdaptiveLayout.Desktop, onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (onBack == null) Modifier else Modifier.belowEditingTopBar())
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            when {
                uiState.isLoading -> Unit
                uiState.isMissing -> Text(
                    text = stringResource(Res.string.classes_class_missing),
                    style = MaterialTheme.typography.bodyLarge,
                )
                else -> {
                    ClassDesktopHeader(
                        uiState = uiState,
                        onCommand = onCommand,
                        onExportGrades = onExportGrades,
                        onCopyToNewClass = onCopyToNewClass,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        MembersTable(
                            uiState = uiState,
                            onCommand = onCommand,
                            onOpenStudent = onOpenStudent,
                            modifier = Modifier.widthIn(min = 420.dp).weight(3f),
                        )
                        EvaluationsCard(
                            uiState = uiState,
                            onOpenEvaluation = onOpenEvaluation,
                            modifier = Modifier.widthIn(min = 260.dp).weight(2f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassDesktopContentPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ClassDesktopContent(
            uiState = uiState,
            onCommand = {},
            onExportGrades = {},
            onCopyToNewClass = {},
            onOpenStudent = {},
            onOpenEvaluation = {},
        )
    }
}

@Preview(widthDp = 1020, heightDp = 740)
@Composable
private fun ClassDesktopContentLightPreview() = ClassDesktopContentPreview(darkTheme = false, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 1020, heightDp = 740)
@Composable
private fun ClassDesktopContentDarkPreview() = ClassDesktopContentPreview(darkTheme = true, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 580, heightDp = 1000)
@Composable
private fun ClassDesktopContentNarrowPreview() = ClassDesktopContentPreview(darkTheme = false, uiState = ClassesPreviewData.unusedClass)

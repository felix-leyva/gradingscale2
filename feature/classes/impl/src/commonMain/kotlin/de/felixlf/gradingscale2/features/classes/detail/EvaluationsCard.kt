package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluations_heading
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluations_none
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluations_note_unused
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluations_note_unused_desktop
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluations_note_used
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.SectionHeading
import de.felixlf.gradingscale2.features.classes.components.SegmentPosition
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.features.classes.components.outerSegment
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The phone Evaluations card (board 52) as lazy items, drawn per slice like the Students card. */
internal fun LazyListScope.evaluationsCardItems(uiState: ClassUIState, onOpenEvaluation: (evaluationId: String) -> Unit) {
    item(key = "evaluations-header", contentType = "section-header") {
        SectionHeading(
            title = stringResource(Res.string.classes_evaluations_heading),
            count = evaluationCount(uiState),
            position = SegmentPosition.Top,
        )
    }
    items(uiState.evaluations, key = { "evaluation-" + it.evaluationId }, contentType = { "evaluation" }) { item ->
        EvaluationRow(
            item = item,
            onOpen = { onOpenEvaluation(item.evaluationId) },
            modifier = Modifier.outerSegment(SegmentPosition.Middle).padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        )
    }
    item(key = "evaluations-note", contentType = "note") {
        EvaluationsNote(
            uiState = uiState,
            isDesktop = false,
            modifier = Modifier.fillMaxWidth().outerSegment(SegmentPosition.Bottom).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        )
    }
}

/** The desktop Evaluations card (board 61): the same content in one bordered Column beside the members table. */
@Composable
internal fun EvaluationsCard(uiState: ClassUIState, onOpenEvaluation: (evaluationId: String) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = stringResource(Res.string.classes_evaluations_heading),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.alignByBaseline().semantics { heading() },
            )
            Text(
                text = evaluationCount(uiState),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
        uiState.evaluations.forEach { item -> EvaluationRow(item = item, onOpen = { onOpenEvaluation(item.evaluationId) }) }
        EvaluationsNote(uiState = uiState, isDesktop = true, modifier = Modifier.padding(horizontal = 8.dp))
    }
}

@Composable
private fun evaluationCount(uiState: ClassUIState): String =
    if (uiState.isUsed) uiState.evaluationCount.toString() else stringResource(Res.string.classes_evaluations_none)

@Composable
private fun EvaluationsNote(uiState: ClassUIState, isDesktop: Boolean, modifier: Modifier = Modifier) {
    val text = when {
        uiState.isUsed -> stringResource(Res.string.classes_evaluations_note_used, nameOrMissing(uiState.name))
        isDesktop -> stringResource(Res.string.classes_evaluations_note_unused_desktop)
        else -> stringResource(Res.string.classes_evaluations_note_unused)
    }
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
private fun EvaluationsCardPhonePreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        LazyColumn(modifier = Modifier.padding(16.dp)) { evaluationsCardItems(uiState = uiState, onOpenEvaluation = {}) }
    }
}

@Preview(widthDp = 360, heightDp = 360)
@Composable
private fun EvaluationsCardPhoneLightPreview() = EvaluationsCardPhonePreview(darkTheme = false, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 360, heightDp = 200)
@Composable
private fun EvaluationsCardPhoneUnusedDarkPreview() = EvaluationsCardPhonePreview(
    darkTheme = true,
    uiState = ClassesPreviewData.unusedClass,
)

@Preview(widthDp = 460)
@Composable
private fun EvaluationsCardDesktopPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        EvaluationsCard(uiState = ClassesPreviewData.classNineB, onOpenEvaluation = {}, modifier = Modifier.padding(16.dp))
    }
}

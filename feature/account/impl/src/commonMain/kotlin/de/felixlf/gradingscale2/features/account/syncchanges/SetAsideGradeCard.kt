package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_unknown_criterion
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SetAsideValue
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** More of a long descriptor would push the next pupil off the screen. */
private const val DETAIL_LINES = 4

/** The words keep this much, times the text size, beside the level; else the level goes below them. */
private val WORDS_MIN_WIDTH = 140.dp

/** One grade: the pupil, the criterion with the text of the level, and the level. A screen reader reads it as one. */
@Composable
internal fun SetAsideGradeCard(
    grade: SetAsideGrade,
    namesEvaluation: Boolean,
    modifier: Modifier = Modifier,
) {
    val wordsMinWidth = WORDS_MIN_WIDTH * LocalDensity.current.fontScale
    OutlinedCard(modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            SetAsideGradeWords(grade, namesEvaluation, Modifier.weight(1f).widthIn(min = wordsMinWidth))
            SetAsideValueText(SetAsideValue.of(grade))
        }
    }
}

@Composable
private fun SetAsideGradeWords(grade: SetAsideGrade, namesEvaluation: Boolean, modifier: Modifier) {
    val criterion = grade.criterionName?.takeUnless(String::isBlank) ?: stringResource(Res.string.sync_set_aside_unknown_criterion)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = grade.studentName, style = MaterialTheme.typography.titleMedium)
        if (namesEvaluation) Detail(grade.evaluationName)
        Detail(criterion)
        // Its own lines: behind a long criterion name it would be cut off.
        grade.levelText?.takeUnless(String::isBlank)?.let { Detail(it) }
    }
}

@Composable
private fun Detail(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = DETAIL_LINES,
        overflow = TextOverflow.Ellipsis,
    )
}

@Preview(widthDp = 390)
@Composable
private fun SetAsideGradeCardPreview() = AppTheme(darkTheme = false) {
    Surface { SetAsideGradeCard(previewSetAside(id = 1, isSeen = false).grades.first(), namesEvaluation = false) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SetAsideGradeCardEvaluationPreview() = AppTheme(darkTheme = true) {
    Surface { SetAsideGradeCard(previewSetAside(id = 1, isSeen = false).grades.last(), namesEvaluation = true) }
}

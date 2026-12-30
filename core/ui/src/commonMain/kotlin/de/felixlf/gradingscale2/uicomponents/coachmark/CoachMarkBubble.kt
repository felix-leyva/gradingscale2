package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_quick_adjust
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_total_points
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_done
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_next
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_progress
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_skip
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import org.jetbrains.compose.resources.stringResource

/**
 * The sentence and the buttons of one mark; [step] counts from 0. Large fonts wrap the buttons and scroll the sentence, so
 * the way out always stays visible. The last mark has nothing left to skip.
 */
@Composable
internal fun CoachMarkBubble(
    text: String,
    step: Int,
    stepCount: Int,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).screenReaderTitle(),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.coach_mark_progress, step + 1, stepCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CoachMarkButtons(isLast = step == stepCount - 1, onNext = onNext, onClose = onClose)
            }
        }
    }
}

@Composable
private fun CoachMarkButtons(isLast: Boolean, onNext: () -> Unit, onClose: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        if (!isLast) {
            TextButton(onClick = onClose) { Text(stringResource(Res.string.coach_mark_skip)) }
        }
        Button(onClick = onNext) {
            Text(stringResource(if (isLast) Res.string.coach_mark_done else Res.string.coach_mark_next))
        }
    }
}

@Preview(widthDp = 320)
@Composable
private fun CoachMarkBubblePreview() = AppTheme(darkTheme = false) {
    CoachMarkBubble(
        text = stringResource(Res.string.coach_mark_calculator_total_points),
        step = 0,
        stepCount = 3,
        onNext = {},
        onClose = {},
        modifier = Modifier.padding(16.dp),
    )
}

@Preview(widthDp = 320)
@Composable
private fun CoachMarkBubbleLastDarkPreview() = AppTheme(darkTheme = true) {
    CoachMarkBubble(
        text = stringResource(Res.string.coach_mark_calculator_quick_adjust),
        step = 2,
        stepCount = 3,
        onNext = {},
        onClose = {},
        modifier = Modifier.padding(16.dp),
    )
}

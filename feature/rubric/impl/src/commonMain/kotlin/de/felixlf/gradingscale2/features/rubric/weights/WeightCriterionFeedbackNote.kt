package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_error_exceeds_locked_max
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_error_exceeds_max_hundred
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_error_whole_number_range
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_only_unlocked
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_reverted_notice
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightFieldFeedback
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Renders inline error, revert notice, or sole-unlocked safeguard explanation below a weight row. Plain texts on
 * purpose: the always-composed note slot of [WeightCriterionRow] is the live region, because a live region on a node
 * that appears and disappears with the text is not reliably announced (spec §11, AC-5).
 */
@Composable
internal fun WeightCriterionFeedbackNote(
    feedback: WeightFieldFeedback?,
    showSoleUnlockedNote: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme

    when (feedback) {
        is WeightFieldFeedback.ImmediateError -> {
            Text(
                text = weightFieldErrorText(feedback.reason),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.error,
                modifier = modifier,
            )
        }

        is WeightFieldFeedback.Reverted -> {
            val reasonText = weightFieldErrorText(feedback.reason)
            Text(
                text = stringResource(Res.string.rubric_weights_reverted_notice, feedback.previousPercent, reasonText),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                modifier = modifier,
            )
        }

        null -> if (showSoleUnlockedNote) {
            Text(
                text = stringResource(Res.string.rubric_weights_only_unlocked),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                modifier = modifier,
            )
        }
    }
}

/** The reason line of a weight field, shared by the field's error semantics and the note below the row. */
@Composable
internal fun weightFieldErrorText(reason: WeightFieldFeedback.InvalidReason): String = when (reason) {
    is WeightFieldFeedback.InvalidReason.ExceedsLockedMax -> stringResource(
        Res.string.rubric_weights_error_exceeds_locked_max,
        reason.maxAllowed,
        reason.lockedPercent,
    )

    WeightFieldFeedback.InvalidReason.ExceedsMaxHundred -> stringResource(
        Res.string.rubric_weights_error_exceeds_max_hundred,
    )

    is WeightFieldFeedback.InvalidReason.NotWholeNumberInRange -> stringResource(
        Res.string.rubric_weights_error_whole_number_range,
        reason.maxAllowed,
    )
}

@Preview
@Composable
private fun WeightCriterionFeedbackNoteLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeightCriterionFeedbackNote(
                feedback = WeightFieldFeedback.ImmediateError(
                    WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25),
                ),
                showSoleUnlockedNote = false,
            )
            WeightCriterionFeedbackNote(
                feedback = WeightFieldFeedback.ImmediateError(
                    WeightFieldFeedback.InvalidReason.ExceedsMaxHundred,
                ),
                showSoleUnlockedNote = false,
            )
            WeightCriterionFeedbackNote(
                feedback = WeightFieldFeedback.Reverted(
                    previousPercent = 50,
                    reason = WeightFieldFeedback.InvalidReason.NotWholeNumberInRange(75),
                ),
                showSoleUnlockedNote = false,
            )
            WeightCriterionFeedbackNote(feedback = null, showSoleUnlockedNote = true)
        }
    }
}

@Preview
@Composable
private fun WeightCriterionFeedbackNoteDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeightCriterionFeedbackNote(
                feedback = WeightFieldFeedback.Reverted(
                    previousPercent = 50,
                    reason = WeightFieldFeedback.InvalidReason.ExceedsLockedMax(75, 25),
                ),
                showSoleUnlockedNote = false,
            )
        }
    }
}

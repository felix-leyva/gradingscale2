package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_share_caption
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** "Inner ring: main criteria · Outer ring: their sub-criteria" between pie and legend (review and aside). */
@Composable
internal fun WizardShareCaption(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.rubric_wizard_review_share_caption),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Preview
@Composable
private fun WizardShareCaptionPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.background) { WizardShareCaption() }
}

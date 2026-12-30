package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.moderation_block_body_rubric
import de.felixlf.gradingscale2.core.ui.resources.moderation_block_body_scale
import de.felixlf.gradingscale2.core.ui.resources.moderation_block_confirm
import de.felixlf.gradingscale2.core.ui.resources.moderation_block_report_hint
import de.felixlf.gradingscale2.core.ui.resources.moderation_block_title
import de.felixlf.gradingscale2.core.ui.resources.share_cancel
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import org.jetbrains.compose.resources.stringResource

/**
 * The question before a block (#298, screens 05 and 15). It promises no more than a code can keep: the same account or
 * installation, not the same person.
 */
@Composable
internal fun BlockQuestionContent(type: SharedType, layout: AdaptiveLayout, onBlock: () -> Unit = {}, onDismiss: () -> Unit = {}) {
    ShareColumn(title = stringResource(Res.string.moderation_block_title), titleModifier = Modifier.screenReaderTitle()) {
        val body = when (type) {
            SharedType.Rubrics -> Res.string.moderation_block_body_rubric
            SharedType.GradeScales -> Res.string.moderation_block_body_scale
        }
        Text(text = stringResource(body), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(Res.string.moderation_block_report_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        WindowButtons(layout = layout, dismissText = stringResource(Res.string.share_cancel), onDismiss = onDismiss) { modifier ->
            Button(onClick = onBlock, modifier = modifier) { Text(stringResource(Res.string.moderation_block_confirm)) }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun BlockQuestionPhonePreview() = AppTheme(darkTheme = false) {
    Surface { BlockQuestionContent(SharedType.Rubrics, AdaptiveLayout.Phone) }
}

@Preview(widthDp = 440)
@Composable
private fun BlockQuestionDesktopPreview() = AppTheme(darkTheme = true) {
    Surface { BlockQuestionContent(SharedType.GradeScales, AdaptiveLayout.Desktop) }
}

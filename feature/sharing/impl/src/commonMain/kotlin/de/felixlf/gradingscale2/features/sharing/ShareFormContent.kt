package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_note
import de.felixlf.gradingscale2.core.ui.resources.share_scale_goes_along
import de.felixlf.gradingscale2.core.ui.resources.share_title
import de.felixlf.gradingscale2.entities.features.sharing.ShareCommand
import de.felixlf.gradingscale2.entities.features.sharing.ShareNotice
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import de.felixlf.gradingscale2.uicomponents.sharing.SharingContactLine
import org.jetbrains.compose.resources.stringResource

/** The form of v2 22 to 24: what goes public, who is sharing, and what went wrong. */
@Composable
internal fun ShareFormContent(
    form: ShareUIState.Form,
    layout: AdaptiveLayout,
    onCommand: (ShareCommand) -> Unit = {},
    onSignIn: (() -> Unit)? = null,
    onCancel: () -> Unit = {},
    onMySharedItems: () -> Unit = {},
    onReadRules: () -> Unit = {},
) {
    // TalkBack reads it when the form appears, also where the sharing rules stood before it (#294).
    ShareColumn(title = stringResource(Res.string.share_title, form.itemName), titleModifier = Modifier.screenReaderTitle()) {
        ShareCard(icon = Icons.Outlined.IosShare, text = stringResource(Res.string.share_note))
        // A rubric takes its scale along, and with it a name the teacher cannot change in this form.
        form.scaleName?.let {
            Text(
                text = stringResource(Res.string.share_scale_goes_along, it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ShareFields(form = form, onCommand = onCommand)
        ShareNoticeCard(notice = form.notice, onSignIn = onSignIn)
        unreachableErrorOf(form.error)?.let {
            ShareCard(
                icon = Icons.Outlined.CloudOff,
                text = it,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        formErrorOf(form.error, form.isRubric)?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        SharingRulesLine(onReadRules = onReadRules)
        ShareButtons(
            layout = layout,
            canSubmit = form.canSubmit,
            isSending = form.isSending,
            onSubmit = { onCommand(ShareCommand.Submit) },
            onCancel = onCancel,
        )
        MySharedItemsButton(onClick = onMySharedItems)
        SharingContactLine()
    }
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun ShareFormNotSignedInPreview() = AppTheme(darkTheme = false) {
    Surface {
        ShareFormContent(
            form = SharePreviewData.rubricForm(notice = ShareNotice.SignedOut),
            layout = AdaptiveLayout.Phone,
            onSignIn = {},
        )
    }
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun ShareFormOfflineDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        ShareFormContent(
            form = SharePreviewData.rubricForm(error = SharingError.Unreachable),
            layout = AdaptiveLayout.Phone,
        )
    }
}

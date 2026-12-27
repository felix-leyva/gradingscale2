package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_expired
import de.felixlf.gradingscale2.core.ui.resources.share_expired_title
import de.felixlf.gradingscale2.core.ui.resources.share_sign_in
import de.felixlf.gradingscale2.core.ui.resources.share_signed_out
import de.felixlf.gradingscale2.core.ui.resources.share_signed_out_title
import de.felixlf.gradingscale2.core.ui.resources.share_unconfirmed
import de.felixlf.gradingscale2.core.ui.resources.share_unconfirmed_title
import de.felixlf.gradingscale2.entities.features.sharing.ShareNotice
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Who is sharing and what follows from it; nothing for a confirmed account. */
@Composable
internal fun ShareNoticeCard(notice: ShareNotice, onSignIn: (() -> Unit)? = null) {
    val (title, text) = when (notice) {
        ShareNotice.None -> return
        ShareNotice.SignedOut -> Res.string.share_signed_out_title to Res.string.share_signed_out
        ShareNotice.Unconfirmed -> Res.string.share_unconfirmed_title to Res.string.share_unconfirmed
        ShareNotice.SignInExpired -> Res.string.share_expired_title to Res.string.share_expired
    }
    ShareCard(
        icon = Icons.Outlined.Key,
        title = stringResource(title),
        text = stringResource(text),
        actionText = stringResource(Res.string.share_sign_in).takeIf { onSignIn != null && notice != ShareNotice.Unconfirmed },
        onAction = { onSignIn?.invoke() },
    )
}

@Preview(widthDp = 390)
@Composable
private fun ShareNoticeCardPreview() = AppTheme(darkTheme = false) {
    Surface { ShareNoticeCard(notice = ShareNotice.Unconfirmed) }
}

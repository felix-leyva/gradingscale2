package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_done
import de.felixlf.gradingscale2.core.ui.resources.share_done_review_hint
import de.felixlf.gradingscale2.core.ui.resources.share_done_review_rubric
import de.felixlf.gradingscale2.core.ui.resources.share_done_review_scale
import de.felixlf.gradingscale2.core.ui.resources.share_done_review_title
import de.felixlf.gradingscale2.core.ui.resources.share_done_rubric
import de.felixlf.gradingscale2.core.ui.resources.share_done_scale
import de.felixlf.gradingscale2.core.ui.resources.share_done_title
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.country.Countries
import de.felixlf.gradingscale2.uicomponents.sharing.SharingContactLine
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Where others find the copy, or that it waits for a review. */
@Composable
internal fun ShareDoneContent(done: ShareUIState.Done, onDone: () -> Unit = {}, onMySharedItems: () -> Unit = {}) {
    val countryName = Countries.byCode(done.country)?.name ?: done.country
    ShareColumn(
        title = stringResource(if (done.waitsForReview) Res.string.share_done_review_title else Res.string.share_done_title),
        icon = if (done.waitsForReview) Icons.Rounded.Sync else Icons.Rounded.Check,
    ) {
        Text(
            text = stringResource(placeOf(done), done.name, countryName),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (done.waitsForReview) {
            Text(text = stringResource(Res.string.share_done_review_hint), style = MaterialTheme.typography.bodyMedium)
        }
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.share_done))
        }
        MySharedItemsButton(onClick = onMySharedItems)
        SharingContactLine()
    }
}

private fun placeOf(done: ShareUIState.Done): StringResource = when {
    done.waitsForReview && done.isRubric -> Res.string.share_done_review_rubric
    done.waitsForReview -> Res.string.share_done_review_scale
    done.isRubric -> Res.string.share_done_rubric
    else -> Res.string.share_done_scale
}

@Preview(widthDp = 390)
@Composable
private fun ShareDoneOnlinePreview() = AppTheme(darkTheme = false) {
    Surface {
        ShareDoneContent(ShareUIState.Done("Oral exam, year 9", "DE", isRubric = true, waitsForReview = false))
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShareDoneReviewDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        ShareDoneContent(ShareUIState.Done("German grades 1–6", "DE", isRubric = false, waitsForReview = true))
    }
}

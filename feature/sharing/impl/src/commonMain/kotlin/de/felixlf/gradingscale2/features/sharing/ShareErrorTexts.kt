package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.country_field_missing
import de.felixlf.gradingscale2.core.ui.resources.share_error_blocked_word
import de.felixlf.gradingscale2.core.ui.resources.share_error_blocked_word_rubric
import de.felixlf.gradingscale2.core.ui.resources.share_error_blocked_word_scale
import de.felixlf.gradingscale2.core.ui.resources.share_error_disabled
import de.felixlf.gradingscale2.core.ui.resources.share_error_name
import de.felixlf.gradingscale2.core.ui.resources.share_error_other
import de.felixlf.gradingscale2.core.ui.resources.share_error_short_text
import de.felixlf.gradingscale2.core.ui.resources.share_error_too_large
import de.felixlf.gradingscale2.core.ui.resources.share_error_too_large_rubric
import de.felixlf.gradingscale2.core.ui.resources.share_error_too_soon
import de.felixlf.gradingscale2.core.ui.resources.share_error_unreachable
import de.felixlf.gradingscale2.core.ui.resources.share_error_update_app
import de.felixlf.gradingscale2.core.ui.resources.share_expired
import de.felixlf.gradingscale2.entities.sharing.ShareProblem
import de.felixlf.gradingscale2.entities.sharing.SharedTextPlace
import de.felixlf.gradingscale2.entities.sharing.SharingError
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun nameErrorOf(error: SharingError?): String? =
    if (error.isAbout(ShareProblem.Name)) stringResource(Res.string.share_error_name) else null

@Composable
internal fun cityErrorOf(error: SharingError?): String? = shortTextErrorOf(error, ShareProblem.City)

@Composable
internal fun subjectErrorOf(error: SharingError?): String? = shortTextErrorOf(error, ShareProblem.Subject)

@Composable
internal fun sharedByErrorOf(error: SharingError?): String? = shortTextErrorOf(error, ShareProblem.SharedBy)

/** The sentence above the button, for errors which belong to no field. */
@Composable
internal fun formErrorOf(error: SharingError?, isRubric: Boolean): String? = when (error) {
    null, SharingError.Unreachable -> null
    is SharingError.Invalid -> when (error.problem) {
        ShareProblem.Name, ShareProblem.City, ShareProblem.Subject, ShareProblem.SharedBy -> null
        ShareProblem.Country -> stringResource(Res.string.country_field_missing)
        ShareProblem.Language, ShareProblem.Scale, ShareProblem.Rubric -> stringResource(Res.string.share_error_other)
    }
    SharingError.TooSoon -> stringResource(Res.string.share_error_too_soon)
    SharingError.TooLarge -> stringResource(
        if (isRubric) Res.string.share_error_too_large_rubric else Res.string.share_error_too_large,
    )
    SharingError.Disabled -> stringResource(Res.string.share_error_disabled)
    is SharingError.BlockedWord -> stringResource(blockedWordText(error.place), error.word)
    SharingError.SignInNeeded -> stringResource(Res.string.share_expired)
    SharingError.NewerApp -> stringResource(Res.string.share_error_update_app)
    SharingError.NotFound, SharingError.Unreadable, SharingError.Rejected -> stringResource(Res.string.share_error_other)
}

@Composable
internal fun unreachableErrorOf(error: SharingError?): String? =
    if (error == SharingError.Unreachable) stringResource(Res.string.share_error_unreachable) else null

private fun blockedWordText(place: SharedTextPlace): StringResource = when (place) {
    SharedTextPlace.Form -> Res.string.share_error_blocked_word
    SharedTextPlace.Rubric -> Res.string.share_error_blocked_word_rubric
    SharedTextPlace.Scale -> Res.string.share_error_blocked_word_scale
}

private fun SharingError?.isAbout(problem: ShareProblem): Boolean = this == SharingError.Invalid(problem)

@Composable
private fun shortTextErrorOf(error: SharingError?, problem: ShareProblem): String? =
    if (error.isAbout(problem)) stringResource(Res.string.share_error_short_text) else null

package de.felixlf.gradingscale2.features.account.common

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.first_sync_days_ago
import de.felixlf.gradingscale2.core.ui.resources.first_sync_hours_ago
import de.felixlf.gradingscale2.core.ui.resources.first_sync_minutes_ago
import de.felixlf.gradingscale2.core.ui.resources.first_sync_moments_ago
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/**
 * "2 hours ago", of the screens of the first sync and the account panel. Less than a minute, also a negative duration (the
 * clock of this device behind the server's), is [soon].
 */
@Composable
internal fun agoText(duration: Duration, soon: String = stringResource(Res.string.first_sync_moments_ago)): String {
    val (plural, count) = when {
        duration.inWholeDays > 0 -> Res.plurals.first_sync_days_ago to duration.inWholeDays.toInt()
        duration.inWholeHours > 0 -> Res.plurals.first_sync_hours_ago to duration.inWholeHours.toInt()
        duration.inWholeMinutes > 0 -> Res.plurals.first_sync_minutes_ago to duration.inWholeMinutes.toInt()
        else -> return soon
    }
    return pluralStringResource(plural, count, count)
}

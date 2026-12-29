package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_classes
import de.felixlf.gradingscale2.core.ui.resources.account_delete_evaluations
import de.felixlf.gradingscale2.core.ui.resources.account_delete_rubrics
import de.felixlf.gradingscale2.core.ui.resources.account_delete_students
import de.felixlf.gradingscale2.core.ui.resources.first_sync_another_device
import de.felixlf.gradingscale2.core.ui.resources.first_sync_days_ago
import de.felixlf.gradingscale2.core.ui.resources.first_sync_from_device
import de.felixlf.gradingscale2.core.ui.resources.first_sync_hours_ago
import de.felixlf.gradingscale2.core.ui.resources.first_sync_last_change
import de.felixlf.gradingscale2.core.ui.resources.first_sync_minutes_ago
import de.felixlf.gradingscale2.core.ui.resources.first_sync_moments_ago
import de.felixlf.gradingscale2.core.ui.resources.first_sync_scales
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/** "2 rubrics · 1 class" without what there is none of. */
@Composable
internal fun DataCounts.countsText(): String = listOf(
    Res.plurals.first_sync_scales to ownScales,
    Res.plurals.account_delete_rubrics to rubrics,
    Res.plurals.account_delete_classes to classes,
    Res.plurals.account_delete_students to students,
    Res.plurals.account_delete_evaluations to evaluations,
)
    .filter { (_, count) -> count > 0 }
    .map { (plural, count) -> pluralStringResource(plural, count, count) }
    .joinToString(" · ")

/** "From Windows, 2 days ago"; null if the account says neither. */
@Composable
internal fun lastChangeText(step: FirstSyncStep.BothHaveData): String? {
    val ago = step.changedAgo?.let { agoText(it) }
    val device = step.question.lastDevice ?: return ago?.let { stringResource(Res.string.first_sync_last_change, it) }
    val name = device.name?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.first_sync_another_device)
    val from = stringResource(Res.string.first_sync_from_device, name)
    return if (ago == null) from else "$from, $ago"
}

@Composable
private fun agoText(duration: Duration): String {
    val (plural, count) = when {
        duration.inWholeDays > 0 -> Res.plurals.first_sync_days_ago to duration.inWholeDays.toInt()
        duration.inWholeHours > 0 -> Res.plurals.first_sync_hours_ago to duration.inWholeHours.toInt()
        duration.inWholeMinutes > 0 -> Res.plurals.first_sync_minutes_ago to duration.inWholeMinutes.toInt()
        else -> return stringResource(Res.string.first_sync_moments_ago)
    }
    return pluralStringResource(plural, count, count)
}

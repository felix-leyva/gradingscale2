package de.felixlf.gradingscale2.entities.features.account.status

import de.felixlf.gradingscale2.entities.features.account.signin.needsConfirmation
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase

/**
 * Worst first: what stops sync, what waits for the teacher, what passes by itself. An expired sign-in and a deletion come
 * before all of these and are states of their own.
 *
 * [hasThingsToLookAt] is null when the notices cannot be read: then a row the server refused cannot be excluded, and
 * "synced" is not said.
 */
internal fun syncMarkOf(account: Account, phase: SyncPhase, hasThingsToLookAt: Boolean?): SyncMark = when {
    phase == SyncPhase.Paused(SyncPause.APP_TOO_OLD) -> SyncMark.UpdateNeeded
    account.needsConfirmation() || phase == SyncPhase.Paused(SyncPause.EMAIL_NOT_CONFIRMED) -> SyncMark.EmailNotConfirmed
    hasThingsToLookAt == true -> SyncMark.ToLookAt
    else -> when (phase) {
        SyncPhase.Off -> SyncMark.None
        SyncPhase.Offline -> SyncMark.Offline
        is SyncPhase.Paused -> SyncMark.Paused
        SyncPhase.Syncing -> SyncMark.Syncing
        SyncPhase.Synced -> if (hasThingsToLookAt == null) SyncMark.None else SyncMark.Synced
    }
}

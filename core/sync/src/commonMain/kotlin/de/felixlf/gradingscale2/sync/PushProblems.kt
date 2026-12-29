package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import de.felixlf.gradingscale2.entities.sync.transport.ServerSyncConfig
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

internal fun TransportError.toPushResult(): PushResult = when (this) {
    TransportError.SignInNeeded -> PushResult.Paused(SyncPause.SIGN_IN_EXPIRED)
    TransportError.OtherAccount -> PushResult.Paused(SyncPause.OTHER_ACCOUNT)
    TransportError.Unreachable,
    TransportError.Refused,
    TransportError.BadAnswer,
    -> PushResult.TryLater
}

internal fun PullProblem.toPushResult(): PushResult = when (this) {
    is PullProblem.Server -> error.toPushResult()
    PullProblem.EpochChanged -> PushResult.FullResyncNeeded
    PullProblem.BatchInFlight,
    PullProblem.StateChanged,
    PullProblem.NotStored,
    -> PushResult.TryLater
}

/** After [AckVerdict.OLD_COPY], for which there has to be an ack. */
internal fun ServerMeta.oldCopy(): PushResult = PushResult.OldCopy(checkNotNull(ack))

/** The gates of `/config/sync` which the server rules apply to every written row (§9). */
internal fun ServerSyncConfig.pauseOfWriting(): SyncPause? {
    return when {
        !pushEnabled -> SyncPause.WRITING_PAUSED
        isTooOldFor(minWriteSchema) -> SyncPause.APP_TOO_OLD
        else -> null
    }
}

/** Before a pull too: an app that cannot read the newer rows would store them with defaults and never fetch them again (§14). */
internal fun ServerSyncConfig.pauseOfSync(): SyncPause? =
    pauseOfWriting() ?: SyncPause.APP_TOO_OLD.takeIf { isTooOldFor(minReadSchema) }

private fun isTooOldFor(minSchema: Int?): Boolean = minSchema != null && SyncCollectionType.entries.minOf { it.schema } < minSchema

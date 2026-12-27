package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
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

/** The gates of `/config/sync` which the server rules apply to every written row (§9). */
internal fun ServerSyncConfig.pauseOfWriting(): SyncPause? {
    val oldestSchema = SyncCollectionType.entries.minOf { it.schema }
    return when {
        !pushEnabled -> SyncPause.WRITING_PAUSED
        minWriteSchema?.let { oldestSchema < it } == true -> SyncPause.APP_TOO_OLD
        else -> null
    }
}

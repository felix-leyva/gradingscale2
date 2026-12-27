package de.felixlf.gradingscale2.sync

import arrow.core.Either

/**
 * Fetches and applies what the server has; true if a row was new to this device: taken over, or parked with other content than
 * before. Called by `PushChanges` after a refusal and by `SyncRound` every time. Pages applied before a problem stay.
 *
 * The caller has read `config()` and compared `minReadSchema` before it calls. Never with a batch in flight (§4.1): the
 * transaction that applies checks `outbox.batch() == null` itself, because a push may have started after the download. It must
 * not call `PushChanges`, which holds its lock while it calls this.
 */
fun interface PullChanges {
    suspend operator fun invoke(): Either<PullProblem, Boolean>
}

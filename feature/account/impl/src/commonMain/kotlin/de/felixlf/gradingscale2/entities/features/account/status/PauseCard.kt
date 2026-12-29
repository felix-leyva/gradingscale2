package de.felixlf.gradingscale2.entities.features.account.status

import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase

/**
 * The pauses which the status notice explains with a card of its own. The notice and the screens of the first sync both ask
 * here: what hides the one is what the other shows.
 */
internal enum class PauseCard {
    SignInAgain,
    FinishDeletion,
    Update,
    ;

    companion object {
        /** Null where there is no card: sync goes on, or stands still and only the mark says so. */
        fun of(phase: SyncPhase): PauseCard? = when ((phase as? SyncPhase.Paused)?.reason) {
            SyncPause.SIGN_IN_EXPIRED -> SignInAgain
            SyncPause.ACCOUNT_DELETED -> FinishDeletion
            SyncPause.APP_TOO_OLD -> Update
            SyncPause.OTHER_ACCOUNT, SyncPause.EMAIL_NOT_CONFIRMED, SyncPause.WRITING_PAUSED, null -> null
        }
    }
}

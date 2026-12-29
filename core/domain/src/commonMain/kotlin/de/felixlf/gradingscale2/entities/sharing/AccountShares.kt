package de.felixlf.gradingscale2.entities.sharing

import arrow.core.Either

/**
 * The shares of one account, for its deletion (#138). Apart from [SharedCatalog], which acts as whoever is here now and would
 * turn to the anonymous session, and its shares, once the account's sign-in has ended.
 */
interface AccountShares {
    /** False without a server for shared items or with the release switch off: then nothing is asked or sent. */
    val isConfigured: Boolean

    /** [SharingError.SignInNeeded] unless the request can be sent with a token of [uid]. */
    suspend fun list(uid: String): Either<SharingError, SharedByAccount>

    /** Right also if it is gone already. [SharingError.Rejected] while the review script holds the item. */
    suspend fun stop(uid: String, id: ShareId): Either<SharingError, Unit>

    /**
     * After the deletion marker and before the login goes: removes the account's publisher and terms nodes and retires its
     * code, so that items left online cannot be imitated. Right also when nothing is left to do, so it is safe to repeat.
     */
    suspend fun retireSharer(uid: String): Either<SharingError, Unit>
}

package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Either
import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.isOnlyClearUpLeft
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.AnonymousShares
import de.felixlf.gradingscale2.entities.sharing.HandOverResult
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.usecases.account.DeletionRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * One try to hand the shares over. It holds the lock of the deletion, so on this device the two never overlap, and looks at
 * everything again there. Nothing is given while a deletion is open here or the account is marked on the server: the server
 * would take it, and nobody could remove it afterwards.
 */
internal class HandOverStep(
    private val record: DeletionRecord,
    private val localData: LocalDataDao,
    private val accounts: AccountService,
    private val feed: SyncFeed,
    private val server: AccountDeletionServer,
    private val shares: AnonymousShares,
) {
    /** True: nothing is left to do for [uid]. False: to be tried again, also after any failure. */
    suspend fun run(uid: String): Boolean = record.exclusively {
        // Sign-out waits for the same lock, so it is not held for long.
        withTimeoutOrNull(PATIENCE) { Either.catch { isHandedOver(uid) }.getOrElse { false } } ?: false
    }

    private suspend fun isHandedOver(uid: String): Boolean {
        if (!isNoDeletionOpen() || !isStillTheAccountsData(uid)) return false
        return server.isMarked(uid).fold(
            ifLeft = { false },
            // The marker stays for good, so there is never anything to do for a marked account.
            ifRight = { isMarked -> isMarked || isGiven(uid) },
        )
    }

    private suspend fun isNoDeletionOpen(): Boolean =
        record.read().isSome { pending -> pending == null || localData.isOnlyClearUpLeft(pending) }

    private suspend fun isStillTheAccountsData(uid: String): Boolean =
        accounts.session.value.keptUid == uid && feed.owner().first().uid == uid

    private suspend fun isGiven(uid: String): Boolean =
        shares.handOver(uid).fold(ifLeft = { false }, ifRight = { it != HandOverResult.Partly })

    private companion object {
        val PATIENCE = 30.seconds
    }
}

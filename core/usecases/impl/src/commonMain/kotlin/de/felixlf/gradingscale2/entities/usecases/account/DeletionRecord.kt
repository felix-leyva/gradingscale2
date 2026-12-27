package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option
import arrow.core.Some
import arrow.core.toOption
import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The stored deletion and the one lock for everything that acts on it, so there must be a single instance. */
internal class DeletionRecord(
    private val dao: AccountDeletionDao,
) {
    private val mutex = Mutex()

    /** Once begun [block] runs to its end: between two steps a closed window is no reason to stop. */
    suspend fun <T> exclusively(block: suspend () -> T): T = mutex.withLock { withContext(NonCancellable) { block() } }

    /** None = cannot be read, which is never "no deletion". */
    suspend fun read(): Option<PendingAccountDeletion?> =
        Option.catch { ReadCap.firstOf(dao.getPendingDeletion().map { Some(it) }).toOption() }.flatMap { it }.map { it.value }

    /** False = not stored, and then the step after it must not be taken. */
    suspend fun store(pending: PendingAccountDeletion?): Boolean = dao.setPendingDeletion(pending).isSome()
}

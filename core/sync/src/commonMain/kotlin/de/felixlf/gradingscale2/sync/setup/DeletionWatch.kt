package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.isDeletionPending
import de.felixlf.gradingscale2.sync.attempt
import de.felixlf.gradingscale2.sync.withoutStrayCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.seconds

/**
 * Whether an account is being deleted on this device, as a value which a transaction can ask: it cannot collect a flow. True
 * until the record was read, and if it cannot be read.
 */
internal class DeletionWatch(
    private val deletions: AccountDeletionDao,
    private val localData: LocalDataDao,
) {
    private val pending = MutableStateFlow(true)
    val isPending: StateFlow<Boolean> = pending.asStateFlow()

    /** The record as it is now, for right before a transaction: [isPending] can be a moment behind. */
    suspend fun readIsPending(): Boolean =
        attempt("Reading the deletion record") { deletions.isDeletionPending(localData).first() }.getOrNull() != false

    suspend fun keepWatching() {
        while (
            attempt("Reading the deletion record") {
                deletions.isDeletionPending(localData).withoutStrayCancellation().collect { pending.value = it }
            }.isNone()
        ) {
            pending.value = true
            delay(AGAIN_AFTER)
        }
    }

    private companion object {
        val AGAIN_AFTER = 30.seconds
    }
}

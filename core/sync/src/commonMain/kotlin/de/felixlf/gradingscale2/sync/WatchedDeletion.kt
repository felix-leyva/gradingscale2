package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.isDeletionPending
import io.github.aakira.napier.Napier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen
import kotlin.time.Duration.Companion.seconds

private val AGAIN_AFTER = 30.seconds

/**
 * [isDeletionPending] for as long as somebody collects it. That one ends with true when the record cannot be read, and one
 * failed read would keep sync off until the next start; the record itself never ends. So any end is a failure: still pending,
 * and read again after a wait.
 */
internal fun AccountDeletionDao.watchDeletionPending(localData: LocalDataDao): Flow<Boolean> = flow {
    emitAll(isDeletionPending(localData))
    error("The record was not readable")
}.retryWhen { failure, _ ->
    Napier.e { "Reading the deletion record failed: ${failure::class.simpleName}" }
    emit(true)
    delay(AGAIN_AFTER)
    true
}.distinctUntilChanged()

package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option
import arrow.core.Some
import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.wasRemoved
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import de.felixlf.gradingscale2.entities.usecases.BuiltInGradeScaleSeeder
import kotlinx.coroutines.flow.first

/** The part on this device. The record goes last, so that a stop anywhere is found again. Call it inside [DeletionRecord.exclusively]. */
internal class LocalDeletionSteps(
    private val localData: LocalDataDao,
    private val record: DeletionRecord,
    private val builtInScales: BuiltInGradeScaleSeeder,
    private val preferences: PreferencesRepository,
    private val scales: GradeScaleRepository,
) {
    /** The teacher's answer. It is stored first, or a later start could carry out the earlier choice. */
    suspend fun finish(pending: PendingAccountDeletion, removesLocalData: Boolean): LocalDeletionResult {
        val answered = pending.copy(removesLocalData = removesLocalData)
        return when {
            answered != pending && !record.store(answered) -> LocalDeletionResult.Failed
            removesLocalData -> remove(pending.uid)
            else -> keep(pending.uid)
        }
    }

    /** Never removes: a removal that was not committed is a question again, because there can be new data since. */
    suspend fun finishUnasked(pending: PendingAccountDeletion) {
        val wasRemoved = localData.wasRemoved(pending.uid).getOrElse { return }
        when {
            wasRemoved -> clearUpAfterRemoval(pending.uid)
            !pending.removesLocalData -> keep(pending.uid)
        }
    }

    private suspend fun keep(uid: String): LocalDeletionResult = when (localData.leaveAccount(uid).getOrNull()) {
        null -> LocalDeletionResult.Failed
        LocalDataResult.Done -> LocalDeletionResult.Done.also { record.store(null) }
        LocalDataResult.OtherAccount -> LocalDeletionResult.OtherAccount.also { record.store(null) }
    }

    private suspend fun remove(uid: String): LocalDeletionResult = when (localData.removeAll(uid).getOrNull()) {
        null -> LocalDeletionResult.Failed
        LocalDataResult.Done -> LocalDeletionResult.Done.also { clearUpAfterRemoval(uid) }
        LocalDataResult.OtherAccount -> LocalDeletionResult.OtherAccount.also { record.store(null) }
    }

    /**
     * The data is gone already, so a failure here is no failure of the removal: the record stays and the next start repeats it.
     * The old copies go last, so that they cannot keep the shipped scales from coming back.
     */
    private suspend fun clearUpAfterRemoval(uid: String) {
        val isDone = createBuiltInScales() &&
            forgetRemovedSelection() &&
            localData.endRemoval(uid) == Some(true)
        if (isDone) record.store(null)
    }

    private suspend fun createBuiltInScales(): Boolean = Option.catch { builtInScales.createOnce() }.getOrElse { false }

    /** Only a selection whose scale is gone, so that a repeated clear-up keeps what the teacher selected since. */
    private suspend fun forgetRemovedSelection(): Boolean = Option.catch {
        val selected = preferences.getLastSelectedGradeScaleId().first() ?: return@catch true
        val stored = scales.getStoredGradeScaleIds().getOrElse { return@catch false }
        selected in stored || preferences.setLastSelectedGradeScaleId(null).isSome()
    }.getOrElse { false }
}

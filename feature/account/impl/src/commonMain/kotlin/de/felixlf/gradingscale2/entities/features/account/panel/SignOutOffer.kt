package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.isDeletionPending
import de.felixlf.gradingscale2.entities.usecases.account.GetDeletionOverviewUseCase
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** Signing out must not wait for a database that does not answer. */
private val PATIENCE = 3.seconds

/** Whether the sign-out can offer to remove the data. Whatever cannot be told means no. */
internal class SignOutOffer(
    private val getOverview: GetDeletionOverviewUseCase,
    private val deletionDao: AccountDeletionDao,
    private val localData: LocalDataDao,
) {
    /** [uid] is null when an expired sign-in has lost its account. */
    suspend fun canRemove(uid: String?): Boolean = uid != null && withTimeoutOrNull(PATIENCE) {
        getOverview(uid).getOrNull()?.belongsTo == LocalDataOwner.ThisAccount && !deletionDao.isDeletionPending(localData).first()
    } == true
}

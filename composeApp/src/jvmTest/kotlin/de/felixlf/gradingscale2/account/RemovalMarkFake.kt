package de.felixlf.gradingscale2.account

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * The mark of a removal (with it a record at the last stage is one that only repeats the clear-up), and data which belongs to
 * the teacher of the in-app tests, so that the account panel shows its devices and changes.
 */
internal class RemovalMarkFake : LocalDataDao {
    val removedFor = MutableStateFlow<String?>(null)

    override fun observeRemoval(uid: String): Flow<Option<Boolean>> = removedFor.map { Some(it == uid) }

    override suspend fun getOverview(): Option<LocalDataOverview> =
        Some(LocalDataOverview(rubrics = 1, classes = 1, students = 1, evaluations = 1, syncedUid = "uid"))

    override suspend fun leaveAccount(uid: String): Option<LocalDataResult> = error("Only the use cases write")

    override suspend fun removeAll(uid: String): Option<LocalDataResult> = error("Only the use cases write")

    override suspend fun endRemoval(uid: String): Option<Boolean> = error("Only the use cases write")

    override suspend fun forgetRemoval(): Option<Unit> = error("Only the use cases write")

    override fun observeUnsentChanges(): Flow<Int> = error("Only the use cases read")

    override suspend fun hasUnimportedOldData(): Option<Boolean> = error("Only the use cases write")

    override suspend fun removeAfterSignOut(uid: String, confirmedUnsent: Int, losesOldData: Boolean): Option<SignedOutRemoval> =
        error("Only the use cases write")

    override suspend fun endSignOutRemoval(): Option<Unit> = error("Only the use cases write")
}

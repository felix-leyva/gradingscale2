package de.felixlf.gradingscale2.entities.features.account.common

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
 * The mark of a removal (with it a record at the last stage is one that only repeats the clear-up) and whose data this is,
 * [syncedUid], by default that of [testAccount].
 */
internal class FakeLocalDataDao : LocalDataDao {
    val removedFor = MutableStateFlow<String?>(null)
    var syncedUid: String? = testAccount().uid

    override fun observeRemoval(uid: String): Flow<Option<Boolean>> = removedFor.map { Some(it == uid) }

    override suspend fun getOverview(): Option<LocalDataOverview> =
        Some(LocalDataOverview(rubrics = 0, classes = 0, students = 0, evaluations = 0, syncedUid = syncedUid))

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

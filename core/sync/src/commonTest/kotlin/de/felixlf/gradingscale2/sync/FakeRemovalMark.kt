package de.felixlf.gradingscale2.sync

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** For which account a removal was committed. The engine only reads that: every other call fails. */
class FakeRemovalMark : LocalDataDao {
    val removedFor = MutableStateFlow<String?>(null)

    override fun observeRemoval(uid: String): Flow<Option<Boolean>> = removedFor.map { Some(it == uid) }

    override suspend fun getOverview(): Option<LocalDataOverview> = error("not asked")

    override suspend fun leaveAccount(uid: String): Option<LocalDataResult> = error("never written")

    override suspend fun removeAll(uid: String): Option<LocalDataResult> = error("never written")

    override suspend fun endRemoval(uid: String): Option<Boolean> = error("never written")

    override suspend fun forgetRemoval(): Option<Unit> = error("never written")

    override fun observeUnsentChanges(): Flow<Int> = error("not asked")

    override suspend fun hasUnimportedOldData(): Option<Boolean> = error("never written")

    override suspend fun removeAfterSignOut(uid: String, confirmedUnsent: Int, losesOldData: Boolean): Option<SignedOutRemoval> =
        error("never written")

    override suspend fun endSignOutRemoval(): Option<Unit> = error("never written")
}

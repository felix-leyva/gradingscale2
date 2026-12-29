package de.felixlf.gradingscale2.entities.daos

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals

class DeletionPendingTest {
    private fun daoOf(records: Flow<PendingAccountDeletion?>) = object : AccountDeletionDao {
        override fun getPendingDeletion() = records

        override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> = error("read only")
    }

    private fun removalOf(removedUid: String?, canRead: Boolean = true) =
        removalOf { uid -> flowOf(if (canRead) Some(uid == removedUid) else None) }

    private fun removalOf(observe: (uid: String) -> Flow<Option<Boolean>>) = object : LocalDataDao {
        override fun observeRemoval(uid: String): Flow<Option<Boolean>> = observe(uid)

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

    private fun recordAt(stage: AccountDeletionStage) = PendingAccountDeletion("u", removesLocalData = true, stage = stage)

    private suspend fun isPending(stage: AccountDeletionStage, localData: LocalDataDao): List<Boolean> =
        daoOf(flowOf(recordAt(stage))).isDeletionPending(localData).toList()

    @Test
    fun `every stage is pending, and only changes are passed on`() = runTest {
        val records = AccountDeletionStage.entries.map { PendingAccountDeletion("u", removesLocalData = false, stage = it) }

        val pending = daoOf(flowOf(null, *records.toTypedArray(), null)).isDeletionPending(removalOf(null)).toList()

        assertEquals(listOf(false, true, false), pending)
    }

    @Test
    fun `a record that cannot be read is pending`() = runTest {
        val broken = flow<PendingAccountDeletion?> {
            emit(null)
            delay(1)
            error("disk")
        }

        assertEquals(listOf(false, true), daoOf(broken).isDeletionPending(removalOf(null)).toList())
    }

    @Test
    fun `a clear-up that is only repeated is not pending`() = runTest {
        assertEquals(listOf(false), isPending(AccountDeletionStage.Local, removalOf("u")))
    }

    @Test
    fun `a removal counts only for its account and only at the last stage`() = runTest {
        assertEquals(listOf(true), isPending(AccountDeletionStage.Local, removalOf("other")))
        (AccountDeletionStage.entries - AccountDeletionStage.Local).forEach { stage ->
            assertEquals(listOf(true), isPending(stage, removalOf("u")), "$stage")
        }
    }

    @Test
    fun `a removal that cannot be told is pending`() = runTest {
        assertEquals(listOf(true), isPending(AccountDeletionStage.Local, removalOf("u", canRead = false)))
    }

    /** A timeout is a cancellation, which could end the question without an answer. */
    @Test
    fun `a removal whose reading throws is pending, and the next record is heard`() = runTest {
        val timeout = removalOf { flow { withTimeout(1) { awaitCancellation() } } }
        val broken = removalOf { flow { error("disk") } }
        listOf(timeout, broken).forEach { localData ->
            val records = flow {
                listOf(null, recordAt(AccountDeletionStage.Local), null).forEach {
                    emit(it)
                    delay(10)
                }
            }

            assertEquals(listOf(false, true, false), daoOf(records).isDeletionPending(localData).toList())
        }
    }
}

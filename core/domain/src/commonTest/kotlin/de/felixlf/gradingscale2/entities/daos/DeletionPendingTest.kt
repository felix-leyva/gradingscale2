package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DeletionPendingTest {
    private fun daoOf(records: Flow<PendingAccountDeletion?>) = object : AccountDeletionDao {
        override fun getPendingDeletion() = records

        override suspend fun setPendingDeletion(pending: PendingAccountDeletion?): Option<Unit> = error("read only")
    }

    @Test
    fun `every stage is pending, and only changes are passed on`() = runTest {
        val records = AccountDeletionStage.entries.map { PendingAccountDeletion("u", removesLocalData = false, stage = it) }

        val pending = daoOf(flowOf(null, *records.toTypedArray(), null)).isDeletionPending().toList()

        assertEquals(listOf(false, true, false), pending)
    }

    @Test
    fun `a record that cannot be read is pending`() = runTest {
        val broken = flow<PendingAccountDeletion?> {
            emit(null)
            error("disk")
        }

        assertEquals(listOf(false, true), daoOf(broken).isDeletionPending().toList())
    }
}

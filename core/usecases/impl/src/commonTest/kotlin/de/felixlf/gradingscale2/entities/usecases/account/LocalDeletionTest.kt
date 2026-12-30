package de.felixlf.gradingscale2.entities.usecases.account

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.daos.getOpenDeletion
import de.felixlf.gradingscale2.entities.daos.isDeletionPending
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage.Local
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.usecases.BuiltInGradeScaleSeederImpl
import de.felixlf.gradingscale2.entities.usecases.ExampleRubricFixtures
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The account is gone; what happens to the data on this device. Data that was made later is never lost without a tap. */
class LocalDeletionTest {
    private val device = DeletionDevice(OnlineWorld(), uid = null).apply { localData.syncedUid = TEACHER }

    private suspend fun restart() = device.start().also { it.resume() }

    @Test
    fun `keep forgets the account, also offline and unasked`() = runTest {
        device.has(Local).network.setOnline(false)
        device.localData.fails = true
        restart()
        assertEquals(LocalDeletionResult.Failed, device.start().finish(false))
        assertEquals(Local, device.record?.stage)

        device.localData.fails = false
        restart()

        assertNull(device.record)
        assertNull(device.localData.syncedUid)
        assertEquals(3, device.localData.classes)
        assertTrue(device.localData.hasOldCopies)
        assertEquals("last-scale", device.preferences.flow.value)
        assertEquals(LocalDeletionResult.Done, device.start().finish(false), "the start job was faster")
    }

    @Test
    fun `remove leaves what an installation has`() = runTest {
        device.has(Local, removes = true)

        assertEquals(LocalDeletionResult.Done, device.start().finish(true))

        assertEquals(0, device.localData.classes)
        assertFalse(device.localData.hasOldCopies)
        assertNull(device.record)
        assertNull(device.preferences.flow.value)
        assertEquals(3, device.scales.gradeScales.replayCache.single().size)
    }

    @Test
    fun `an open list gets the built-in scales back once`() = runTest {
        val app = device.has(Local, removes = true).start()
        val seeder = BuiltInGradeScaleSeederImpl(device.scales, MockGradeScalesGenerator(size = 2), ExampleRubricFixtures.noExample())
        GetAllGradeScalesUseCaseImpl(device.scales, seeder)().test {
            assertEquals(0, awaitItem().size)
            app.finish(true)
            assertEquals(3, awaitItem().size)
            expectNoEvents()
        }
        assertEquals(1, device.scales.createCalls.size)
    }

    @Test
    fun `a removal that failed is a question again, with the data made since`() = runTest {
        device.has(Local, removes = true).localData.fails = true
        assertEquals(LocalDeletionResult.Failed, device.start().finish(true))
        device.localData.fails = false
        device.localData.classes = 4

        val app = restart()

        assertEquals(4, device.localData.classes)
        assertEquals(UnfinishedDeletion.LocalData(TEACHER), app.unfinished())
        assertEquals(LocalDeletionResult.Done, app.finish(true))
        assertEquals(0, device.localData.classes)
    }

    @Test
    fun `after a committed removal the start only clears up and asks nothing`() = runTest {
        device.has(Local, removes = true).recordDao.refused += null
        assertEquals(LocalDeletionResult.Done, device.start().finish(true))
        device.localData.classes = 1

        assertNull(device.start().unfinished())
        device.recordDao.refused.clear()
        restart()

        assertEquals(1, device.localData.classes)
        assertNull(device.record)
    }

    @Test
    fun `what follows the removal is repeated until it is done`() = runTest {
        device.has(Local, removes = true).scales.createFails = true
        assertEquals(LocalDeletionResult.Done, device.start().finish(true))
        assertEquals(Local, device.record?.stage)

        device.scales.createFails = false
        device.preferences.shouldFail = true
        restart()
        assertTrue(device.scales.builtInScalesCreated)
        assertEquals(Local, device.record?.stage)

        device.preferences.shouldFail = false
        restart()
        assertNull(device.preferences.flow.value)
        assertNull(device.record)
    }

    /** The data is gone, so the teacher is neither told of a failure nor asked again; the next starts go on alone. */
    @Test
    fun `old copies that stay are tried again at each start and hold up nothing else`() = runTest {
        device.has(Local, removes = true).localData.oldCopiesFail = true

        assertEquals(LocalDeletionResult.Done, device.start().finish(true))

        assertTrue(device.scales.builtInScalesCreated)
        assertNull(device.preferences.flow.value)
        device.localData.classes = 1
        val selected = device.scales.getStoredGradeScaleIds().getOrNull()?.last()
        device.preferences.flow.value = selected
        repeat(2) {
            assertNull(restart().unfinished())
            assertEquals(Local, device.record?.stage)
            assertEquals(selected, device.preferences.flow.value)
        }

        device.localData.oldCopiesFail = false
        restart()
        assertFalse(device.localData.hasOldCopies)
        assertEquals(1, device.localData.classes)
        assertNull(device.record)
    }

    /** The record stays the same at the commit, so watching it alone would leave the notice and the pause of sync standing. */
    @Test
    fun `with the removal the deletion is over for whoever watches, also while old copies stay`() = runTest {
        device.has(Local, removes = true).localData.oldCopiesFail = true
        val left = device.record

        device.recordDao.getOpenDeletion(device.localData).test {
            assertEquals(left, awaitItem())
            device.start().finish(true)
            assertNull(awaitItem())
            restart()
            expectNoEvents()
        }

        assertEquals(left, device.record)
        assertFalse(device.recordDao.isDeletionPending(device.localData).first())
    }

    @Test
    fun `old copies that stay do not block the deletion of another account`() = runTest {
        device.has(Local, removes = true).localData.oldCopiesFail = true
        device.start().finish(true)
        device.localData.classes = 1
        device.signIn.uid = OTHER
        device.online.mark(OTHER)
        val app = device.start()
        assertEquals(unfinished(), app.unfinished())

        assertEquals(Unit.right(), app.delete(true, stopping(), SignInProof.Google))

        assertEquals(PendingAccountDeletion(OTHER, true, Local), device.record)
        assertEquals(UnfinishedDeletion.LocalData(OTHER), device.start().unfinished())
        restart()
        assertEquals(1, device.localData.classes)
    }

    /** Without its mark the earlier record would ask again about data that is gone. */
    @Test
    fun `the record of a removal goes before its mark`() = runTest {
        device.has(Local, removes = true).localData.oldCopiesFail = true
        device.start().finish(true)
        device.signIn.uid = OTHER
        device.recordDao.refused += AccountDeletionStage.Online

        assertEquals(DeleteAccountProblem.NotStored.left(), device.start().delete(true, stopping(), SignInProof.Google))

        assertNull(device.record)
        assertNull(device.start().unfinished())
    }

    @Test
    fun `old copies stay while the removal itself failed or was not carried out`() = runTest {
        device.has(Local, removes = true).localData.fails = true
        device.start().finish(true)
        device.localData.fails = false
        restart()
        device.localData.syncedUid = OTHER
        assertEquals(LocalDeletionResult.OtherAccount, device.start().finish(true))

        assertTrue(device.localData.hasOldCopies)
    }

    /** Else the start job would carry out the choice of before and forget that the teacher wanted a removal. */
    @Test
    fun `the last answer is stored before it is carried out`() = runTest {
        device.has(Local, removes = false).localData.fails = true
        assertEquals(LocalDeletionResult.Failed, device.start().finish(true))
        assertEquals(PendingAccountDeletion(TEACHER, true, Local), device.record)

        device.localData.fails = false
        device.recordDao.refused += Local
        assertEquals(LocalDeletionResult.Failed, device.start().finish(false))
        assertEquals(TEACHER, device.localData.syncedUid)
    }

    @Test
    fun `data of another account stays for good`() = runTest {
        listOf(true, false).forEach { removes ->
            device.has(Local, removes).localData.syncedUid = OTHER

            assertEquals(LocalDeletionResult.OtherAccount, device.start().finish(removes))

            assertNull(device.record)
            device.localData.syncedUid = null
            restart()
            assertEquals(3, device.localData.classes)
        }
    }

    @Test
    fun `without a finished deletion nothing on this device is removed`() = runTest {
        assertEquals(LocalDeletionResult.Failed, device.start().finish(true))
        (AccountDeletionStage.entries - Local).forEach { stage ->
            assertEquals(LocalDeletionResult.Failed, device.has(stage).start().finish(true))
        }
        device.has(Local, removes = true).recordDao.readFails = true
        assertEquals(LocalDeletionResult.Failed, device.start().finish(true))

        assertEquals(3, device.localData.classes)
        assertEquals(TEACHER, device.localData.syncedUid)
    }

    @Test
    fun `the overview says whose data it is`() = runTest {
        val overview = GetDeletionOverviewUseCaseImpl(device.localData, device.ownScalesCounter())
        val owners = listOf(TEACHER, null, OTHER).map { owner ->
            device.localData.syncedUid = owner
            overview(TEACHER).getOrNull()?.belongsTo
        }

        assertEquals(listOf(LocalDataOwner.ThisAccount, LocalDataOwner.NoAccount, LocalDataOwner.OtherAccount), owners)
        assertEquals(Some(3), overview(TEACHER).map { it.counts.classes })
        device.localData.fails = true
        assertEquals(None, overview(TEACHER))
    }
}

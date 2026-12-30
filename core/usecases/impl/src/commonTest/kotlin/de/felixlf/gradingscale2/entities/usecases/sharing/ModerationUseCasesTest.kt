package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.repositories.FakeModerationDao
import de.felixlf.gradingscale2.entities.repositories.ModerationRepositoryImpl
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ModerationUseCasesTest {
    private val dao = FakeModerationDao()
    private val repository = ModerationRepositoryImpl(dao)
    private val clock = DeviceClock { 42 }
    private val hidden = ObserveHiddenSharesUseCaseImpl(repository)
    private val blocked = ObserveBlockedSharersUseCaseImpl(repository)
    private val hide = HideShareUseCaseImpl(repository, clock)
    private val block = BlockSharerUseCaseImpl(repository, clock)
    private val id = ShareId.random()
    private val code = SharerCode.random()

    @Test
    fun hidingAnItemKeepsWhatTheListShows_andTheTime() = runTest {
        assertEquals(Some(Unit), hide(id, SharedType.Rubrics, "Oral exam"))
        assertEquals(listOf(HiddenShare(id, SharedType.Rubrics, "Oral exam", hiddenAt = 42)), hidden().first())

        assertEquals(Some(Unit), ShowShareUseCaseImpl(repository)(id))
        assertEquals(emptyList(), hidden().first())
    }

    @Test
    fun blockingSomeoneKeepsWhatTheListShows_andTheTime() = runTest {
        assertEquals(Some(Unit), block(code, sharedBy = null, fromItem = "Oral exam"))
        assertEquals(listOf(BlockedSharer(code, null, "Oral exam", blockedAt = 42)), blocked().first())

        assertEquals(Some(Unit), UnblockSharerUseCaseImpl(repository)(code))
        assertEquals(emptyList(), blocked().first())
    }

    @Test
    fun aFailedWriteSaysSo() = runTest {
        dao.fails = true

        assertEquals(None, hide(id, SharedType.Rubrics, "Oral exam"))
        assertEquals(None, block(code, "R. Klein", "Oral exam"))
    }
}

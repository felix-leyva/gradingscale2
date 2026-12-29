package de.felixlf.gradingscale2.db

import arrow.core.left
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.fake.FakeSyncTransport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * A stored token that the server refuses although it looks valid here, as after the clock was set back. The look asks for the
 * marker of a deletion first, so that request has to renew it.
 */
class SetupTokenTest {
    private val expired = SyncSetupState.NotNow(SetupObstacle.Paused(SyncPause.SIGN_IN_EXPIRED))
    private val freshToken = FakeAccountService.signedIn("uid-1", provider = "google.com").token

    private fun SetupDevice.refuseToken() = world.server.expire(assertNotNull(accounts.token.getOrNull()).value)

    /** Read with the new token, because the one that a test reader makes for itself can be the refused one. */
    private suspend fun SetupDevice.assertUploaded() = with(PushSupport) {
        val reader = FakeAccountService(freshToken)
        world.assertInSync(line = FakeSyncTransport(world.server, "uid-1", "test-reader", reader, world.network))
    }

    @Test
    fun a_refused_token_is_replaced_once_and_the_look_goes_on() = setupTest {
        world.storeTeacherData()
        refuseToken()
        accounts.refreshedToken = freshToken

        openApp()
        settle()

        assertEquals(1, accounts.forcedRefreshes)
        assertUploaded()
    }

    @Test
    fun a_token_that_is_refused_during_the_look_is_replaced_too() = setupTest {
        world.storeTeacherData()
        accounts.refreshedToken = freshToken
        var accountRequests = 0
        before = { if (it == "account" && ++accountRequests == 2) refuseToken() }

        openApp()
        settle()

        assertEquals(1, accounts.forcedRefreshes)
        assertUploaded()
    }

    @Test
    fun a_new_token_that_is_refused_too_ends_the_look() = setupTest {
        world.storeTeacherData()
        refuseToken()

        openApp(withSync = false)

        assertEquals(expired, state)
        assertEquals(listOf("uid-1 account", "uid-1 account"), requests.toList())
        assertEquals(1, accounts.forcedRefreshes)
        assertNull(ownerUid())
    }

    /** Without a network the sign-in is not known to be over. */
    @Test
    fun without_a_network_for_the_new_token_it_is_tried_again_later() = setupTest {
        world.storeTeacherData()
        refuseToken()
        accounts.refreshedToken = AccountError.Offline.left()

        openApp(withSync = false)
        assertEquals(SyncSetupState.NotNow(SetupObstacle.Offline), state)

        accounts.token = freshToken
        setup.retry()
        pass()
        assertEquals("uid-1", ownerUid())
    }
}

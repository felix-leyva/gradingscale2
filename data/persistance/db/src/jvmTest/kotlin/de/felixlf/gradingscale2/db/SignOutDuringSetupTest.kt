package de.felixlf.gradingscale2.db

import arrow.core.Some
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * A sign-out at any request of the first sign-in, with "keep" and with "remove" after agreeing to lose nothing: whatever was
 * taken over by then, the next sign-in ends with the same data as if nobody had signed out.
 */
class SignOutDuringSetupTest {
    @Test
    fun during_a_download() = signOutAtEveryRequest(SetupFlow.Download)

    @Test
    fun during_an_upload_to_a_new_account() = signOutAtEveryRequest(SetupFlow.Upload)

    @Test
    fun during_a_combination() = signOutAtEveryRequest(SetupFlow.Combine)

    @Test
    fun while_the_data_of_the_account_is_used() = signOutAtEveryRequest(SetupFlow.UseAccount)

    @Test
    fun while_the_data_of_another_account_is_replaced() = signOutAtEveryRequest(SetupFlow.Replace)

    @Test
    fun an_open_question_is_gone_and_asked_again() = listOf(SetupFlow.Combine, SetupFlow.Replace).forEach { flow ->
        setupTest {
            flow.prepare(this)
            openApp()
            pass()
            val question = question<SyncSetupQuestion>()
            val before = dump()

            assertEquals(Some(SignedOutRemoval.Refused), signOutAndRemove(flow.owner, confirmedUnsent = Int.MAX_VALUE), "$flow")
            pass()

            assertEquals(SyncSetupState.Off, state, "$flow")
            assertEquals(before, dump(), "$flow")
            accounts.signInAs(flow.owner)
            pass()
            assertEquals(question, question<SyncSetupQuestion>(), "$flow")
        }
    }

    private fun signOutAtEveryRequest(flow: SetupFlow) {
        var requestsOfAWholeRun = 0
        setupTest {
            flow.prepare(this)
            requests.clear()
            flow.finish(this, "$flow")
            requestsOfAWholeRun = requests.size
        }
        assertTrue(requestsOfAWholeRun > 5, "$flow made $requestsOfAWholeRun requests")
        val removals = (0 until requestsOfAWholeRun).map { request ->
            setupTest { run(flow, request) { null.also { signOutOfDevice() } } }
            var removal: SignedOutRemoval? = null
            setupTest { run(flow, request) { signOutAndRemove(flow.owner).getOrNull().also { removal = it } } }
            removal
        }
        assertEquals(setOf(SignedOutRemoval.Refused, SignedOutRemoval.Removed), removals.toSet(), "$flow: both ends are tried")
    }

    /** Runs [flow] to the end, with [signOut] beside its request number [at] and the same sign-in again. */
    private suspend fun SetupDevice.run(flow: SetupFlow, at: Int, signOut: suspend SetupDevice.() -> SignedOutRemoval?) {
        val oldAccount: JsonElement? = flow.prepare(this)
        var count = 0
        var isSignedOut = false
        before = {
            if (count++ == at) {
                launch {
                    if (signOut() == SignedOutRemoval.Removed) assertEquals(emptyList(), names("student"), "$flow $at")
                    isSignedOut = true
                }
            }
        }
        openApp()
        var isAnswered = false
        repeat(100) {
            if (!isSignedOut) {
                isAnswered = flow.answerOnce(this, isAnswered)
                pass()
            }
        }
        if (!isSignedOut) fail("$flow never signed out at request $at of $count")
        before = {}

        accounts.signInAs(flow.owner)
        flow.finish(this, "$flow signed out at request $at")

        assertEquals(flow.students, names("student"), "$flow $at")
        assertInSync(flow.owner, "$flow $at")
        oldAccount?.let { assertEquals(it, serverData("uid-1"), "$flow $at: the old account was written to") }
    }
}

package de.felixlf.gradingscale2.sync

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class EmailConfirmationTest {
    private val accounts = FakeSessions().apply { signIn("a", isEmailConfirmed = false) }
    private val visibility = FakeAppVisibility(runsWhileHidden = true)
    private val requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    @Test
    fun it_asks_when_the_app_is_visible_and_with_each_request() = runTest {
        backgroundScope.launch { EmailConfirmation(accounts, visibility).keepAsking(requests) }
        runCurrent()
        assertEquals(1, accounts.reloads)

        visibility.isVisible.value = false
        runCurrent()
        assertEquals(1, accounts.reloads)
        requests.tryEmit(Unit)
        runCurrent()
        assertEquals(2, accounts.reloads)
        visibility.isVisible.value = true
        runCurrent()
        assertEquals(3, accounts.reloads)
    }

    @Test
    fun a_failure_does_not_end_it() = runTest {
        accounts.reloadFailure = IllegalStateException("Ana")
        backgroundScope.launch { EmailConfirmation(accounts, visibility).keepAsking(requests) }
        runCurrent()

        requests.tryEmit(Unit)
        runCurrent()

        assertEquals(2, accounts.reloads)
    }
}

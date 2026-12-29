package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The table of the first sign-in, AC-1 to AC-3. */
class SetupSituationTest {
    private val nobody = SyncOwner(null, null)
    private val owned = SyncOwner("a", "device")
    private val expired = SetupSituation.Blocked(SyncPause.SIGN_IN_EXPIRED)

    private fun account(uid: String, provider: AccountProvider = AccountProvider.Password, isConfirmed: Boolean = true) =
        Account(uid, "$uid@example.org", provider, isConfirmed)

    private fun signedIn(account: Account) = AccountSession.SignedIn(account, survivesRestart = true)

    private fun of(owner: SyncOwner, session: AccountSession) = SetupSituation.of(isDeletionPending = false, owner, session)

    @Test
    fun while_an_account_is_being_deleted_nothing_happens_whoever_is_signed_in() {
        val sessions = listOf(
            AccountSession.Restoring,
            AccountSession.SignedOut,
            AccountSession.SignInExpired(account("a")),
            AccountSession.SignInExpired(null),
            signedIn(account("a")),
            signedIn(account("b", isConfirmed = false)),
        )

        listOf(nobody, owned).forEach { owner ->
            sessions.forEach { assertEquals(SetupSituation.Off, SetupSituation.of(true, owner, it), "$owner $it") }
        }
    }

    @Test
    fun without_a_sign_in_nothing_happens() = listOf(nobody, owned).forEach { owner ->
        assertEquals(SetupSituation.Off, of(owner, AccountSession.Restoring))
        assertEquals(SetupSituation.Off, of(owner, AccountSession.SignedOut))
    }

    @Test
    fun an_expired_sign_in_resumes_only_data_that_may_be_its_own() {
        assertEquals(SetupSituation.Resumes, of(owned, AccountSession.SignInExpired(account("a"))))
        assertEquals(SetupSituation.Resumes, of(owned, AccountSession.SignInExpired(null)))
        assertEquals(expired, of(owned, AccountSession.SignInExpired(account("b"))))
        assertEquals(expired, of(nobody, AccountSession.SignInExpired(account("a"))))
        assertEquals(expired, of(nobody, AccountSession.SignInExpired(null)))
    }

    @Test
    fun data_without_an_owner_waits_for_a_look_at_the_account() {
        assertEquals(SetupSituation.LooksAtAccount("a"), of(nobody, signedIn(account("a"))))
    }

    @Test
    fun the_owners_data_resumes_and_another_accounts_data_is_asked_about() {
        assertEquals(SetupSituation.Resumes, of(owned, signedIn(account("a"))))
        // The engine says that the address is not confirmed; nothing is left to decide here.
        assertEquals(SetupSituation.Resumes, of(owned, signedIn(account("a", isConfirmed = false))))
        assertEquals(SetupSituation.DataOfOtherAccount, of(owned, signedIn(account("b"))))
    }

    @Test
    fun an_address_that_is_not_confirmed_waits_and_other_providers_do_not() = listOf(nobody, owned).forEach { owner ->
        val waiting = signedIn(account("b", isConfirmed = false))
        assertEquals(SetupSituation.WaitsForEmail, of(owner, waiting))

        listOf(AccountProvider.Google, AccountProvider.Apple).forEach {
            val trusted = of(owner, signedIn(account("b", it, isConfirmed = false)))
            val expected = if (owner == nobody) SetupSituation.LooksAtAccount("b") else SetupSituation.DataOfOtherAccount
            assertEquals(expected, trusted)
        }
    }

    @Test
    fun only_data_on_both_sides_needs_an_answer() {
        assertTrue(SetupSituation.needsAnswer(hasOwnDataHere = true, accountHasData = true))
        assertFalse(SetupSituation.needsAnswer(hasOwnDataHere = true, accountHasData = false))
        assertFalse(SetupSituation.needsAnswer(hasOwnDataHere = false, accountHasData = true))
        assertFalse(SetupSituation.needsAnswer(hasOwnDataHere = false, accountHasData = false))
    }
}

package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncPermitTest {
    private val owner = SyncOwner(uid = "a", deviceId = "device")

    private fun account(uid: String, provider: AccountProvider = AccountProvider.Password, isEmailConfirmed: Boolean = true) =
        Account(uid, "$uid@example.org", provider, isEmailConfirmed)

    private fun signedIn(account: Account) = AccountSession.SignedIn(account, survivesRestart = true)

    @Test
    fun without_an_owner_or_a_device_id_all_is_local() {
        val sessions = listOf(
            AccountSession.Restoring,
            AccountSession.SignedOut,
            AccountSession.SignInExpired(null),
            signedIn(account("a")),
        )
        listOf(SyncOwner(null, null), SyncOwner("a", null), SyncOwner(null, "device")).forEach { owner ->
            sessions.forEach { assertEquals(SyncPermit.Off, SyncPermit.of(owner, it), "$owner $it") }
        }
    }

    @Test
    fun without_a_sign_in_the_data_is_detached() = listOf(AccountSession.Restoring, AccountSession.SignedOut).forEach {
        assertEquals(SyncPermit.Off, SyncPermit.of(owner, it))
    }

    @Test
    fun an_expired_sign_in_blocks_unless_it_was_another_account() {
        val blocked = SyncPermit.Blocked(SyncPause.SIGN_IN_EXPIRED)
        assertEquals(blocked, SyncPermit.of(owner, AccountSession.SignInExpired(account("a"))))
        assertEquals(blocked, SyncPermit.of(owner, AccountSession.SignInExpired(null)))
        assertEquals(SyncPermit.Off, SyncPermit.of(owner, AccountSession.SignInExpired(account("b"))))
    }

    @Test
    fun another_account_never_syncs_this_data() = listOf(true, false).forEach { isEmailConfirmed ->
        val session = signedIn(account("b", isEmailConfirmed = isEmailConfirmed))
        assertEquals(SyncPermit.Off, SyncPermit.of(owner, session))
    }

    @Test
    fun only_a_password_account_needs_a_confirmed_address() {
        val run = SyncPermit.Run("a", "device")
        AccountProvider.entries.forEach { provider ->
            assertEquals(run, SyncPermit.of(owner, signedIn(account("a", provider))), "$provider")
            assertEquals(
                if (provider == AccountProvider.Password) SyncPermit.Blocked(SyncPause.EMAIL_NOT_CONFIRMED) else run,
                SyncPermit.of(owner, signedIn(account("a", provider, isEmailConfirmed = false))),
                "$provider",
            )
        }
    }
}

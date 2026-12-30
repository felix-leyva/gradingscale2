package de.felixlf.gradingscale2.entities.features.account.status

import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncMarkRuleTest {
    private val account = testAccount()
    private val unconfirmed = testAccount(isEmailConfirmed = false)

    private val phases = listOf(SyncPhase.Off, SyncPhase.Synced, SyncPhase.Syncing, SyncPhase.Offline) +
        SyncPause.entries.map { SyncPhase.Paused(it) }

    @Test
    fun `without anything wrong each phase has its mark`() {
        val expected = mapOf(
            SyncPhase.Off to SyncMark.None,
            SyncPhase.Synced to SyncMark.Synced,
            SyncPhase.Syncing to SyncMark.Syncing,
            SyncPhase.Offline to SyncMark.Offline,
            SyncPhase.Paused(SyncPause.WRITING_PAUSED) to SyncMark.Paused,
            SyncPhase.Paused(SyncPause.OTHER_ACCOUNT) to SyncMark.Paused,
            SyncPhase.Paused(SyncPause.APP_TOO_OLD) to SyncMark.UpdateNeeded,
            SyncPhase.Paused(SyncPause.EMAIL_NOT_CONFIRMED) to SyncMark.EmailNotConfirmed,
        )
        expected.forEach { (phase, mark) ->
            assertEquals(mark, syncMarkOf(account, phase, hasThingsToLookAt = false), "$phase")
        }
    }

    @Test
    fun `something to look at comes before every passing state, but not before what stops sync`() {
        val stops = setOf(SyncPhase.Paused(SyncPause.APP_TOO_OLD), SyncPhase.Paused(SyncPause.EMAIL_NOT_CONFIRMED))

        (phases - stops).forEach { phase ->
            assertEquals(SyncMark.ToLookAt, syncMarkOf(account, phase, hasThingsToLookAt = true), "$phase")
        }
        stops.forEach { phase ->
            assertEquals(syncMarkOf(account, phase, false), syncMarkOf(account, phase, hasThingsToLookAt = true), "$phase")
        }
    }

    @Test
    fun `an address which is not confirmed is said whatever sync does, only a too old app comes first`() {
        val tooOld = SyncPhase.Paused(SyncPause.APP_TOO_OLD)

        (phases - tooOld).forEach { phase ->
            assertEquals(SyncMark.EmailNotConfirmed, syncMarkOf(unconfirmed, phase, hasThingsToLookAt = true), "$phase")
        }
        assertEquals(SyncMark.UpdateNeeded, syncMarkOf(unconfirmed, tooOld, hasThingsToLookAt = true))
        val google = testAccount(provider = AccountProvider.Google, isEmailConfirmed = false)
        assertEquals(SyncMark.Synced, syncMarkOf(google, SyncPhase.Synced, hasThingsToLookAt = false))
    }

    @Test
    fun `unreadable notices never give synced`() {
        assertEquals(SyncMark.None, syncMarkOf(account, SyncPhase.Synced, hasThingsToLookAt = null))
        assertEquals(SyncMark.Offline, syncMarkOf(account, SyncPhase.Offline, hasThingsToLookAt = null))
    }
}

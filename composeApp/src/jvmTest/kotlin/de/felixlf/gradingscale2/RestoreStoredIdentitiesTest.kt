package de.felixlf.gradingscale2

import de.felixlf.gradingscale2.entities.release.AccountFeatures
import kotlin.test.Test
import kotlin.test.assertEquals

class RestoreStoredIdentitiesTest {
    private fun restored(isEnabled: Boolean): List<String> {
        val restored = mutableListOf<String>()
        restoreStoredIdentities(AccountFeatures(isEnabled), session = { restored += "session" }, account = { restored += "account" })
        return restored
    }

    @Test
    fun withTheReleaseSwitchOff_theStoredAccountIsLeftAlone() {
        assertEquals(listOf("session"), restored(isEnabled = false))
    }

    @Test
    fun withTheReleaseSwitchOn_bothAreRestored() {
        assertEquals(listOf("session", "account"), restored(isEnabled = true))
    }

    @Test
    fun aFailedSession_doesNotKeepTheAccountFromBeingRestored() {
        var account = 0

        restoreStoredIdentities(AccountFeatures(isEnabled = true), session = { error("no keychain") }, account = { account++ })

        assertEquals(1, account)
    }
}

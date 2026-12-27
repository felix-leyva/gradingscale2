package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class AccountProviderOfTest {
    @Test
    fun google_wins_and_an_unknown_provider_counts_as_password() {
        val expected = mapOf(
            listOf("firebase", "password", "google.com") to AccountProvider.Google,
            listOf("password", "apple.com", "google.com") to AccountProvider.Google,
            listOf("firebase", "password", "apple.com") to AccountProvider.Apple,
            listOf("firebase", "password") to AccountProvider.Password,
            listOf("facebook.com") to AccountProvider.Password,
            emptyList<String>() to AccountProvider.Password,
        )

        assertEquals(expected, expected.keys.associateWith(::accountProviderOf))
    }
}

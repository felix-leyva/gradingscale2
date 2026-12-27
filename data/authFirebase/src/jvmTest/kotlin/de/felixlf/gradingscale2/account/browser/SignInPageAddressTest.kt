package de.felixlf.gradingscale2.account.browser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("ktlint:standard:function-naming")
class SignInPageAddressTest {
    private fun page(webApp: String) = signInPageAddress(webApp)?.toString()

    @Test
    fun https_and_this_computer_are_accepted() {
        assertEquals("https://grades.school.test/desktop-signin", page("https://grades.school.test"))
        assertEquals("https://school.test:8443/grades/desktop-signin", page(" https://school.test:8443/grades/ "))
        assertEquals("http://127.0.0.1:8080/desktop-signin", page("http://127.0.0.1:8080"))
        assertEquals("http://localhost:8080/desktop-signin", page("http://localhost:8080/"))
    }

    @Test
    fun everything_else_offers_no_google_sign_in() {
        listOf(
            "",
            "   ",
            "grades.school.test",
            "https://",
            "http://grades.school.test",
            "http://127.0.0.1.school.test",
            "http://localhost.school.test",
            "http://localhost@school.test",
            "https://user@school.test",
            "https://school.test?a=b",
            "https://school.test#a",
            "ftp://school.test",
            "file:///tmp/page",
            "not an address",
        ).forEach { assertNull(page(it), it) }
    }
}

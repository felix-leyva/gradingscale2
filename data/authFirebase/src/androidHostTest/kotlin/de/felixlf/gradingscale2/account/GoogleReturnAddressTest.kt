package de.felixlf.gradingscale2.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GoogleReturnAddressTest {
    @Test
    fun the_page_lies_beside_the_web_app() {
        assertEquals("https://gradingscale2.web.app/google-return.html", googleReturnAddress("https://gradingscale2.web.app"))
        assertEquals("https://school.test/app/google-return.html", googleReturnAddress(" https://school.test/app/ "))
        assertEquals("http://localhost:8099/google-return.html", googleReturnAddress("http://localhost:8099"))
        assertEquals("http://127.0.0.1:8099/google-return.html", googleReturnAddress("http://127.0.0.1:8099/"))
    }

    @Test
    fun an_address_which_could_give_the_answer_to_others_is_none() {
        listOf(
            "",
            " ",
            "gradingscale2.web.app",
            "https://",
            "http://gradingscale2.web.app",
            "http://10.0.2.2:8099",
            "http://localhost.example.com",
            "ftp://localhost",
            "https://user@school.test",
            "https://school.test?a=b",
            "https://school.test#a",
            "https://school .test",
        ).forEach { assertNull(googleReturnAddress(it), it) }
    }
}

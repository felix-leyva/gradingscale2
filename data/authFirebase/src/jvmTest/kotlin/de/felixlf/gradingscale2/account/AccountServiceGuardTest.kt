package de.felixlf.gradingscale2.account

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Only the desktop module can be built in a test, so the sources of all four are read. */
class AccountServiceGuardTest {
    @Test
    fun `every platform puts the guard of the test accounts in front of its account service`() {
        val platforms = File("src").walk().filter { it.name.startsWith("authDi.") && it.extension == "kt" }
            .associate { it.name to it.readText().filterNot(Char::isWhitespace) }

        val guarded = platforms.filterValues(guard::containsMatchIn).keys

        assertEquals(setOf("authDi.android.kt", "authDi.desktop.kt", "authDi.ios.kt", "authDi.wasmJs.kt"), guarded)
    }

    /** The function builds the service, and its last call is the guard. */
    private val guard = Regex(
        """funprovideAccountService\(.*AccountService\(.*\)\.onlyTestAccounts\(\)}?internalactualfunauthPlatformModule""",
    )
}

package de.felixlf.gradingscale2.account

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * GitLive 2.7.0 answers `FirebaseAuth.android` and `.ios` with the default app's Auth, not the wrapped one, so account
 * calls made through them land in the anonymous session. Only a real app shows that, so the sources are read instead.
 */
class NativeAuthAccessorTest {

    @Test
    fun `no platform source imports GitLive's accessor of the native Auth`() {
        val sources = listOf("src/androidMain", "src/iosMain").flatMap(::kotlinSources)
        val offending = sources.filter { file -> file.readLines().any(forbidden::containsMatchIn) }

        assertEquals(emptyList(), offending.map(File::getPath))
    }

    private fun kotlinSources(root: String): List<File> {
        val sources = File(root).walk().filter { it.extension == "kt" }.toList()
        assertTrue(sources.isNotEmpty(), "No sources under $root")
        return sources
    }

    /** Also the wildcard and `import … as`, which bring the same accessor. */
    private val forbidden = Regex("""^import dev\.gitlive\.firebase\.auth\.(android|ios|\*)(\s|$)""")

    /** A patch of a device test must not reach a committed build. */
    @Test
    fun `the account app is not committed with an emulator`() {
        val source = File("src/androidMain/kotlin/de/felixlf/gradingscale2/account/AccountAuth.kt").readText()

        assertTrue("internal val accountAuthEmulator: AuthEmulator? = null" in source)
    }
}

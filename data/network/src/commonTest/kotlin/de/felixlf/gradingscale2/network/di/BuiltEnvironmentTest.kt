package de.felixlf.gradingscale2.network.di

import de.felixlf.gradingscale2.BuildBaseUrls
import de.felixlf.gradingscale2.BuildConfigs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What was compiled in, not what the build was asked for. CI builds with empty addresses, so this says something only in
 * a build that has them.
 */
class BuiltEnvironmentTest {
    /** The name of the database is the first part of its host; the emulator and `.invalid` are development too. */
    private val development = Regex("""https://[a-z0-9-]+-(test|dev)\..+|http://.+|https://[^/]+\.invalid/?""")

    @Test
    fun `the databases belong to the environment of the build`() {
        listOf(BuildBaseUrls.BASE_URL, BuildBaseUrls.SHARED_URL).filter { it.isNotEmpty() }.forEach { address ->
            assertEquals(BuildConfigs.IS_DEVELOPMENT, development.matches(address.lowercase()))
        }
    }
}

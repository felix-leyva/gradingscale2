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
        val sources = listOf("src/androidMain", "src/iosMain")
            .flatMap { root -> File(root).walk().filter { it.extension == "kt" }.toList() }
        val offending = sources.filter { file -> file.readLines().any { it.trim() in forbidden } }

        assertTrue(sources.any { it.name == "AccountAuth.kt" }, "The sources were not found")
        assertEquals(emptyList(), offending.map(File::getPath))
    }

    private val forbidden = setOf("import dev.gitlive.firebase.auth.android", "import dev.gitlive.firebase.auth.ios")
}

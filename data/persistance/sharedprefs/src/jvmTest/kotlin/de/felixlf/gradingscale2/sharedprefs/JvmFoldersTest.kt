package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.BuildConfigs
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains

class JvmFoldersTest {
    /** Literal, because the settings of the released app lie there. Run it with `-Pgradingscale.env=production` too. */
    @Test
    fun `every folder is that of this environment`() {
        val name = if (BuildConfigs.IS_DEVELOPMENT) "de.felixlf.gradingscale2.dev" else "de.felixlf.gradingscale2"
        val folders = listOf(Path.of(resolveJvmPreferencesDir()), Path.of(legacyJvmPreferencesDir()), jvmInstallationIdDir())

        folders.forEach { folder -> assertContains(folder.map { it.toString() }, name) }
    }
}

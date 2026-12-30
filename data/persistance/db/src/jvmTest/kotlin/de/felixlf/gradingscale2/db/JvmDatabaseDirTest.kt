package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.BuildConfigs
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains

class JvmDatabaseDirTest {
    private val setDir: String? = System.getProperty(PROPERTY)

    @AfterTest
    fun tearDown() {
        setDir?.let { System.setProperty(PROPERTY, it) }
    }

    /** Literal, because the data of the released app lies there. Run it with `-Pgradingscale.env=production` too. */
    @Test
    fun `the folder is that of this environment`() {
        System.clearProperty(PROPERTY)
        val name = if (BuildConfigs.IS_DEVELOPMENT) "de.felixlf.gradingscale2.dev" else "de.felixlf.gradingscale2"

        assertContains(Path.of(jvmDatabaseDir()).map { it.toString() }, name)
    }

    private companion object {
        const val PROPERTY = "gradingscale.db.dir"
    }
}

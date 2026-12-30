import kotlin.test.Test
import kotlin.test.assertEquals

class BuildEnvironmentTest {
    @Test
    fun `production keeps the names under which the data of the published app lies`() {
        listOf("de.felixlf.gradingscale", "de.felixlf.gradingscale2").forEach {
            assertEquals(it, BuildEnvironment.Production.nameOf(it))
        }
    }

    @Test
    fun `development has names of its own`() {
        assertEquals("de.felixlf.gradingscale.dev", BuildEnvironment.Development.nameOf("de.felixlf.gradingscale"))
        assertEquals("de.felixlf.gradingscale2.dev", BuildEnvironment.Development.nameOf("de.felixlf.gradingscale2"))
    }
}

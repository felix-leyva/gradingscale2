import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class GoogleReturnProblemsTest {
    private val name = "de.felixlf.gradingscale2.account.GoogleReturnActivity"

    private fun activity(enabled: String?, name: String = this.name) =
        """<activity android:name="$name" ${enabled?.let { """android:enabled="$it"""" }.orEmpty()} android:exported="true"/>"""

    private fun problems(hasAccounts: Boolean, vararg activities: String): List<String> {
        val manifest = File.createTempFile("AndroidManifest", ".xml")
        return try {
            manifest.writeText(
                """<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application>
                    ${activity("true", "de.felixlf.gradingscale2.MainActivity")}${activities.joinToString("")}
                </application></manifest>""",
            )
            googleReturnProblems(manifest, hasAccounts)
        } finally {
            manifest.delete()
        }
    }

    @Test
    fun `the Activity is on exactly in a build with accounts`() {
        assertEquals(emptyList(), problems(hasAccounts = false, activity("false")))
        assertEquals(emptyList(), problems(hasAccounts = true, activity("true")))

        assertEquals(listOf("android:enabled is \"true\", must be \"false\""), problems(hasAccounts = false, activity("true")))
        assertEquals(listOf("android:enabled is \"false\", must be \"true\""), problems(hasAccounts = true, activity("false")))
    }

    /** Android takes a missing value as "on", and a placeholder nobody replaced as anything. */
    @Test
    fun `a value which does not say so is wrong in both builds`() {
        listOf(null, "", "\${accountFeatures}", "@bool/accounts").forEach { enabled ->
            listOf(true, false).forEach { assertEquals(1, problems(it, activity(enabled)).size, "$enabled $it") }
        }
    }

    @Test
    fun `the Activity is there once`() {
        assertEquals(listOf("$name is there 0 times, must be once"), problems(hasAccounts = false))
        assertEquals(listOf("$name is there 0 times, must be once"), problems(hasAccounts = false, activity("false", "$name.Other")))
        assertEquals(listOf("$name is there 2 times, must be once"), problems(hasAccounts = false, activity("false"), activity("false")))
    }
}

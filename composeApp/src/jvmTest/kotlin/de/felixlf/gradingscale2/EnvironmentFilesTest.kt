package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Whatever hands out the app says that it is production, as nothing else makes a build one (#374). */
class EnvironmentFilesTest {
    private val production = "-Pgradingscale.env=production"
    private val releaseTask = Regex(":(publishReleaseBundle|bundleRelease|wasmJsBrowserDistribution|printConveyorConfig)\\b")

    @Test
    fun `every release command names production`() {
        val expectedCommands = mapOf(
            ".github/workflows/android-release.yml" to 2,
            "androidApp/RELEASING.md" to 3,
            "build-wasmjs.sh" to 1,
            "conveyor.conf" to 1,
        )

        expectedCommands.forEach { (path, count) ->
            val commands = lines(path).filter { "./gradlew" in it && releaseTask.containsMatchIn(it) }
            assertEquals(count, commands.size, path)
            commands.forEach { assertTrue(production in it, "$path: $it") }
        }
    }

    @Test
    fun `the script that deploys the web app builds production`() {
        val command = text("build-wasmjs.main.kts").substringAfter("gradleCommand = ProcessBuilder(").substringBefore(")")

        assertTrue("wasmJsBrowserDistribution" in command && "\"$production\"" in command)
    }

    @Test
    fun `the image takes only a production build`() {
        val check = lines("docker/Dockerfile").indexOfFirst { "grep -qx production" in it && "environment.txt" in it }

        assertTrue(check > lines("docker/Dockerfile").indexOfFirst { it.startsWith("COPY wasmjs-app") })
    }

    @Test
    fun `CI is a development build and checks that releases are refused`() {
        val commands = lines(".github/workflows/gradle.yml").filterNot { it.trimStart().startsWith("#") }

        assertTrue(commands.none { "gradingscale.env" in it })
        assertTrue(commands.any { "gradlew" in it && "-m)" in it })
        assertTrue(commands.any { "grep" in it && ":requireProductionEnvironment SKIPPED" in it })
        assertTrue(commands.any { "-p build-logic test" in it })
    }

    @Test
    fun `Xcode builds development in Debug and production in Release`() {
        val configurations = project.substringAfter("Begin XCBuildConfiguration section").split("isa = XCBuildConfiguration;")
            .filter { "baseConfigurationReference" in it }
            .associate { it.substringAfter("name = ").substringBefore(";") to it.substringAfter("/* ").substringBefore(" */") }

        assertEquals(mapOf("Debug" to "Development.xcconfig", "Release" to "Production.xcconfig"), configurations)
        assertEquals("development", settings("Development.xcconfig")["GRADINGSCALE_ENV"])
        assertEquals("production", settings("Production.xcconfig")["GRADINGSCALE_ENV"])
    }

    /** Literal, because an iPhone keeps the data under the id. */
    @Test
    fun `the iOS release keeps its id and name`() {
        val release = settings("Config.xcconfig") + settings("Production.xcconfig")

        assertEquals("de.felixlf.gradingscale2.GradingScale2", release["BUNDLE_ID"])
        assertEquals("GradingScale2", release["APP_NAME"])
        assertEquals("de.felixlf.gradingscale2.GradingScale2.dev", settings("Development.xcconfig")["BUNDLE_ID"])
        assertTrue(listOf("Development", "Production").all { "#include \"Config.xcconfig\"" in lines("$XCCONFIGS/$it.xcconfig") })
    }

    @Test
    fun `the Xcode phases know the environment`() {
        val scripts = project.lines().filter { "shellScript = " in it }

        assertTrue("-Pgradingscale.env=\$GRADINGSCALE_ENV" in scripts.single { "embedAndSignAppleFramework" in it })
        val sentry = scripts.single { "sentry-cli" in it }
        assertTrue("!= production ]; then\\n    exit 0" in sentry.substringBefore("sentry-cli"))
        assertEquals(1, scripts.count { "copy-firebase-file.sh" in it })
        // As a resource the production file would be in every build.
        assertTrue("GoogleService-Info.plist in Resources" !in project)
    }

    private val project get() = text("iosApp/iosApp.xcodeproj/project.pbxproj")

    private fun settings(file: String): Map<String, String> = lines("$XCCONFIGS/$file")
        .filter { "=" in it && !it.startsWith("//") }
        .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }

    private fun text(path: String) = File("..", path).readText()

    private fun lines(path: String) = text(path).lines()

    private companion object {
        const val XCCONFIGS = "iosApp/Configuration"
    }
}

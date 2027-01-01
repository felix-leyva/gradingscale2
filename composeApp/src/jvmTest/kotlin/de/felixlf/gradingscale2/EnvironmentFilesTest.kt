package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Whatever hands out the app says that it is production, as nothing else makes a build one (#374). */
class EnvironmentFilesTest {
    private val production = "-Pgradingscale.env=production"
    private val accounts = "-Pgradingscale.accountFeatures=true"
    private val releaseTask = Regex(":(publishReleaseBundle|bundleRelease|wasmJsBrowserDistribution|printConveyorConfig)\\b")

    @Test
    fun `every release command names production`() {
        val expectedCommands = mapOf(
            ".github/workflows/android-release.yml" to 2,
            "androidApp/RELEASING.md" to 3,
            "build-wasmjs.sh" to 1,
            "docker/DEPLOYMENT.md" to 1,
            "conveyor.conf" to 1,
        )

        expectedCommands.forEach { (path, count) ->
            val commands = releaseCommands(path)
            assertEquals(count, commands.size, path)
            commands.forEach { assertTrue(production in it, "$path: $it") }
        }
    }

    /** The switch is off unless a command says so (#225). Windows and macOS cannot keep an account's keys yet (#161). */
    @Test
    fun `Android and the web are released with accounts and the desktop without`() {
        listOf(".github/workflows/android-release.yml", "androidApp/RELEASING.md", "build-wasmjs.sh", "docker/DEPLOYMENT.md")
            .flatMap(::releaseCommands)
            .forEach { assertTrue(accounts in it, it) }
        assertTrue("\"$accounts\"" in webDeployCommand)
        assertTrue("accountFeatures" !in text("conveyor.conf"))
    }

    /** `publishReleaseBundle` depends on the check, a bundle does not, and somebody may upload it by hand. */
    @Test
    fun `a bundle for Play is checked`() {
        val bundles = listOf(".github/workflows/android-release.yml", "androidApp/RELEASING.md")
            .flatMap(::releaseCommands).filter { ":androidApp:bundleRelease" in it }

        assertEquals(2, bundles.size)
        bundles.forEach { assertTrue(":androidApp:verifyPublication " in it, it) }
    }

    @Test
    fun `the Android workflow hands over the addresses of the accounts and asks for them`() {
        val workflow = text(".github/workflows/android-release.yml")
        val jobVariables = workflow.substringAfter("\n    env:\n").substringBefore("\n    steps:").lines().map { it.trim() }
        val required = workflow.substringAfter("for name in \\").substringBefore("; do").split("\\").map { it.trim() }

        listOf("GRADINGSCALE_SHARED_URL", "GRADINGSCALE_WEB_APP_URL").forEach { name ->
            assertTrue("$name: \${{ secrets.$name }}" in jobVariables, name)
            assertTrue(name in required, name)
        }
    }

    @Test
    fun `the script that deploys the web app builds production`() {
        assertTrue("wasmJsBrowserDistribution" in webDeployCommand && "\"$production\"" in webDeployCommand)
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

    private val webDeployCommand
        get() = text("build-wasmjs.main.kts").substringAfter("gradleCommand = ProcessBuilder(").substringBefore(")")

    private fun releaseCommands(path: String) =
        lines(path).filter { "./gradlew" in it && releaseTask.containsMatchIn(it) }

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

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IsReleaseTaskTest {
    @Test
    fun `what makes something to hand out`() {
        val formats = listOf("AppImage", "Deb", "Rpm", "Dmg", "Pkg", "Exe", "Msi")
        val installers = formats.flatMap { listOf("package$it", "packageRelease$it", "notarize$it", "notarizeRelease$it") }

        (
            installers + listOf(
                "preReleaseBuild",
                "publishReleaseBundle",
                "publishBundle",
                "promoteReleaseArtifact",
                "uploadReleasePrivateBundle",
                "uploadSentryProguardMappingsRelease",
                "packageReleaseUberJarForCurrentOS",
                "createDistributable",
                "createReleaseDistributable",
                "printConveyorConfig",
                "writeConveyorConfig",
                "compileProductionExecutableKotlinWasmJs",
                "linkReleaseFrameworkIosArm64",
                "linkReleaseFrameworkIosSimulatorArm64",
            )
            ).forEach { assertTrue(isReleaseTask(it), it) }
    }

    @Test
    fun `what development needs`() {
        listOf(
            "packageUberJarForCurrentOS",
            "wasmJsPackageJson",
            "assembleDebug",
            "installDebug",
            "compileKotlinIosArm64",
            "linkDebugFrameworkIosArm64",
            "packageDebug",
            "packageDebugResources",
            "createDebugApkListingFileRedirect",
            "preDebugBuild",
            "preBuild",
            "run",
            "compileDevelopmentExecutableKotlinWasmJs",
            "wasmJsBrowserDevelopmentExecutableDistribution",
            "requireProductionEnvironment",
        ).forEach { assertFalse(isReleaseTask(it), it) }
    }
}

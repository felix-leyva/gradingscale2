private const val INSTALLERS = "AppImage|Deb|Rpm|Dmg|Pkg|Exe|Msi"

private val releaseTasks = listOf(
    // Android: everything of the release variant, Play, internal app sharing, Sentry mappings
    Regex("preReleaseBuild"),
    Regex("(publish|promote|upload).*"),
    // Desktop. The formats are spelled out because `package.*` would catch Android's packageDebug.
    Regex("create(Release)?Distributable"),
    Regex("(package|notarize)(Release)?($INSTALLERS)"),
    Regex("packageReleaseUberJarForCurrentOS"),
    Regex("(print|write)ConveyorConfig"),
    // Web: the production webpack and wasmJsBrowserDistribution need it
    Regex("compileProductionExecutableKotlinWasmJs"),
    // iOS: an Xcode archive builds Release
    Regex("linkRelease.*"),
)

/**
 * Which tasks make something to hand out. By name, because Android and Compose add their tasks late. A renamed task is
 * not seen here: CI checks the real task graph.
 */
internal fun isReleaseTask(taskName: String): Boolean = releaseTasks.any { it.matches(taskName) }

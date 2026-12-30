import org.gradle.api.Project

internal const val ENVIRONMENT_PROPERTY = "gradingscale.env"

/**
 * Production counts only from the command line: a line left in a gradle.properties file or in the shell would turn
 * every later build into production. [anySource] is there only to refuse that with a message instead of ignoring it.
 */
internal fun buildEnvironmentOf(commandLine: String?, anySource: String?): BuildEnvironment {
    val name = commandLine ?: anySource ?: return BuildEnvironment.Development
    val environment = requireNotNull(BuildEnvironment.entries.find { it.gradleName == name }) {
        "$ENVIRONMENT_PROPERTY must be development or production"
    }
    require(environment == BuildEnvironment.Development || commandLine != null) {
        "Production is never set in a file or a variable: pass -P$ENVIRONMENT_PROPERTY=production on the command line"
    }
    return environment
}

/** The environment of this build: development, unless the command line says `-Pgradingscale.env=production`. */
fun Project.buildEnvironment(): BuildEnvironment = buildEnvironmentOf(
    commandLine = gradle.startParameter.projectProperties[ENVIRONMENT_PROPERTY],
    anySource = providers.gradleProperty(ENVIRONMENT_PROPERTY).orNull,
)

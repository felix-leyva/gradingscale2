import org.gradle.api.Project

/** The release switch (#225): on only if the build is run with `-Pgradingscale.accountFeatures=true`. */
fun Project.hasAccountFeatures(): Boolean =
    providers.gradleProperty("gradingscale.accountFeatures").orNull.toBoolean()

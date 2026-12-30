plugins {
    id("io.sentry.android.gradle")
}

val sentryOrg = System.getenv("SENTRY_ORG")?.takeIf { it.isNotBlank() }
val sentryProject = System.getenv("SENTRY_PROJECT_NAME")?.takeIf { it.isNotBlank() }
val sentryToken = System.getenv("SENTRY_AUTH_TOKEN")?.takeIf { it.isNotBlank() }
val uploadOverride = providers.gradleProperty("gradingscale.uploadSentryMapping").orNull?.toBooleanStrictOrNull()
val hasCredentials = sentryOrg != null && sentryProject != null && sentryToken != null

sentry {
    // Prevent Sentry dependencies from being included in the Android app through the AGP (KMP plugin provides SDK).
    autoInstallation {
        enabled.set(false)
    }
    // Avoid bytecode instrumentation beyond R8 mapping generation/upload.
    tracingInstrumentation {
        enabled.set(false)
    }
    telemetry.set(false)
    includeProguardMapping.set(true)
    // Nobody outside sees a crash of a development build.
    autoUploadProguardMapping.set(buildEnvironment() == BuildEnvironment.Production && (uploadOverride ?: hasCredentials))

    sentryOrg?.let { org.set(it) }
    sentryProject?.let { projectName.set(it) }
    sentryToken?.let { authToken.set(it) }
}

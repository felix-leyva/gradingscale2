package de.felixlf.gradingscale2

import GradingScale2.data.diagnostics.BuildConfig
import de.felixlf.gradingscale2.entities.network.DiagnosticsProvider
import io.sentry.kotlin.multiplatform.Sentry
import io.sentry.kotlin.multiplatform.SentryOptions

internal class CommonDiagnosticsProviderImpl : DiagnosticsProvider {
    override suspend fun initDiagnostics() {
        initDiagnostics(BuildConfig.SENTRY_DSN) { Sentry.init(::configure) }
    }

    /** A development build may have no address to report to. */
    fun initDiagnostics(dsn: String, startSentry: () -> Unit) {
        if (dsn.isNotBlank()) startSentry()
    }

    fun configure(options: SentryOptions) {
        options.dsn = BuildConfig.SENTRY_DSN
        // The KMP SDK writes its options over the platform defaults: without a release here there is none,
        // and Sentry starts no session (#305).
        options.release = sentryRelease()
        options.environment = sentryEnvironment(BuildConfigs.IS_DEVELOPMENT)
        options.sendDefaultPii = false
        options.attachViewHierarchy = true
    }
}

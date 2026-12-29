package de.felixlf.gradingscale2

import GradingScale2.data.diagnostics.BuildConfig
import de.felixlf.gradingscale2.entities.network.DiagnosticsProvider
import io.sentry.kotlin.multiplatform.Sentry
import io.sentry.kotlin.multiplatform.SentryOptions

internal class CommonDiagnosticsProviderImpl : DiagnosticsProvider {
    override suspend fun initDiagnostics() {
        Sentry.init(::configure)
    }

    fun configure(options: SentryOptions) {
        options.dsn = BuildConfig.SENTRY_DSN
        // The KMP SDK writes its options over the platform defaults: without a release here there is none,
        // and Sentry starts no session (#305).
        options.release = sentryRelease()
        options.sendDefaultPii = false
        options.attachViewHierarchy = true
    }
}

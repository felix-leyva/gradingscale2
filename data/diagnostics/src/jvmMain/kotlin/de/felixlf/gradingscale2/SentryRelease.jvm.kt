package de.felixlf.gradingscale2

import GradingScale2.data.diagnostics.BuildConfig

internal actual fun sentryRelease(): String? = BuildConfig.DESKTOP_RELEASE

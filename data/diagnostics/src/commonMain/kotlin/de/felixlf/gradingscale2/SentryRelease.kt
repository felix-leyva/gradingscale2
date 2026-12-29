package de.felixlf.gradingscale2

/** Each platform counts its own versions, so each names its own release. Null where Sentry does not run. */
internal expect fun sentryRelease(): String?

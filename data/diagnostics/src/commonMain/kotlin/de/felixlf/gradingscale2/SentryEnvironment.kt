package de.felixlf.gradingscale2

/** Keeps the crashes of development builds out of the ones of the teachers. */
internal fun sentryEnvironment(isDevelopment: Boolean): String = if (isDevelopment) "development" else "production"

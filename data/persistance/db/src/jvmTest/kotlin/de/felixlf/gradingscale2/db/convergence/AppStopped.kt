package de.felixlf.gradingscale2.db.convergence

/** The app is killed at a request. Not a cancellation: the engine lets one pass on purpose, and a test would not notice a leak. */
internal class AppStopped : RuntimeException("The app was stopped at a request")

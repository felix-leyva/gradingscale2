package de.felixlf.gradingscale2.anonymous

/** Only the server code or exception type: the provider logs the throwable. */
internal class AnonymousAuthException(code: String) : Exception(code)

package de.felixlf.gradingscale2.account.browser

internal fun interface CommandRunner {
    /** Whether the command took over: it succeeded or is still running. */
    fun run(command: List<String>, environment: Map<String, String>): Boolean
}

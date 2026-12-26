package de.felixlf.gradingscale2.secrets

internal fun interface CommandRunner {
    /** Null when the program could not be run or did not finish in time. */
    fun run(command: List<String>, stdin: String?): CommandResult?
}

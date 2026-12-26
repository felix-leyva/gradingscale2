package de.felixlf.gradingscale2.secrets

/** Not a data class: stdout can hold the key and must not show up in toString(). */
internal class CommandResult(
    val exitCode: Int,
    val stdout: String,
)

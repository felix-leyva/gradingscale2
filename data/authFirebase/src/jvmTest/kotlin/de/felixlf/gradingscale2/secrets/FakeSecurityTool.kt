package de.felixlf.gradingscale2.secrets

/** Behaves like `/usr/bin/security` with one keychain item and records how it was called. */
internal class FakeSecurityTool(var item: String? = null) : CommandRunner {
    val commands = mutableListOf<List<String>>()
    val inputs = mutableListOf<String>()

    override fun run(command: List<String>, stdin: String?): CommandResult {
        commands += command
        if (stdin != null) {
            inputs += stdin
            item = stdin.trim().substringAfterLast(' ')
            return CommandResult(exitCode = 0, stdout = "")
        }
        val stored = item ?: return CommandResult(exitCode = 44, stdout = "")
        return CommandResult(exitCode = 0, stdout = "$stored\n")
    }
}

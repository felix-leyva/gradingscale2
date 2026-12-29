package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import java.util.concurrent.TimeUnit

/** No shell is involved. */
internal class ProcessCommandRunner : CommandRunner {
    override fun run(command: List<String>, environment: Map<String, String>): Boolean = Either.catch {
        val builder = ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
        builder.environment().putAll(environment)
        val process = builder.start()
        // A command which is still running is waiting for the browser it started.
        !process.waitFor(COMMAND_SECONDS, TimeUnit.SECONDS) || process.exitValue() == 0
    }.getOrNull() == true

    private companion object {
        const val COMMAND_SECONDS = 3L
    }
}

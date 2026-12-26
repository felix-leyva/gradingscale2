package de.felixlf.gradingscale2.secrets

import arrow.core.Either
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** For short commands with little output: stdout is read after the program ended. */
internal class ProcessCommandRunner(private val timeout: Duration = 4.seconds) : CommandRunner {
    override fun run(command: List<String>, stdin: String?): CommandResult? =
        Either.catch { execute(command, stdin) }.getOrNull()

    private fun execute(command: List<String>, stdin: String?): CommandResult? {
        val process = ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        return try {
            process.outputStream.use { input -> stdin?.let { input.write(it.encodeToByteArray()) } }
            if (process.waitFor(timeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)) {
                CommandResult(process.exitValue(), process.inputStream.bufferedReader().readText())
            } else {
                null
            }
        } finally {
            process.destroyForcibly()
        }
    }
}

package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import java.awt.Desktop
import java.net.URI
import java.util.concurrent.TimeUnit

/** AWT first, then the system's own command: AWT cannot browse on some Linux desktops. No shell is involved. */
internal class DesktopBrowserOpener : BrowserOpener {
    override fun open(address: URI): Boolean = openWithAwt(address) || openWithCommand(address)

    private fun openWithAwt(address: URI): Boolean = Either.catch {
        val isSupported = Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)
        if (isSupported) Desktop.getDesktop().browse(address)
        isSupported
    }.getOrNull() == true

    private fun openWithCommand(address: URI): Boolean = Either.catch {
        val process = ProcessBuilder(commandFor(System.getProperty("os.name").orEmpty()) + address.toString())
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        // A command which is still running is waiting for the browser it started.
        !process.waitFor(COMMAND_SECONDS, TimeUnit.SECONDS) || process.exitValue() == 0
    }.getOrNull() == true

    private fun commandFor(system: String): List<String> = when {
        system.startsWith("Mac") -> listOf("open")
        system.startsWith("Windows") -> listOf("rundll32", "url.dll,FileProtocolHandler")
        else -> listOf("xdg-open")
    }

    private companion object {
        const val COMMAND_SECONDS = 3L
    }
}

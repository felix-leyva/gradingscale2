package de.felixlf.gradingscale2.account.browser

import java.net.URI

/**
 * On GNOME the launch is announced first and the system's command gets the id: AWT passes an id of its own which the desktop
 * does not know, so an open Chrome stays behind the app (#248). Otherwise AWT first, then the command: AWT cannot browse on
 * some Linux desktops.
 */
internal class DesktopBrowserOpener(
    private val system: String = System.getProperty("os.name").orEmpty(),
    private val desktop: String = System.getenv("XDG_CURRENT_DESKTOP").orEmpty(),
    private val announcer: LaunchAnnouncer = X11LaunchAnnouncer(),
    private val commands: CommandRunner = ProcessCommandRunner(),
    private val awt: BrowserOpener = AwtBrowserOpener(),
) : BrowserOpener {
    private val isMac = system.startsWith("Mac")
    private val isWindows = system.startsWith("Windows")

    // Only where the problem is: old xdg-open versions report success on Plasma 6 without opening anything.
    private val isGnome = !isMac && !isWindows && "GNOME" in desktop.split(':')

    override fun open(address: URI): Boolean = openAnnounced(address) || awt.open(address) || commands.run(commandFor(address), emptyMap())

    private fun openAnnounced(address: URI): Boolean {
        if (!isGnome) return false
        val id = announcer.announce() ?: return false
        return commands.run(commandFor(address), mapOf("DESKTOP_STARTUP_ID" to id, "XDG_ACTIVATION_TOKEN" to id))
    }

    private fun commandFor(address: URI): List<String> = when {
        isMac -> listOf("open")
        isWindows -> listOf("rundll32", "url.dll,FileProtocolHandler")
        else -> listOf("xdg-open")
    } + address.toString()
}

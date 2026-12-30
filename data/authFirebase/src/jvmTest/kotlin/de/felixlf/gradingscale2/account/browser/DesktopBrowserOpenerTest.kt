package de.felixlf.gradingscale2.account.browser

import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopBrowserOpenerTest {
    private val address = URI("https://app.example/desktop-signin#port=1&state=a")
    private val calls = mutableListOf<String>()

    private fun createSUT(
        system: String = "Linux",
        desktop: String = "ubuntu:GNOME",
        id: String? = "launch_TIME7",
        commandWorks: Boolean = true,
        awtWorks: Boolean = true,
    ) = DesktopBrowserOpener(
        system = system,
        desktop = desktop,
        announcer = {
            calls += "announce"
            id
        },
        commands = { command, environment ->
            calls += "run ${command.joinToString(" ")} $environment"
            commandWorks
        },
        awt = {
            calls += "awt $it"
            awtWorks
        },
    )

    @Test
    fun gnomeHandsTheAnnouncedIdToTheSystemCommand() {
        assertTrue(createSUT().open(address))

        val environment = "{DESKTOP_STARTUP_ID=launch_TIME7, XDG_ACTIVATION_TOKEN=launch_TIME7}"
        assertEquals(listOf("announce", "run xdg-open $address $environment"), calls)
    }

    @Test
    fun withoutAnAnnouncementAwtOpensIt() {
        assertTrue(createSUT(id = null).open(address))

        assertEquals(listOf("announce", "awt $address"), calls)
    }

    @Test
    fun aFailedSystemCommandLeavesAwtToOpenIt() {
        assertTrue(createSUT(commandWorks = false).open(address))

        assertEquals("awt $address", calls.last())
    }

    @Test
    fun otherLinuxDesktopsAnnounceNothing() {
        assertTrue(createSUT(desktop = "KDE").open(address))
        assertTrue(createSUT(desktop = "").open(address))

        assertEquals(listOf("awt $address", "awt $address"), calls)
    }

    @Test
    fun macAndWindowsAnnounceNothing() {
        assertTrue(createSUT(system = "Mac OS X").open(address))
        assertTrue(createSUT(system = "Windows 11").open(address))

        assertEquals(listOf("awt $address", "awt $address"), calls)
    }

    @Test
    fun withoutAwtEverySystemUsesItsOwnCommand() {
        createSUT(system = "Mac OS X", awtWorks = false).open(address)
        createSUT(system = "Windows 11", awtWorks = false).open(address)
        createSUT(id = null, awtWorks = false).open(address)

        assertEquals(
            listOf("run open $address {}", "run rundll32 url.dll,FileProtocolHandler $address {}", "run xdg-open $address {}"),
            calls.filter { it.startsWith("run") },
        )
    }

    @Test
    fun saysSoWhenNothingCanOpenIt() {
        assertFalse(createSUT(commandWorks = false, awtWorks = false).open(address))
    }
}

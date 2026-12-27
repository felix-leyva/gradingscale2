package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopOwnDeviceTest {
    @Test
    fun it_names_the_system_of_this_computer() {
        val described = DesktopOwnDevice().describe()
        assertEquals(DeviceKind.Computer, described.kind)
        assertTrue(described.name in setOf("Windows", "Mac", "Linux"), "a system and not a host")
    }
}

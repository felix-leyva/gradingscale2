package de.felixlf.gradingscale2.entities.sync

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DeviceEntryEncoderTest {
    @Test
    fun theBodyReplacesTheWholeEntryAndNothingElse() {
        assertEquals(
            """{"meta/devices/d1":{"name":"Pixel 8","kind":"phone","lastSeen":{".sv":"timestamp"}}}""",
            DeviceEntryEncoder.body("d1", DeviceDescription("Pixel 8", DeviceKind.Phone)),
        )
        assertEquals(
            """{"meta/devices/d1":{"kind":"browser","lastSeen":{".sv":"timestamp"}}}""",
            DeviceEntryEncoder.body("d1", DeviceDescription(null, DeviceKind.Browser)),
        )
    }

    @Test
    fun theNamesOfTheKindsStayAsTheyAreOnTheServer() {
        assertEquals(listOf("phone", "tablet", "computer", "browser"), DeviceKind.entries.map { it.wireName })
    }

    @Test
    fun anIdWhichIsNoKeyIsRefused() {
        listOf("12", "a/b").forEach { id ->
            assertFailsWith<IllegalArgumentException> { DeviceEntryEncoder.body(id, DeviceDescription(null, DeviceKind.Phone)) }
        }
    }
}

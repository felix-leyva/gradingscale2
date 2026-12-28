package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.entities.sync.requireSyncDeviceId
import kotlin.test.Test
import kotlin.test.assertEquals

class NewDeviceIdTest {
    /** A take-over with an id the server cannot hold would fail every time. */
    @Test
    fun aNewDeviceId_isUsableAndNeverTheSame() {
        val ids = List(100) { newDeviceId() }

        ids.forEach(::requireSyncDeviceId)
        assertEquals(ids.size, ids.toSet().size)
    }
}

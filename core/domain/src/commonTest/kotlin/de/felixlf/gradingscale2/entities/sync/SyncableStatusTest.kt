package de.felixlf.gradingscale2.entities.sync

import kotlin.test.Test
import kotlin.test.assertEquals

class SyncableStatusTest {

    /** Spelled out, because databases on devices hold these texts. */
    @Test
    fun stored_names_do_not_change() {
        assertEquals(
            listOf("PENDING", "SENDING", "SENT", "UNKNOWN", "CONFIRMED", "FAILED", "DISCARDED", "OLD_COPY"),
            SyncableStatus.entries.map { it.name },
        )
    }
}

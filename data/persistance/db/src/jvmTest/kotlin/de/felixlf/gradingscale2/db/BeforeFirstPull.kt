package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import kotlin.test.assertEquals

/** Stops a new device between the take-over and its first pull, for what another device sends in that time. */
internal object BeforeFirstPull {
    /** The device belongs to the account now, and has not read what is in it. */
    suspend fun SetupDevice.combineWithoutPull() {
        openApp(withSync = false)
        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        pass()
        assertEquals("uid-1", ownerUid())
        assertEquals("0", world.driver.value("SELECT cursor FROM sync_state") ?: "0", "no pull yet")
        killApp()
    }

    /** The first pull comes with the first start after the take-over. */
    suspend fun SetupDevice.startApp() {
        openApp()
        settle()
    }
}

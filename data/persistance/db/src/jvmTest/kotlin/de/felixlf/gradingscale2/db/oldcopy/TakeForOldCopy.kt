package de.felixlf.gradingscale2.db.oldcopy

import arrow.core.getOrElse
import de.felixlf.gradingscale2.db.SyncWorld
import kotlin.test.fail

/** The reset of an old copy (#117), whether the data is one or not. */
internal suspend fun SyncWorld.takeForOldCopy() {
    val installation = installation.getOrElse { fail("The marker cannot be read") }
    inStore {
        changes.setAsOldCopy()
        state.beginOldCopy(nextDeviceId(), installation)
    }
}

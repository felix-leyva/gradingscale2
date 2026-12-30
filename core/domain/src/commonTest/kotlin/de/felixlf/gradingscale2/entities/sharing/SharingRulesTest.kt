package de.felixlf.gradingscale2.entities.sharing

import kotlin.test.Test
import kotlin.test.assertEquals

class SharingRulesTest {
    private val current = SharingRules.VERSION

    @Test
    fun nothingAcceptedIsAskedFor_andNothingHasChangedForIt() {
        assertEquals(false, SharingRules.isAccepted(null))
        assertEquals(false, SharingRules.hasChangedSince(null))
    }

    @Test
    fun anOlderVersionIsAskedForAgain_asChanged() {
        assertEquals(false, SharingRules.isAccepted(current - 1))
        assertEquals(true, SharingRules.hasChangedSince(current - 1))
    }

    @Test
    fun theCurrentVersionAndANewerOneAreAccepted() {
        listOf(current, current + 1).forEach { version ->
            assertEquals(true, SharingRules.isAccepted(version), "version $version")
            assertEquals(false, SharingRules.hasChangedSince(version), "version $version")
        }
    }
}

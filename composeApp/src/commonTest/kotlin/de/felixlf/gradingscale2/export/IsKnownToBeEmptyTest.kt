package de.felixlf.gradingscale2.export

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IsKnownToBeEmptyTest {
    @Test
    fun onlyAKnownSizeOfZero_isEmpty() {
        assertTrue(isKnownToBeEmpty(0L))
        assertFalse(isKnownToBeEmpty(1L))
        // Some providers answer so when they do not know.
        assertFalse(isKnownToBeEmpty(-1L))
        assertFalse(isKnownToBeEmpty(null))
    }
}

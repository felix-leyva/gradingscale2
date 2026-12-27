package de.felixlf.gradingscale2.webmigration

import arrow.core.None
import arrow.core.Some
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LegacyWebCopiesTest {
    private val stored = mutableMapOf("settings" to "1", "scales_corrupt_3" to "2", "scales" to "3", "rubrics" to "4")
    private var rejected: String? = null

    private val copies = LegacyWebCopies(listOf("scales", "scales_corrupt", "rubrics")) { key ->
        check(key != rejected) { "storage is not available" }
        stored.remove(key)
    }

    @Test
    fun only_the_named_keys_are_removed_and_missing_ones_are_fine() = runTest {
        repeat(2) {
            assertEquals(Some(Unit), copies.remove())
            assertEquals(setOf("settings", "scales_corrupt_3"), stored.keys)
        }
    }

    @Test
    fun a_key_that_fails_does_not_keep_the_others_and_is_removed_by_the_next_try() = runTest {
        rejected = "scales"
        assertEquals(None, copies.remove())
        assertEquals(setOf("settings", "scales_corrupt_3", "scales"), stored.keys)

        rejected = null
        assertEquals(Some(Unit), copies.remove())
        assertEquals(setOf("settings", "scales_corrupt_3"), stored.keys)
    }
}

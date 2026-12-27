package de.felixlf.gradingscale2.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class OwnEntryRuleTest {
    private val lastTry = Instant.fromEpochSeconds(1_800_000_000)

    @Test
    fun a_process_that_has_not_tried_is_due() = assertEquals(true, OwnEntryRule.isDue(lastTry = null, now = lastTry))

    @Test
    fun an_entry_is_due_an_hour_after_the_last_try_or_when_the_clock_went_back() = assertEquals(
        listOf(false, false, true, true, true, true),
        listOf(Duration.ZERO, 1.hours - 1.milliseconds, 1.hours, 2.days, (-1).milliseconds, (-2).days)
            .map { OwnEntryRule.isDue(lastTry, now = lastTry + it) },
    )
}

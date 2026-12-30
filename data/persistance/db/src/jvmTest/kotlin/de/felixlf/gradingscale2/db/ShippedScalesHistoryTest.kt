package de.felixlf.gradingscale2.db

import kotlin.test.Test
import kotlin.test.assertEquals

/** What may change in the files of `:core:ui`: a released scale is shipped or retired, always with its old ids and values (#391). */
class ShippedScalesHistoryTest {
    private val released = ReleasedGradeScales.withFixedIds.associateBy { it.id }
    private val shipped = ReleasedGradeScales.shipped.associateBy { it.id }
    private val retired = ReleasedGradeScales.retired.associateBy { it.id }

    @Test
    fun every_id_is_used_once_and_only_new_ones_were_added() {
        val ids = (ReleasedGradeScales.shipped + ReleasedGradeScales.retired).map { it.id }

        assertEquals((0..10).map { "builtin-$it" }.sorted(), ids.sorted())
        assertEquals(listOf("builtin-0", "builtin-2", "builtin-3", "builtin-4", "builtin-5"), retired.keys.sorted())
        assertEquals(setOf("builtin-10"), shipped.keys + retired.keys - released.keys)
    }

    @Test
    fun released_scales_are_as_they_were() {
        assertEquals(released, (shipped + retired).filterKeys { it in released.keys })
    }

    @Test
    fun the_new_ihk_scale_differs_from_the_old_one_only_where_it_was_wrong() {
        val old = released.getValue("builtin-2")
        val new = shipped.getValue("builtin-10")

        assertEquals("IHK", old.name)
        assertEquals(old.name, new.name)
        assertEquals(old.grades.indices.map { "builtin-10-$it" }, new.grades.map { it.uuid })
        assertEquals(
            listOf(15, 16, 18, 20, 25, 26, 28, 29, 30, 32, 33, 35, 36, 37, 38, 39, 45, 46, 47, 48, 49, 50),
            old.grades.indices.filter { old.grades[it].percentage != new.grades[it].percentage },
        )
        assertEquals(old.grades.map { it.name }.dropLast(1), new.grades.map { it.name }.dropLast(1))
        assertEquals("6.0" to "6,0", old.grades.last().name to new.grades.last().name)
    }
}

package de.felixlf.gradingscale2.entities.features.classes.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JoinWithAndTest {
    @Test
    fun parts_noneOrOneName_null() {
        assertNull(JoinWithAnd.parts(emptyList()))
        assertNull(JoinWithAnd.parts(listOf("9b")))
    }

    @Test
    fun parts_twoNames_headAndLast() {
        assertEquals(JoinWithAnd.Parts("9b", "Spanish club"), JoinWithAnd.parts(listOf("9b", "Spanish club")))
    }

    @Test
    fun parts_threeNames_commaJoinedHead() {
        assertEquals(JoinWithAnd.Parts("9a, 9b", "Spanish club"), JoinWithAnd.parts(listOf("9a", "9b", "Spanish club")))
    }

    @Test
    fun parts_keepsOrder_neverSorts() {
        assertEquals(JoinWithAnd.Parts("Spanish club, 9b", "9a"), JoinWithAnd.parts(listOf("Spanish club", "9b", "9a")))
    }
}

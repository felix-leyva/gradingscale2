package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlin.test.Test
import kotlin.test.assertEquals

class EvaluationFilterCodecTest {
    @Test
    fun everyFilter_comesBack() {
        listOf(
            EvaluationFilter.All,
            EvaluationFilter.Archived,
            EvaluationFilter.OfClass("9b"),
            EvaluationFilter.OfClass("archived"),
            EvaluationFilter.OfClass("class:x"),
        ).forEach { assertEquals(it, EvaluationFilterCodec.decode(EvaluationFilterCodec.encode(it))) }
    }

    @Test
    fun nothingOrAnUnknownText_isAll() {
        listOf(null, "", "9b").forEach { assertEquals(EvaluationFilter.All, EvaluationFilterCodec.decode(it)) }
    }
}

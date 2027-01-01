package de.felixlf.gradingscale2.entities.sync

import kotlin.test.Test
import kotlin.test.assertEquals

class StudentDataTermsTest {
    @Test
    fun onlyTheCurrentVersionOrALaterOneCounts() {
        val current = StudentDataTerms.VERSION

        assertEquals(
            listOf(false, false, true, true),
            listOf(null, current - 1, current, current + 1).map(StudentDataTerms::isAccepted),
        )
    }

    @Test
    fun theBodyHoldsTheVersionAndTheServerTimeAndRingsNobody() {
        assertEquals("""{"meta/terms":{"v":7,"at":{".sv":"timestamp"}}}""", StudentDataTermsEncoder.body(7))
    }
}

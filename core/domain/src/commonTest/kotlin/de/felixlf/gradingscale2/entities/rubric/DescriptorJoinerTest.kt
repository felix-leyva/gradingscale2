package de.felixlf.gradingscale2.entities.rubric

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DescriptorJoinerTest {
    private fun assertJoined(expected: String, joinedCount: Int, vararg texts: String) =
        assertEquals(JoinedDescriptor(expected, joinedCount), DescriptorJoiner.join(texts.toList()))

    @Test
    fun join_oneText_staysExactlyAsTyped() {
        assertJoined("A", 0, "A")
        assertJoined("  A \n\n\n\n B\n", 0, "  A \n\n\n\n B\n")
        assertJoined("A\n\nA", 0, "A\n\nA")
    }

    @Test
    fun join_severalTexts_areTrimmedParagraphsInTheGivenOrder() {
        assertJoined("B\n\nA", 1, " B\n", "\nA ")
        assertJoined("A\n\nB\nstill B\n\nC", 2, "A", "B\nstill B", "C")
    }

    @Test
    fun join_identicalTexts_areWrittenAndCountedOnce() {
        assertJoined("A", 0, "A", "A")
        assertJoined(" A", 0, " A", "A ", "A")
        assertJoined("A\n\nB", 1, "A", "B", "A")
    }

    @Test
    fun join_textThatIsPartOfAJoinedOne_isNotRepeated() {
        assertJoined("A\n\nB", 0, "A\n\nB", "B")
        assertJoined("A\n\nB", 1, "A", "A\n\nB")
        assertJoined("A\n\nB\n\nC", 1, "A\n\nB", "B\n\nC")
    }

    /** Only whole paragraphs count, and what the teacher repeated inside one text is no copy. */
    @Test
    fun join_keepsSimilarTextsAndOwnRepetitions() {
        assertJoined("Good work\n\nGood", 1, "Good work", "Good")
        assertJoined("A\n\nA\n\nB", 1, "A\n\nA", "B")
        assertJoined("A\n\nB\n\nC", 1, "A\n\n\n\nB", "C")
    }

    @Test
    fun join_nothing_isAProgrammerError() {
        assertFailsWith<IllegalArgumentException> { DescriptorJoiner.join(emptyList()) }
    }
}

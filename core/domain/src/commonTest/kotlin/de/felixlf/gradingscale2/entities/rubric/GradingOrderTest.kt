package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradingOrderTest {
    /** The board's Oral exam: two mains with subs around nothing, then a directly graded main. */
    private val oralExam = Rubric(
        id = "r",
        name = "Oral exam",
        gradeScaleId = "de",
        criteria = persistentListOf(
            Criterion(
                "vocab",
                "Vocabulary",
                0.3,
                persistentListOf(Criterion("range", "Range", 0.6), Criterion("wordchoice", "Word choice", 0.4)),
            ),
            Criterion(
                "grammar",
                "Grammar",
                0.4,
                persistentListOf(
                    Criterion("accents", "Accents", 0.25),
                    Criterion("conj", "Conjugation", 0.5),
                    Criterion("structure", "Sentence structure", 0.25),
                ),
            ),
            Criterion("exec", "Execution", 0.3),
        ),
    )

    private fun next(graded: Set<String>, chosen: String) = GradingOrder.nextAfterChoosing(oralExam, graded, chosen)

    @Test
    fun nextAfterChoosing_followsTheRubricLeafOrder() {
        assertEquals("range", next(emptySet(), "exec"))
        assertEquals("wordchoice", next(emptySet(), "range"))
        // Lena: range, word choice and accents graded, Conjugation chosen.
        assertEquals("structure", next(setOf("range", "wordchoice", "accents"), "conj"))
    }

    @Test
    fun nextAfterChoosing_jumpsBackToAnEarlierGap() {
        assertEquals("conj", next(setOf("range", "wordchoice", "accents"), "exec"))
    }

    @Test
    fun nextAfterChoosing_chosenAlreadyGraded_goesToTheNextGap() {
        assertEquals("structure", next(setOf("range", "wordchoice", "accents", "conj"), "conj"))
    }

    @Test
    fun nextAfterChoosing_ignoresUnknownIdsAndMainIds() {
        assertEquals("accents", next(setOf("other-rubric-leaf", "vocab", "grammar", "range", "wordchoice"), "exec"))
    }

    @Test
    fun nextAfterChoosing_allGraded_isNull() {
        assertNull(next(setOf("range", "wordchoice", "accents", "conj", "structure"), "exec"))
        assertNull(next(setOf("range", "wordchoice", "accents", "conj", "structure", "exec"), "exec"))
    }

    @Test
    fun nextAfterChoosing_rubricWithoutCriteria_isNull() {
        assertNull(GradingOrder.nextAfterChoosing(oralExam.copy(criteria = persistentListOf()), emptySet(), "exec"))
    }
}

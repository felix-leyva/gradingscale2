package de.felixlf.gradingscale2.entities.rubric

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class GradeShareBreakdownTest {

    @Test
    fun orderedSharesInterleavesEachMainWithOwnSubs() {
        // Subs are stored out of main order (second main's subs first) to prove interleaving groups by parent.
        val breakdown = GradeShareBreakdown(
            mains = persistentListOf(vocab, grammar, execution),
            subs = persistentListOf(accents, conjugation, vocabRange, wordChoice),
        )

        assertEquals(
            listOf("vocab", "vocab-range", "word-choice", "grammar", "accents", "conjugation", "execution"),
            breakdown.orderedShares.map { it.id },
        )
    }

    @Test
    fun subsOfAndShareByIdIgnoreDistractors() {
        val breakdown = GradeShareBreakdown(
            mains = persistentListOf(vocab, grammar, execution),
            subs = persistentListOf(accents, conjugation, vocabRange, wordChoice),
        )

        assertEquals(listOf(vocabRange, wordChoice), breakdown.subsOf("vocab"))
        assertEquals(listOf(accents, conjugation), breakdown.subsOf("grammar"))
        assertTrue(breakdown.subsOf("execution").isEmpty())
        assertTrue(breakdown.subsOf("unknown").isEmpty())

        assertSame(vocab, breakdown.shareById("vocab"))
        assertSame(vocabRange, breakdown.shareById("vocab-range"))
        assertSame(conjugation, breakdown.shareById("conjugation"))
        assertSame(execution, breakdown.shareById("execution"))
        assertNull(breakdown.shareById("unknown"))
        assertNull(breakdown.shareById(null))
    }

    @Test
    fun emptyHasNoShares() {
        assertTrue(GradeShareBreakdown.Empty.mains.isEmpty())
        assertTrue(GradeShareBreakdown.Empty.subs.isEmpty())
        assertTrue(GradeShareBreakdown.Empty.orderedShares.isEmpty())
        assertNull(GradeShareBreakdown.Empty.shareById("vocab"))
    }

    @Test
    fun endOfTotalAndGradedDirectlyAreDerivedOnce() {
        assertEquals(0.30, vocab.endOfTotal, 1e-9)
        assertEquals(0.18, vocabRange.endOfTotal, 1e-9)
        assertEquals(false, vocab.isGradedDirectly)
        assertEquals(true, execution.isGradedDirectly)
    }

    private companion object {
        val vocab = main(id = "vocab", index = 0, share = 0.30, offset = 0.0, subCount = 2)
        val grammar = main(id = "grammar", index = 1, share = 0.40, offset = 0.30, subCount = 2)
        val execution = main(id = "execution", index = 2, share = 0.30, offset = 0.70, subCount = 0)
        val vocabRange = sub(id = "vocab-range", parent = vocab, subIndex = 0, share = 0.18, offset = 0.0)
        val wordChoice = sub(id = "word-choice", parent = vocab, subIndex = 1, share = 0.12, offset = 0.18)
        val accents = sub(id = "accents", parent = grammar, subIndex = 0, share = 0.20, offset = 0.30)
        val conjugation = sub(id = "conjugation", parent = grammar, subIndex = 1, share = 0.20, offset = 0.50)

        fun main(id: String, index: Int, share: Double, offset: Double, subCount: Int) = CriterionShare.Main(
            id = id,
            name = id,
            mainIndex = index,
            localWeight = (share * 100).toInt(),
            shareOfTotal = share,
            offsetOfTotal = offset,
            subCount = subCount,
        )

        fun sub(id: String, parent: CriterionShare.Main, subIndex: Int, share: Double, offset: Double) = CriterionShare.Sub(
            id = id,
            name = id,
            mainIndex = parent.mainIndex,
            localWeight = 50,
            shareOfTotal = share,
            offsetOfTotal = offset,
            subIndex = subIndex,
            subCount = parent.subCount,
            parentId = parent.id,
            parentName = parent.name,
        )
    }
}

package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareTestFixtures.oralExam
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class GradeShareSelectionTest {

    @Test
    fun selectionEmphasisRules() {
        assertEquals(oralExam.orderedShares.map { true }, oralExam.orderedShares.map { GradeShareSelection.None.isEmphasized(it) })

        // Grammar's subs come after Vocabulary's, so Vocabulary and its subs act as distractors before the target.
        val grammarSelected = GradeShareSelection.resolve(oralExam, "grammar")
        assertEquals(
            setOf("grammar", "accents", "conjugation", "structure"),
            oralExam.orderedShares.filter { grammarSelected.isEmphasized(it) }.map { it.id }.toSet(),
        )

        val subSelected = GradeShareSelection.resolve(oralExam, "conjugation")
        assertEquals(
            listOf("conjugation"),
            oralExam.orderedShares.filter { subSelected.isEmphasized(it) }.map { it.id },
        )
    }

    @Test
    fun resolveDropsStaleIdAndToggleClears() {
        assertEquals(GradeShareSelection.None, GradeShareSelection.resolve(oralExam, "deleted"))
        assertEquals(GradeShareSelection.None, GradeShareSelection.resolve(oralExam, null))
        assertSame(oralExam.shareById("range"), GradeShareSelection.resolve(oralExam, "range").selected)
        assertNull(GradeShareSelection.None.selected)

        val selected = GradeShareSelection.resolve(oralExam, "range")
        assertNull(selected.toggle("range"))
        assertEquals("word-choice", selected.toggle("word-choice"))
        assertNull(selected.toggle(null))
        assertEquals("range", GradeShareSelection.None.toggle("range"))
        assertNull(GradeShareSelection.None.toggle(null))
    }
}

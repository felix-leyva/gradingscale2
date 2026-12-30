package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import kotlin.test.Test
import kotlin.test.assertEquals

class SeenTextsTest {
    private val opened = storedRubric()
    private val removed = opened.copy(
        criteria = withoutGrammar,
        descriptors = opened.descriptors.removingAll { it.criterionId !in opened.copy(criteria = withoutGrammar).leafCriterionIds },
    )

    /** "accents 1" from storage, "new" saved here. */
    private val seen = SeenTexts.of(opened).saved(opened.withText("new"))

    @Test
    fun theOpenedTexts_areNoNews_eachInItsOwnCell() {
        val texts = SeenTexts.of(opened)

        assertEquals(setOf(OLD), texts.known())
        assertEquals(false, texts.isNoNews(CELL, "accents 2"))
        assertEquals(true, texts.isNoNews(DescriptorCell("accents", "grundschule-2"), "accents 2"))
        assertEquals(emptySet(), SeenTexts.of(opened.withText(null)).known())
    }

    @Test
    fun eachSavedText_isAdded_andOneWithoutAnEntryChangesNothing() {
        assertEquals(setOf(OLD, "new"), seen.known())
        assertEquals(setOf(OLD, "new", ""), seen.saved(opened.withText("")).known())
        assertEquals(setOf(OLD, "new"), seen.saved(removed).known())
        assertEquals(setOf("new"), SeenTexts.of(opened.withText(null)).saved(opened.withText("new")).known())
    }

    @Test
    fun theOwnCopyInStorage_changesNothing() {
        val own = opened.withText("new")

        assertEquals(setOf(OLD, "new"), seen.tookIn(base = own, stored = own.copy(subject = "French"), merged = own).known())
    }

    @Test
    fun aTextFromElsewhere_isTheOnlyOneLeft_alsoIfTheTypedOneWon() {
        val base = opened.withText("new")
        val stored = opened.withText("Theirs")

        listOf(stored, opened.withText("typed")).forEach { merged ->
            assertEquals(setOf("Theirs"), seen.tookIn(base, stored, merged).known())
        }
    }

    @Test
    fun aTextThatWasRemovedElsewhere_leavesNone() {
        val stored = opened.withText(null)

        assertEquals(emptySet(), seen.tookIn(base = opened.withText("new"), stored = stored, merged = stored).known())
    }

    @Test
    fun aTextThatWasAddedElsewhere_isKnown() {
        val without = opened.withText(null)
        val stored = opened.withText("Theirs")

        assertEquals(setOf("Theirs"), SeenTexts.of(without).tookIn(base = without, stored = stored, merged = stored).known())
    }

    @Test
    fun aCriterionThatIsNotGradedInStorage_keepsItsTexts() {
        assertEquals(setOf(OLD, "new"), seen.tookIn(base = removed, stored = removed, merged = removed).known())
        assertEquals(setOf(OLD, "new"), seen.tookIn(base = opened, stored = removed, merged = opened).known())
    }

    /** Without an entry on both sides the texts are equal, but the one here was removed and the one there never written. */
    @Test
    fun aCriterionThatComesBack_hasOnlyTheTextFromStorage() {
        listOf(OLD, "Theirs", null).forEach { text ->
            val stored = opened.withText(text)

            assertEquals(setOfNotNull(text), seen.tookIn(base = removed, stored = stored, merged = stored).known(), "for $text")
        }
    }

    @Test
    fun whileTheRemovalWins_aKnownTextChangesNothing() {
        assertEquals(setOf(OLD, "new"), seen.tookIn(base = removed, stored = opened, merged = removed).known())
        assertEquals(setOf(OLD, "new"), seen.tookIn(base = opened.withText("new"), stored = opened, merged = removed).known())
    }

    /** The teacher here never saw it, so any text that comes later has to stand. */
    @Test
    fun whileTheRemovalWins_anUnknownTextOrNone_leavesNone() {
        listOf("Theirs", null).forEach { text ->
            val stored = opened.withText(text)

            assertEquals(emptySet(), seen.tookIn(base = removed, stored = stored, merged = removed).known(), "for $text")
        }
    }

    /** Each cell has its own case: "exec" is changed elsewhere, "accents" stays removed. */
    @Test
    fun aTextOfACriterionThatIsNotGraded_doesNotHideTheOthers() {
        val exec = DescriptorCell("exec", "grundschule-1")
        val stored = removed.copy(
            descriptors = removed.descriptors.map { if (it.cell() == exec) it.copy(text = "Theirs") else it }
                .let { changed -> removed.descriptors.cleared().adding(descriptor("not graded")).addingAll(changed) },
        )

        val texts = seen.tookIn(base = removed, stored = stored, merged = stored)

        assertEquals(setOf(OLD, "new"), texts.known())
        assertEquals(listOf(false, true), listOf("exec 1", "Theirs").map { texts.isNoNews(exec, it) })
        assertEquals(true, texts.isNoNews(DescriptorCell("exec", "grundschule-2"), "exec 2"))
    }

    private fun SeenTexts.known(): Set<String> =
        listOf(OLD, "new", "Theirs", "typed", "", "not graded").filter { isNoNews(CELL, it) }.toSet()

    private fun Rubric.withText(text: String?): Rubric {
        val others = descriptors.removingAll { it.cell() == CELL }
        return copy(descriptors = others.addingAll(listOfNotNull(text?.let(::descriptor))))
    }

    private fun descriptor(text: String) =
        Descriptor(rubricId = opened.id, criterionId = CELL.criterionId, levelKey = CELL.levelKey, text = text)

    private companion object {
        val CELL = DescriptorCell("accents", "grundschule-1")
        const val OLD = "accents 1"
    }
}

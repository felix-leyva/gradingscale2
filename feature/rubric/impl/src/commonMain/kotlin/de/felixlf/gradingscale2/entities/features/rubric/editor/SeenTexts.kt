package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentMap

/**
 * The texts per cell that are no news to this editor: the last one that came from elsewhere (or the one it opened), and each one
 * that it has saved there since. A criterion that was removed here can return with any of them, depending on what the other device
 * had received; only another text is a decision of that device and may replace the own wording (#382).
 */
internal class SeenTexts private constructor(private val textsByCell: PersistentMap<DescriptorCell, PersistentSet<String>>) {
    fun isNoNews(cell: DescriptorCell, text: String): Boolean = text in textsOf(cell)

    /** [rubric] is the editor's own copy, also if storage kept something else: that one is still news. */
    fun saved(rubric: Rubric): SeenTexts = SeenTexts(
        rubric.textsByCell().entries.fold(textsByCell) { texts, (cell, text) -> texts.putting(cell, textsOf(cell).adding(text)) },
    )

    /**
     * The working copy, last stored as [base], becomes [merged] because of [stored]. As [base] is the editor's own, a text that
     * differs in [stored] comes from elsewhere, also if the typed one won. While the removal of a criterion wins, its text in
     * [stored] is not shown here. It must not count as seen, or the own wording would replace it later.
     */
    fun tookIn(base: Rubric, stored: Rubric, merged: Rubric): SeenTexts {
        val baseTexts = base.textsByCell()
        val storedTexts = stored.textsByCell()
        val texts = (textsByCell.keys + storedTexts.keys).associateWith { cell ->
            val storedText = storedTexts[cell]
            val isFromHere = cell.criterionId in base.leafCriterionIds && baseTexts[cell] == storedText
            when (cell.criterionId) {
                !in stored.leafCriterionIds -> textsOf(cell)
                !in merged.leafCriterionIds -> if (storedText in textsOf(cell)) textsOf(cell) else persistentSetOf()
                else -> if (isFromHere) textsOf(cell) else setOfText(storedText)
            }
        }
        return SeenTexts(texts.toPersistentMap())
    }

    private fun textsOf(cell: DescriptorCell): PersistentSet<String> = textsByCell[cell] ?: persistentSetOf()

    companion object {
        fun of(opened: Rubric): SeenTexts = SeenTexts(opened.textsByCell().mapValues { setOfText(it.value) }.toPersistentMap())

        private fun setOfText(text: String?): PersistentSet<String> = text?.let { persistentSetOf(it) } ?: persistentSetOf()
    }
}

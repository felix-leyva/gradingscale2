package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.usecases.rubric.CombinedRubric
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentList

/** How the working copy goes on after a [CombinedRubric]. "edited" is the working copy as the editor would save it. */
internal object IntakeRule {
    /**
     * A save leaves out what the draft only remembers: custom levels while each grade is a level, and texts of levels or
     * criteria that are not there now. It stays remembered, unless the levels themselves are other ones. A remembered text of a
     * criterion that [merged] brings back also stands instead of one there that is no news ([seen], #382).
     */
    fun draftOf(draft: RubricDraft, edited: Rubric, merged: Rubric, seen: SeenTexts): RubricDraft {
        if (hasOtherLevels(edited, merged)) return RubricDraft.fromRubric(merged)
        val ownTexts = draft.rubric.textsByCell()
        val shown = merged.descriptors.map { entry ->
            val ownText = ownTexts[entry.cell()]
            val isOutdated = entry.criterionId !in edited.leafCriterionIds && seen.isNoNews(entry.cell(), entry.text)
            if (ownText != null && isOutdated) entry.copy(text = ownText) else entry
        }
        val knownCells = (edited.descriptors + merged.descriptors).map { it.cell() }.toSet()
        val remembered = draft.rubric.descriptors.filterNot { it.cell() in knownCells }
        return draft.copy(rubric = merged.copy(descriptors = (shown + remembered).toPersistentList()))
    }

    /**
     * [merged] with the texts that only this device still has: those of a criterion that it removed and the other device's tree
     * brought back without them (#377) or with an outdated one (#382). The merge does not know them, but the screen shows them.
     * [saved] is the new working copy ([draftOf]) as it would be saved, so what is shown and what is stored are decided once.
     * Equal to [merged] if nothing is missing.
     */
    fun withOwnTexts(merged: Rubric, saved: Rubric): Rubric {
        val savedTexts = saved.textsByCell()
        val mergedCells = merged.descriptors.map { it.cell() }.toSet()
        val current = merged.descriptors.map { entry -> entry.copy(text = savedTexts[entry.cell()] ?: entry.text) }
        val missing = saved.descriptors.filter { it.cell() !in mergedCells }
        return merged.copy(descriptors = (current + missing).toPersistentList())
    }

    /**
     * What the teacher is told. The copy that a deleted scale leaves in the rubric is no news about the levels: they are the
     * same, and the editor says by itself that the scale is gone.
     */
    fun partsToTell(edited: Rubric, combined: CombinedRubric): ImmutableSet<RubricPart> = combined.report.taken
        .filter { it != RubricPart.Levels || hasOtherLevels(edited, combined.merged) }
        .toImmutableSet()

    private fun hasOtherLevels(edited: Rubric, merged: Rubric): Boolean =
        edited.gradeScaleId != merged.gradeScaleId || edited.levelMode != merged.levelMode
}

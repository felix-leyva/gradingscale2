package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.base
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.best
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.content
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.custom
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.good
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.language
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.merge
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.scales
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.text
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.withCriteria
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.withTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricMergeReportTest {
    private val deep = text("content", best, "Deep")
    private val solid = text("content", good, "Solid")
    private val flawless = text("grammar", best, "Flawless")

    /** Each part as this device and as the other one changes it. */
    private val here: Map<RubricPart, Rubric.() -> Rubric> = mapOf(
        RubricPart.Name to { copy(name = "Here") },
        RubricPart.Subject to { copy(subject = null) },
        RubricPart.Levels to { copy(gradeScaleId = "here") },
        RubricPart.Criteria to { withCriteria(content.copy(weight = 0.7), language.copy(weight = 0.3)) },
        RubricPart.Descriptors to { withTexts(deep.copy(text = "Here"), solid, flawless) },
    )
    private val there: Map<RubricPart, Rubric.() -> Rubric> = mapOf(
        RubricPart.Name to { copy(name = "There") },
        RubricPart.Subject to { copy(subject = "There") },
        RubricPart.Levels to { copy(gradeScaleId = "there") },
        RubricPart.Criteria to { withCriteria(content.copy(weight = 0.2), language.copy(weight = 0.8)) },
        RubricPart.Descriptors to { withTexts(deep.copy(text = "There"), solid, flawless) },
    )

    private fun report(
        local: Rubric,
        server: Rubric,
        base: Rubric? = RubricMergeFixture.base,
        merged: Rubric = merge(local = local, server = server, base = base),
    ) = RubricMergeReport.of(base, local, server, merged, scales)

    private fun assertReport(taken: Set<RubricPart>, overruled: Set<RubricPart>, actual: RubricMergeReport, message: String = "") {
        assertEquals(taken, actual.taken, "taken $message")
        assertEquals(overruled, actual.overruled, "overruled $message")
        assertEquals(taken.isEmpty() && overruled.isEmpty(), actual.isEmpty, message)
    }

    @Test
    fun aPartChangedOnOneSide_isTakenOnlyFromTheOtherDevice() = RubricPart.entries.forEach { part ->
        val changed = there.getValue(part)(base)

        assertReport(setOf(part), emptySet(), report(local = base, server = changed), "$part")
        assertReport(emptySet(), emptySet(), report(local = changed, server = base), "$part")
    }

    @Test
    fun aPartChangedOnBoth_isOverruledOnlyIfItDiffers() = RubricPart.entries.forEach { part ->
        val local = here.getValue(part)(base)
        val server = there.getValue(part)(base)

        assertReport(emptySet(), setOf(part), report(local = local, server = server), "$part")
        assertReport(emptySet(), emptySet(), report(local = server, server = server), "$part")
    }

    @Test
    fun partsAreJudgedOnTheirOwn() {
        val local = base.copy(name = "Here", subject = "Same")
        val server = base.copy(name = "There", subject = "Same", levelMode = custom, isDraft = true)
            .withCriteria(content.copy(weight = 0.2), language.copy(weight = 0.8))

        assertReport(setOf(RubricPart.Levels, RubricPart.Criteria), setOf(RubricPart.Name), report(local, server))
    }

    @Test
    fun theDraftFlagAlone_isNotTold() {
        assertTrue(report(local = base, server = base.copy(isDraft = true)).isEmpty)
        assertFalse(report(local = base, server = base.copy(isDraft = true, name = "There")).isEmpty)
    }

    // descriptors, cell by cell

    @Test
    fun textsInDifferentCells_overruleNothing() {
        val local = base.withTexts(deep.copy(text = "Here"), solid, flawless)
        val server = base.withTexts(deep, solid.copy(text = "There"), flawless)

        assertReport(setOf(RubricPart.Descriptors), emptySet(), report(local, server))
    }

    @Test
    fun oneCellOnBothAndOneOnlyThere_areTakenAndOverruled() {
        val local = base.withTexts(deep.copy(text = "Here"), solid, flawless)
        val server = base.withTexts(deep.copy(text = "There"), solid.copy(text = "There"), flawless)

        assertReport(setOf(RubricPart.Descriptors), setOf(RubricPart.Descriptors), report(local, server))
    }

    @Test
    fun removingAText_isAChangeLikeAnyOther() {
        val removed = base.withTexts(solid, flawless)
        val edited = base.withTexts(deep.copy(text = "Edited"), solid, flawless)

        assertReport(setOf(RubricPart.Descriptors), emptySet(), report(local = base, server = removed))
        assertReport(emptySet(), setOf(RubricPart.Descriptors), report(local = removed, server = edited))
        assertReport(emptySet(), setOf(RubricPart.Descriptors), report(local = edited, server = removed))
    }

    @Test
    fun theOrderOfTexts_hasNoMeaning() {
        assertTrue(report(local = base, server = base.withTexts(flawless, solid, deep)).isEmpty)
    }

    /** The text went with the criterion, which is the part that is told. */
    @Test
    fun textsOfACriterionRemovedThere_areNoChangeOfTheirOwn() {
        val server = base.withCriteria(language.copy(weight = 1.0)).withTexts(flawless)

        assertReport(setOf(RubricPart.Criteria), emptySet(), report(local = base, server = server))
    }

    @Test
    fun textsOfACriterionRemovedHere_cannotBeOverruled() {
        val local = base.withCriteria(language.copy(weight = 1.0)).withTexts(flawless)
        val server = base.withTexts(deep.copy(text = "There"), solid, flawless)

        assertReport(emptySet(), emptySet(), report(local, server))
    }

    @Test
    fun aCriterionRemovedThereThatStaysHere_overrulesOnlyTheCriteria() {
        val local = base.withCriteria(content.copy(weight = 0.7), language.copy(weight = 0.3))
        val server = base.withCriteria(language.copy(weight = 1.0)).withTexts(flawless)

        assertReport(emptySet(), setOf(RubricPart.Criteria), report(local, server))
    }

    /** The text went with the scale, although nobody can name the levels of the one that is left. */
    @Test
    fun aForeignTextIsNoNews() {
        val before = base.copy(gradeScaleId = "gone").withTexts(text("content", "x-grade", "Deep"))
        val left = before.copy(gradeScaleId = ShippedScaleFixtures.nds.id)
            .withTexts(text("content", RubricMergeFixture.gradeKey(ShippedScaleFixtures.nds, "1"), "Deep"))
        val added = before.withTexts(text("content", "x-grade", "Deep"), text("grammar", "x-grade", "There"))
        assertReport(emptySet(), emptySet(), report(local = left, server = added, base = before), "added there")

        val edited = base.withTexts(deep.copy(text = "Here"), solid, flawless)
        val moved = base.copy(gradeScaleId = "gone").withTexts(text("content", "x-grade", "Deep"))
        val withNewText = setOf(RubricPart.Levels, RubricPart.Descriptors)
        assertReport(withNewText, emptySet(), report(local = edited, server = moved), "edited here")
        assertReport(setOf(RubricPart.Levels), emptySet(), report(local = edited, server = moved.withTexts()), "all removed there")
    }

    // local kept whole

    @Test
    fun withoutABase_everyDifferenceIsOverruled() {
        val server = RubricPart.entries.fold(base) { rubric, part -> there.getValue(part)(rubric) }

        assertReport(emptySet(), RubricPart.entries.toSet(), report(local = base, server = server, base = null))
        assertReport(emptySet(), setOf(RubricPart.Name), report(local = base, server = base.copy(name = "There"), base = null))
        assertTrue(report(local = base, server = base, base = null).isEmpty)
    }

    /** As when the merged rubric had ids that a save would refuse. */
    @Test
    fun ifTheResultIsLocal_nothingIsTaken() {
        val local = base.copy(name = "Here")

        assertReport(emptySet(), setOf(RubricPart.Subject), report(local, base.copy(subject = "There"), merged = local))
    }
}

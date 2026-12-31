package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.base
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.best
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.content
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.custom
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.good
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.grammar
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.language
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.merge
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.spelling
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.text
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.textsByCell
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.withCriteria
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.withTexts
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class DescriptorThreeWayMergeTest {

    private val deep = text("content", best, "Deep")
    private val solid = text("content", good, "Solid")
    private val flawless = text("grammar", best, "Flawless")

    @Test
    fun changedOnOneSide_takesEveryChange_editAddAndRemove() {
        val changed = base.withTexts(deep.copy(text = "Deeper"), flawless, text("spelling", good, "Few slips"))

        val expected = changed.textsByCell()
        assertEquals(expected, merge(local = changed, server = base).textsByCell())
        assertEquals(expected, merge(local = base, server = changed).textsByCell())
    }

    @Test
    fun differentCellsChangedOnEachSide_areBothKept() {
        val local = base.withTexts(deep.copy(text = "Local"), solid, flawless)
        val server = base.withTexts(deep, solid.copy(text = "Server"), flawless)

        val result = merge(local = local, server = server)

        assertEquals(
            base.withTexts(deep.copy(text = "Local"), solid.copy(text = "Server"), flawless).textsByCell(),
            result.textsByCell(),
        )
    }

    @Test
    fun sameCellChangedOnBoth_keepsLocal_alsoWhenOneSideRemovedIt() {
        val edited = base.withTexts(deep.copy(text = "Edited"), solid, flawless)
        val removed = base.withTexts(solid, flawless)

        assertEquals(edited.textsByCell(), merge(local = edited, server = removed).textsByCell())
        assertEquals(removed.textsByCell(), merge(local = removed, server = edited).textsByCell())
        assertEquals(
            "Local",
            merge(local = base.withTexts(deep.copy(text = "Local")), server = edited).descriptors.first().text,
        )
    }

    @Test
    fun blankText_isAChangeOfItsOwn() {
        val blanked = base.withTexts(deep.copy(text = ""), solid, flawless)

        assertEquals(blanked.textsByCell(), merge(local = base, server = blanked).textsByCell())
    }

    @Test
    fun textsOfARemovedCriterion_areGone_evenWhenTheOtherSideEditedThem() {
        val removed = base.withCriteria(language.copy(weight = 1.0)).withTexts(flawless)
        val edited = base.withTexts(deep.copy(text = "Edited"), solid, flawless.copy(text = "Also edited"))

        val expected = mapOf(("grammar" to best) to "Also edited")
        assertEquals(expected, merge(local = removed, server = edited).textsByCell())
        assertEquals(expected, merge(local = edited, server = removed).textsByCell())
    }

    @Test
    fun textsOfACriterionThatLosingTreeRemoved_areKept() {
        val local = base.withCriteria(content.copy(weight = 0.7), language.copy(weight = 0.3))
        val server = base.withCriteria(language.copy(weight = 1.0)).withTexts(flawless)

        val result = merge(local = local, server = server)

        assertEquals(base.textsByCell(), result.textsByCell())
    }

    @Test
    fun textsOfACriterionThatOnlyTheLosingTreeAdded_areGone() {
        val style = content.copy(id = "style", name = "Style", weight = 0.1)
        val local = base.withCriteria(content.copy(weight = 0.7), language.copy(weight = 0.3))
        val server = base.withCriteria(content.copy(weight = 0.5), language, style)
            .withTexts(deep, solid, flawless, text("style", best, "Elegant"))

        assertEquals(base.textsByCell(), merge(local = local, server = server).textsByCell())
    }

    @Test
    fun textsOfACriterionThatGotSubCriteria_areGone() {
        val split = base.withCriteria(
            content.copy(subCriteria = persistentListOf(grammar.copy(id = "idea"), spelling.copy(id = "depth"))),
            language,
        ).withTexts(flawless, text("idea", best, "New"))

        val result = merge(local = base, server = split)

        assertEquals(split.textsByCell(), result.textsByCell())
    }

    @Test
    fun textsOfRemovedLevels_areGone_andTheNewOnesAreKept() {
        val customised = base.copy(levelMode = custom).withTexts(text("content", "id1", "Top"))
        val edited = base.withTexts(deep.copy(text = "Edited"), solid, flawless)

        val expected = mapOf(("content" to "id1") to "Top")
        assertEquals(expected, merge(local = customised, server = edited).textsByCell())
        assertEquals(expected, merge(local = edited, server = customised).textsByCell())
    }

    @Test
    fun textsOfTheLevelsThatWon_surviveTheLevelsThatLost() {
        val local = base.copy(levelMode = custom).withTexts(text("content", "id1", "Top"))
        val server = base.copy(gradeScaleId = ShippedScaleFixtures.nds.id)
            .withTexts(text("content", RubricMergeFixture.gradeKey(ShippedScaleFixtures.nds, "1"), "Sehr gut"))

        assertEquals(local.textsByCell(), merge(local = local, server = server).textsByCell())
    }

    @Test
    fun textsOfACustomLevelRemovedOnOneSide_areGone_othersStay() {
        val customBase = base.copy(levelMode = custom)
            .withTexts(text("content", "id1", "Top"), text("content", "id2", "Middle"), text("content", "id3", "Low"))
        val withoutMiddle = customBase.copy(levelMode = LevelMode.Custom(persistentListOf(custom.levels[0], custom.levels[2])))
            .withTexts(text("content", "id1", "Top"), text("content", "id3", "Low"))
        val edited = customBase.withTexts(
            text("content", "id1", "Top"),
            text("content", "id2", "Edited middle"),
            text("content", "id3", "Edited low"),
        )

        val result = merge(local = edited, server = withoutMiddle, base = customBase)

        assertEquals(mapOf(("content" to "id1") to "Top", ("content" to "id3") to "Edited low"), result.textsByCell())
    }

    @Test
    fun textsOfARemovedGradeScaleCopy_followTheDeletedScale() {
        val deleted = base.copy(deletedScaleLevels = Levels.copyOf(ShippedScaleFixtures.grundschule))
        val result = RubricThreeWayMerge.merge(base = base, local = base, server = deleted, gradeScales = persistentListOf())

        assertEquals(base.textsByCell(), result.textsByCell())
    }

    @Test
    fun unknownScale_keepsATextThatOnlyItsOwnSideHas() {
        val local = base.copy(gradeScaleId = "gone").withTexts(deep, text("content", "unknown-grade", "Kept"))
        val server = base.copy(levelMode = custom).withTexts(text("content", "id1", "Top"))

        val result = merge(local = local, server = server)

        assertEquals(mapOf(("content" to "unknown-grade") to "Kept"), result.textsByCell())
    }

    @Test
    fun unknownScaleThatLost_removesNoText() {
        val customBase = base.copy(levelMode = custom).withTexts(text("content", "id1", "Top"), text("content", "id2", "Middle"))
        val local = customBase.copy(deletedScaleLevels = persistentListOf(), levelMode = LevelMode.Custom(custom.levels.removingAt(2)))
        val server = customBase.copy(gradeScaleId = "gone", levelMode = LevelMode.OnePerGrade)
            .withTexts(text("content", "x-grade", "Top"))

        val result = merge(local = local, server = server, base = customBase)

        assertEquals(customBase.textsByCell(), result.textsByCell())
    }

    // Levels that nobody can name (#426). [RubricScaleRule] would take a scale for another one if texts of old levels stayed.

    /** [content] with sub-criteria, so that the texts of the other version have a leaf less. */
    private fun Rubric.withContentSplit(vararg texts: Descriptor): Rubric {
        val halves = persistentListOf(Criterion("idea", "Idea", 0.5), Criterion("depth", "Depth", 0.5))
        return withCriteria(content.copy(subCriteria = halves), language).withTexts(*texts)
    }

    private fun assertMergedBothWays(expected: Map<Pair<String, String>, String>, one: Rubric, other: Rubric, base: Rubric) {
        assertEquals(expected, merge(local = one, server = other, base = base).textsByCell(), "one is local")
        assertEquals(expected, merge(local = other, server = one, base = base).textsByCell(), "other is local")
    }

    @Test
    fun aTextOnTheOldLevels_isGone_whenTheNewScaleIsUnknown() = listOf(
        base to best,
        base.copy(levelMode = custom).withTexts(text("content", "id1", "Top"), text("grammar", "id1", "Clean")) to "id1",
    ).forEach { (before, oldLevel) ->
        val moved = before.copy(gradeScaleId = "gone", levelMode = LevelMode.OnePerGrade)
            .withTexts(text("content", "x-grade", "Deep"), text("grammar", "x-grade", "Moved"))
        val split = before.withContentSplit(text("grammar", oldLevel, "Edited"), text("idea", oldLevel, "New"))

        assertMergedBothWays(mapOf(("grammar" to "x-grade") to "Moved"), moved, split, before)
    }

    @Test
    fun aTextOfAnUnknownOldScale_isGone_whenTheRubricLeftIt() {
        val before = base.copy(gradeScaleId = "gone").withTexts(text("grammar", "x-grade", "Clean"))
        val sehrGut = RubricMergeFixture.gradeKey(ShippedScaleFixtures.nds, "1")
        val moved = before.copy(gradeScaleId = ShippedScaleFixtures.nds.id).withTexts(text("grammar", sehrGut, "Clean"))
        val split = before.withContentSplit(text("grammar", "x-grade", "Clean"), text("idea", "x-grade", "New"))

        assertMergedBothWays(mapOf(("grammar" to sehrGut) to "Clean"), moved, split, before)
    }

    @Test
    fun aStaleTextOfTheMergedScale_isKept_besideForeignOnes() {
        val old = text("content", "old-grade-id", "Old")
        val before = base.copy(levelMode = custom).withTexts(old)
        val moved = before.copy(gradeScaleId = "gone", levelMode = LevelMode.OnePerGrade).withTexts(text("grammar", "x-grade", "New"), old)
        val edited = before.withTexts(text("content", "foreign-id", "Foreign"), text("grammar", "id1", "Top"), old)

        val expected = mapOf(("grammar" to "x-grade") to "New", ("content" to "old-grade-id") to "Old")
        assertMergedBothWays(expected, moved, edited, before)
    }

    @Test
    fun ownLevelsOnAnotherScale_areTheSameSource() {
        val before = base.copy(levelMode = custom).withTexts(text("content", "id1", "Top"))
        val local = before.copy(gradeScaleId = ShippedScaleFixtures.nds.id)
        val server = before.copy(gradeScaleId = "gone").withTexts(text("content", "id1", "Top"), text("content", "old-id", "Old"))

        assertEquals(server.textsByCell(), merge(local = local, server = server, base = before).textsByCell())
    }

    @Test
    fun aCopyOfTheSameScale_isTheSameSource() {
        val before = base.copy(gradeScaleId = "gone", deletedScaleLevels = custom.levels).withTexts(text("content", "id1", "Top"))
        val restored = before.copy(deletedScaleLevels = persistentListOf())
        val edited = before.withTexts(text("content", "id1", "Top"), text("grammar", "id2", "New"))

        assertMergedBothWays(edited.textsByCell(), restored, edited, before)
    }

    @Test
    fun unknownScaleThatWasTheOnlyChange_isTakenWithItsRemovals() {
        val server = base.copy(gradeScaleId = "gone").withTexts(text("content", "x-grade", "Top"))

        val result = merge(local = base.copy(name = "Local"), server = server)

        assertEquals(server.textsByCell(), result.textsByCell())
    }

    @Test
    fun staleTextOfACriterionThatLosingTreeRemoved_isKept() {
        val stale = base.withTexts(text("content", "old-grade-id", "Old"))
        val local = stale.withCriteria(content.copy(weight = 0.7), language.copy(weight = 0.3))
        val server = stale.withCriteria(language.copy(weight = 1.0)).withTexts()

        val result = merge(local = local, server = server, base = stale)

        assertEquals(stale.textsByCell(), result.textsByCell())
    }

    @Test
    fun textOnALevelNoVersionHas_isKept() {
        // RubricScaleRule's case: the texts still belong to the grade ids of a scale that was created again.
        val stale = base.withTexts(text("content", "old-grade-id", "Old"))

        val result = merge(local = stale.copy(name = "Local"), server = stale.copy(subject = "English"), base = stale)

        assertEquals(stale.textsByCell(), result.textsByCell())
    }

    @Test
    fun removingAStaleText_isStillAChange() {
        val stale = base.withTexts(deep, text("content", "old-grade-id", "Old"))

        val result = merge(local = stale.withTexts(deep), server = stale, base = stale)

        assertEquals(mapOf(("content" to best) to "Deep"), result.textsByCell())
    }

    @Test
    fun mergedTexts_carryTheRubricId() {
        val server = base.withTexts(deep, solid, flawless, text("spelling", good, "New"))

        val result = merge(local = base.copy(name = "Local"), server = server)

        assertEquals(server.descriptors, result.descriptors)
    }
}

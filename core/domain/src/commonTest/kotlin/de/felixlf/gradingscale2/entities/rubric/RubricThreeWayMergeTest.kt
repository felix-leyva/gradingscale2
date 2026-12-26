package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.base
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.content
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.custom
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.language
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.merge
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.withCriteria
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** One group per line of the table in architecture §7.3, without the descriptors (DescriptorThreeWayMergeTest). */
class RubricThreeWayMergeTest {

    // name

    @Test
    fun name_takesTheOnlyChange_fromEitherSide() {
        val renamed = base.copy(name = "Report")

        assertEquals("Report", merge(local = renamed, server = base).name)
        assertEquals("Report", merge(local = base, server = renamed).name)
    }

    @Test
    fun name_changedOnBoth_keepsLocal() {
        assertEquals("Local", merge(local = base.copy(name = "Local"), server = base.copy(name = "Server")).name)
    }

    // subject

    @Test
    fun subject_takesTheOnlyChange_includingRemoval() {
        val removed = base.copy(subject = null)

        assertEquals(null, merge(local = removed, server = base).subject)
        assertEquals(null, merge(local = base, server = removed).subject)
    }

    @Test
    fun subject_changedOnBoth_keepsLocal() {
        assertEquals(null, merge(local = base.copy(subject = null), server = base.copy(subject = "English")).subject)
    }

    @Test
    fun differentPartsChangedOnEachSide_areBothKept() {
        val result = merge(local = base.copy(name = "Report"), server = base.copy(subject = "English", isDraft = true))

        assertEquals("Report", result.name)
        assertEquals("English", result.subject)
        assertEquals(true, result.isDraft)
    }

    // draft flag

    @Test
    fun draft_takesTheOnlyChange_fromEitherSide() {
        val draftBase = base.copy(isDraft = true)
        val published = draftBase.copy(isDraft = false)

        assertEquals(false, merge(local = published, server = draftBase, base = draftBase).isDraft)
        assertEquals(false, merge(local = draftBase, server = published, base = draftBase).isDraft)
        assertEquals(true, merge(local = draftBase, server = draftBase, base = base).isDraft)
    }

    // scale + level mode + levels

    @Test
    fun levels_takeTheOnlyChange_fromEitherSide() {
        val customised = base.copy(levelMode = custom)

        assertEquals(custom, merge(local = customised, server = base).levelMode)
        assertEquals(custom, merge(local = base, server = customised).levelMode)
    }

    @Test
    fun levels_changedOnBoth_areTakenTogetherFromLocal() {
        val local = base.copy(levelMode = custom)
        val server = base.copy(gradeScaleId = ShippedScaleFixtures.nds.id)

        val result = merge(local = local, server = server)

        // The server's scale would fit beside the local levels field by field, but the three fields are one part.
        assertEquals(base.gradeScaleId, result.gradeScaleId)
        assertEquals(custom, result.levelMode)
    }

    @Test
    fun levels_keepTheCopyOfADeletedScale_withItsPart() {
        val deleted = base.copy(deletedScaleLevels = Levels.copyOf(ShippedScaleFixtures.grundschule))

        assertEquals(deleted.deletedScaleLevels, merge(local = base, server = deleted).deletedScaleLevels)
        assertEquals(persistentListOf(), merge(local = base.copy(levelMode = custom), server = deleted).deletedScaleLevels)
    }

    // criteria tree

    @Test
    fun criteria_takeTheOnlyChange_fromEitherSide() {
        val reweighted = base.withCriteria(content.copy(weight = 0.7), language.copy(weight = 0.3))

        assertEquals(reweighted.criteria, merge(local = reweighted, server = base).criteria)
        assertEquals(reweighted.criteria, merge(local = base, server = reweighted).criteria)
    }

    @Test
    fun criteria_changedOnBoth_keepTheWholeLocalTree() {
        // Mixing the renamed criterion of the server into the local weights would be a second tree nobody made.
        val local = base.withCriteria(content.copy(weight = 0.7), language.copy(weight = 0.3))
        val server = base.withCriteria(content.copy(name = "Ideas", weight = 0.2), language.copy(weight = 0.8))

        assertEquals(local.criteria, merge(local = local, server = server).criteria)
    }

    @Test
    fun criteria_orderIsAChange() {
        val reordered = base.withCriteria(language, content)

        assertEquals(reordered.criteria, merge(local = base, server = reordered).criteria)
    }

    @Test
    fun weightsSumToOne_forEveryCombinationOfTrees() {
        val trees = listOf(
            base,
            base.withCriteria(content.copy(weight = 0.7), language.copy(weight = 0.3)),
            base.withCriteria(content.copy(weight = 0.1), language.copy(weight = 0.9)),
            base.withCriteria(language.copy(weight = 1.0)),
            base.withCriteria(),
        )

        val results: List<Rubric> = trees.flatMap { b -> trees.flatMap { l -> trees.map { s -> merge(local = l, server = s, base = b) } } }

        assertTrue(results.all { it.criteria.isEmpty() || WeightMath.sumsToTotal(it.criteria.map { c -> c.weight }) })
    }

    // no base, identity

    @Test
    fun withoutABase_localIsKept() {
        val local = base.copy(name = "Local")

        assertEquals(local, merge(local = local, server = base.copy(subject = "English"), base = null))
    }

    @Test
    fun anUntouchedLocalCopy_becomesTheServerVersion() {
        val server = base.copy(name = "Report", subject = null, levelMode = custom, descriptors = persistentListOf())

        assertEquals(server, merge(local = base, server = server))
    }

    @Test
    fun anotherRubric_isAProgrammerError() {
        val other = base.copy(id = "rubric-2")

        assertFailsWith<IllegalArgumentException> { merge(local = base, server = other) }
        assertFailsWith<IllegalArgumentException> { merge(local = base, server = base, base = other) }
    }
}

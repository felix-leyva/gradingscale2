package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DescriptorResolverTest {

    private val levels = Levels.forCustomLevels(
        persistentListOf(
            CustomLevel(id = "L1", name = "Very good", startPercent = 0.85),
            CustomLevel(id = "L2", name = "Good", startPercent = 0.65),
            CustomLevel(id = "L3", name = "Poor", startPercent = 0.0),
        ),
    )

    @Test
    fun resolvesWrittenDescriptorFilteringByCriterionAndLevel() {
        val descriptors = persistentListOf(
            Descriptor(rubricId = "r1", criterionId = "other", levelKey = "L1", text = "Wrong criterion"),
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "L2", text = "Wrong level"),
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "L1", text = ""),
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "L1", text = "Complex sentences, correct word order"),
        )

        val resolved = DescriptorResolver.resolve(descriptors, criterionId = "c1", level = levels[0])
        assertEquals("Complex sentences, correct word order", resolved.text)
        assertFalse(resolved.isFallback)

        // Non-matching criteria/levels with non-blank text do not leak into unmatched lookup
        val unmatched = DescriptorResolver.resolve(descriptors, criterionId = "c1", level = levels[2])
        assertEquals("Poor", unmatched.text)
        assertTrue(unmatched.isFallback)
    }

    @Test
    fun fallsBackToLevelNameForMissingNullOrBlankDescriptor() {
        val descriptors = persistentListOf(
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "L1", text = ""),
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "L2", text = "   \t "),
        )

        val blankResult = DescriptorResolver.resolve(descriptors, criterionId = "c1", level = levels[0])
        assertEquals("Very good", blankResult.text)
        assertTrue(blankResult.isFallback)

        val whitespaceResult = DescriptorResolver.resolve(descriptors, criterionId = "c1", level = levels[1])
        assertEquals("Good", whitespaceResult.text)
        assertTrue(whitespaceResult.isFallback)

        val missingResult = DescriptorResolver.resolve(descriptors, criterionId = "c1", level = levels[2])
        assertEquals("Poor", missingResult.text)
        assertTrue(missingResult.isFallback)

        val directNull = DescriptorResolver.resolve(descriptorText = null, level = levels[1])
        assertEquals(ResolvedDescriptor(text = "Good", isFallback = true), directNull)
    }

    @Test
    fun writtenCountCountsOnlyNonBlankDescriptorsForCriterionInActiveLevels() {
        val descriptors = persistentListOf(
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "L1", text = "Written 1"),
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "L2", text = "   "),
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "L3", text = "Written 3"),
            Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "stale-key", text = "Ignored"),
            Descriptor(rubricId = "r1", criterionId = "c2", levelKey = "L2", text = "Other criterion"),
        )

        assertEquals(2, DescriptorResolver.writtenCount(descriptors, criterionId = "c1", levels = levels))
        assertEquals(1, DescriptorResolver.writtenCount(descriptors, criterionId = "c2", levels = levels))
        assertEquals(0, DescriptorResolver.writtenCount(descriptors, criterionId = "c3", levels = levels))
    }
}

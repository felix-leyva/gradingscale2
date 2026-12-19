package de.felixlf.gradingscale2.features.rubric.components.descriptors

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.DescriptorResolver
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.customLevelsOf
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.descriptor
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.germanLevels
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.oralExam
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DescriptorEditorModelBuilderTest {

    @Test
    fun build_groupsLeaves_withHeadersOnlyForMainsWithSubs() {
        val model = DescriptorEditorModelBuilder.build(oralExam, germanLevels, persistentListOf())

        assertEquals(listOf("vocab", "grammar", "execution"), model.groups.map { it.mainCriterionId })
        assertEquals(listOf("Vocabulary", "Grammar", "Execution"), model.groups.map { it.mainName })
        assertEquals(listOf(true, true, false), model.groups.map { it.hasHeader })
        assertEquals(listOf("range", "word-choice"), model.groups[0].leaves.map { it.criterionId })
        assertEquals(listOf("execution"), model.groups[2].leaves.map { it.criterionId })
        assertEquals(listOf("range", "word-choice", "accents", "conjugation", "structure", "execution"), model.leafOrder)

        val accents = model.groups[1].leaves[0]
        assertEquals("Accents", accents.name)
        assertEquals("Grammar › Accents", accents.path)
        assertTrue(accents.isSubCriterion)
        val execution = model.groups[2].leaves.single()
        assertEquals("Execution", execution.path)
        assertFalse(execution.isSubCriterion)
    }

    @Test
    fun build_sharesMatchGradeShareCalculator() {
        val model = DescriptorEditorModelBuilder.build(oralExam, germanLevels, persistentListOf())

        assertEquals(0.1, model.leafById("accents")!!.shareOfTotal, TOLERANCE)
        assertEquals(0.2, model.leafById("conjugation")!!.shareOfTotal, TOLERANCE)
        assertEquals(0.3, model.leafById("execution")!!.shareOfTotal, TOLERANCE)
        assertEquals(listOf(0.3, 0.4, 0.3), model.groups.map { it.shareOfTotal })
        val breakdown = GradeShareCalculator.breakdown(oralExam)
        assertEquals(breakdown.shareById("structure")!!.shareOfTotal, model.leafById("structure")!!.shareOfTotal)
    }

    @Test
    fun build_normalisesUnbalancedMidEditWeights() {
        val unbalanced = persistentListOf(
            Criterion(id = "a", name = "A", weight = 0.5),
            Criterion(
                id = "b",
                name = "B",
                weight = 0.3,
                subCriteria = persistentListOf(Criterion("b1", "B1", 0.5), Criterion("b2", "B2", 0.5)),
            ),
        )

        val model = DescriptorEditorModelBuilder.build(unbalanced, germanLevels, persistentListOf())

        assertEquals(0.625, model.groups[0].shareOfTotal, TOLERANCE)
        assertEquals(0.375, model.groups[1].shareOfTotal, TOLERANCE)
        assertEquals(0.1875, model.leafById("b2")!!.shareOfTotal, TOLERANCE)
    }

    @Test
    fun build_allZeroWeights_giveZeroShares() {
        val zero = persistentListOf(
            Criterion(id = "a", name = "A", weight = 0.0),
            Criterion(id = "b", name = "B", weight = 0.0, subCriteria = persistentListOf(Criterion("b1", "B1", 1.0))),
        )

        val model = DescriptorEditorModelBuilder.build(zero, germanLevels, persistentListOf())

        assertEquals(listOf(0.0, 0.0), model.groups.map { it.shareOfTotal })
        assertEquals(listOf(0.0, 0.0), model.groups.flatMap { group -> group.leaves.map { it.shareOfTotal } })
    }

    @Test
    fun build_alignsTextsWithColumns() {
        val inactiveLevel = descriptor("accents", "other-scale-2", "Inactive level")
        val descriptors = persistentListOf(
            descriptor("conjugation", "de-1", "Other criterion"),
            descriptor("accents", "de-3", "Three"),
            inactiveLevel,
            descriptor("accents", "de-1", "One"),
            descriptor("accents", "de-6", "   "),
            descriptor("accents", "de-2", "Two"),
        )

        val model = DescriptorEditorModelBuilder.build(oralExam, germanLevels, descriptors)

        val accents = model.leafById("accents")!!
        assertEquals(listOf("One", "Two", "Three", "", "", ""), accents.texts)
        assertEquals(DescriptorResolver.writtenCount(descriptors, "accents", germanLevels), accents.writtenCount)
        assertEquals(3, accents.writtenCount)
        assertEquals(listOf("Other criterion", "", "", "", "", ""), model.leafById("conjugation")!!.texts)
        assertEquals(listOf("", "", "", "", "", ""), model.leafById("range")!!.texts)
        assertEquals(4, model.writtenTotal)
    }

    @Test
    fun build_duplicateCell_matchesResolverFirstNonBlank() {
        val descriptors = persistentListOf(
            descriptor("accents", "de-1", ""),
            descriptor("accents", "de-1", "B"),
            descriptor("accents", "de-1", "C"),
        )

        val model = DescriptorEditorModelBuilder.build(oralExam, germanLevels, descriptors)

        assertEquals("B", model.leafById("accents")!!.texts[0])
        assertEquals(DescriptorResolver.resolve(descriptors, "accents", germanLevels[0]).text, model.leafById("accents")!!.texts[0])
    }

    @Test
    fun build_columns_gradeVsCustomMode() {
        val gradeModel = DescriptorEditorModelBuilder.build(oralExam, germanLevels, persistentListOf())
        assertTrue(gradeModel.isGradeMode)
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), gradeModel.columns.map { it.badge })
        assertEquals(List(6) { null }, gradeModel.columns.map { it.rampIndex })
        assertEquals(germanLevels.map { it.key }, gradeModel.columns.map { it.levelKey })

        val customModel = DescriptorEditorModelBuilder.build(oralExam, customLevelsOf(4), persistentListOf())
        assertFalse(customModel.isGradeMode)
        assertEquals(listOf("1", "2", "3", "4"), customModel.columns.map { it.badge })
        assertEquals(listOf(0, 1, 2, 3), customModel.columns.map { it.rampIndex })
        assertEquals(listOf("Level 0", "Level 1", "Level 2", "Level 3"), customModel.columns.map { it.name })

        val noLevels = DescriptorEditorModelBuilder.build(oralExam, persistentListOf(), persistentListOf())
        assertFalse(noLevels.isGradeMode)
        assertTrue(noLevels.columns.isEmpty())
        assertTrue(noLevels.leafById("accents")!!.isComplete)
    }

    @Test
    fun build_emptyCriteria_hasNoGroups() {
        val model = DescriptorEditorModelBuilder.build(persistentListOf(), germanLevels, persistentListOf())

        assertTrue(model.groups.isEmpty())
        assertTrue(model.leafOrder.isEmpty())
        assertEquals(0, model.cellTotal)
    }

    private companion object {
        const val TOLERANCE = 1e-9
    }
}

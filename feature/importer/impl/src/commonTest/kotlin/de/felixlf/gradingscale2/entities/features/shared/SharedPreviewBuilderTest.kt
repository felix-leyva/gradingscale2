package de.felixlf.gradingscale2.entities.features.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SharedPreviewBuilderTest {
    @Test
    fun aScale_listsItsGradesBestFirst() {
        val preview = assertIs<SharedPreview.Scale>(SharedTestData.scaleItem(1).toPreview())

        assertEquals(listOf(SharedGradeRow("pass", 0.5), SharedGradeRow("fail", 0.0)), preview.grades)
        assertEquals("Berlin", preview.city)
        assertEquals("R. K.", preview.sharedBy)
        assertEquals(5, preview.createdAt)
    }

    @Test
    fun aRubric_listsMainAndSubCriteria_withTheirOwnWeights() {
        val preview = assertIs<SharedPreview.Rubric>(SharedTestData.rubricItem(1).toPreview())

        assertEquals(
            listOf(
                SharedCriterionRow("grammar", "Grammar", 0.6, isSub = false),
                SharedCriterionRow("accents", "Accents", 0.25, isSub = true),
                SharedCriterionRow("verbs", "Verbs", 0.75, isSub = true),
                SharedCriterionRow("fluency", "Fluency", 0.4, isSub = false),
            ),
            preview.criteria,
        )
        assertEquals("Two grades", preview.scaleName)
        assertEquals("Oral exam", preview.name)
    }

    @Test
    fun descriptorsAreThoseOfCriteriaWithGrades_perLevelBestFirst() {
        val preview = assertIs<SharedPreview.Rubric>(SharedTestData.rubricItem(1).toPreview())

        assertEquals(listOf("Accents", "Verbs", "Fluency"), preview.descriptors.map { it.criterionName })
        assertEquals(
            listOf(SharedDescriptorText("pass", "Right tenses"), SharedDescriptorText("fail", null)),
            preview.descriptors[1].texts,
        )
        assertEquals(2, preview.writtenDescriptors)
        assertEquals(6, preview.possibleDescriptors)
    }
}

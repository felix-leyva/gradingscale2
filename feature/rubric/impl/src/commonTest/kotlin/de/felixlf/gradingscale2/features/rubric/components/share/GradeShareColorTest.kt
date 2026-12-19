package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import de.felixlf.gradingscale2.features.rubric.components.share.GradeShareTestFixtures.oralExam
import de.felixlf.gradingscale2.theme.darkRubricColors
import de.felixlf.gradingscale2.theme.lightRubricColors
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class GradeShareColorTest {

    @Test
    fun shareColorUsesParentHueAndTint() {
        assertEquals(lightRubricColors.criterionColor(1), lightRubricColors.shareColor(oralExam.mains[1]))
        assertEquals(lightRubricColors.criterionColor(2), lightRubricColors.shareColor(oralExam.mains[2]))

        val conjugation = oralExam.subs[3]
        assertEquals(
            lightRubricColors.subCriterionColor(parentSiblingIndex = 1, subIndex = 1, subCount = 3),
            lightRubricColors.shareColor(conjugation),
        )
        assertNotEquals(lightRubricColors.shareColor(oralExam.subs[2]), lightRubricColors.shareColor(conjugation))
        assertNotEquals(lightRubricColors.shareColor(oralExam.mains[1]), lightRubricColors.shareColor(conjugation))
    }

    @Test
    fun ninthMainWrapsToFirstHue() {
        val nineMains = GradeShareCalculator.breakdown(
            (0 until 9).map { index -> Criterion(id = "m$index", name = "M$index", weight = if (index == 0) 0.2 else 0.1) }
                .toPersistentList(),
        )

        assertEquals(lightRubricColors.criterionColor(0), lightRubricColors.shareColor(nineMains.mains[8]))
    }

    @Test
    fun darkPaletteDiffersFromLight() {
        assertNotEquals(lightRubricColors.shareColor(oralExam.mains[0]), darkRubricColors.shareColor(oralExam.mains[0]))
        assertEquals(darkRubricColors.criterionColor(0), darkRubricColors.shareColor(oralExam.mains[0]))
    }
}

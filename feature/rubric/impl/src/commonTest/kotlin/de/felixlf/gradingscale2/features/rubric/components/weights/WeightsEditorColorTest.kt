package de.felixlf.gradingscale2.features.rubric.components.weights

import de.felixlf.gradingscale2.theme.darkRubricColors
import de.felixlf.gradingscale2.theme.lightRubricColors
import kotlin.test.Test
import kotlin.test.assertEquals

class WeightsEditorColorTest {
    @Test
    fun weightsEditorColor_usesCriterionPaletteForMainAndSubCriteria() {
        val subScope = WeightsEditorScope.SubCriteria(parentName = "Grammar")
        listOf(lightRubricColors, darkRubricColors).forEach { palette ->
            (0..9).forEach { index ->
                assertEquals(
                    expected = palette.criterionColor(index),
                    actual = palette.weightsEditorColor(WeightsEditorScope.MainCriteria, index),
                )
                assertEquals(
                    expected = palette.criterionColor(index),
                    actual = palette.weightsEditorColor(subScope, index),
                )
            }
            assertEquals(
                expected = palette.criterionColor(0),
                actual = palette.weightsEditorColor(subScope, 8),
            )
            assertEquals(
                expected = palette.criterionColor(1),
                actual = palette.weightsEditorColor(WeightsEditorScope.MainCriteria, 9),
            )
        }
    }
}

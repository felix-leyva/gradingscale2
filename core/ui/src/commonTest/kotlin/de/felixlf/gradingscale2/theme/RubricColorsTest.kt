package de.felixlf.gradingscale2.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RubricColorsTest {

    @Test
    fun lightAndDarkExtensionRolesMatchSpec() {
        assertEquals(false, lightRubricColors.isDark)
        assertEquals(surfaceContainerLowestLight, lightRubricColors.raisedCard)
        assertEquals(Color(0xFF7E5700), lightRubricColors.warning)
        assertEquals(Color(0xFFFFEBCD), lightRubricColors.warningContainer)
        assertEquals(Color(0xFF2C1A00), lightRubricColors.onWarningContainer)
        assertEquals(Color(0xFFFFFFFF), lightRubricColors.subCriterionTintTarget)

        assertEquals(true, darkRubricColors.isDark)
        assertEquals(surfaceBrightDark, darkRubricColors.raisedCard)
        assertEquals(Color(0xFFF5BD48), darkRubricColors.warning)
        assertEquals(Color(0xFF5C4300), darkRubricColors.warningContainer)
        assertEquals(Color(0xFFFFDEAB), darkRubricColors.onWarningContainer)
        assertEquals(Color(0xFFE2E3D8), darkRubricColors.subCriterionTintTarget)
    }

    @Test
    fun raisedCardIsLighterThanEnclosingContainersInBothModes() {
        assertTrue(lightRubricColors.raisedCard.luminance() > surfaceContainerLight.luminance())
        assertTrue(lightRubricColors.raisedCard.luminance() > surfaceContainerLowLight.luminance())

        assertTrue(darkRubricColors.raisedCard.luminance() > surfaceContainerDark.luminance())
        assertTrue(darkRubricColors.raisedCard.luminance() > surfaceContainerLowDark.luminance())
        assertTrue(darkRubricColors.raisedCard.luminance() > surfaceContainerHighDark.luminance())
        assertTrue(darkRubricColors.raisedCard.luminance() > surfaceContainerHighestDark.luminance())
    }

    @Test
    fun criterionHueEnumMatchesPalettePositionsAndColors() {
        assertEquals(8, CriterionHue.entries.size)
        assertEquals((1..8).toList(), CriterionHue.entries.map { it.position })

        CriterionHue.entries.forEachIndexed { index, hue ->
            assertEquals(hue, CriterionHue.forSiblingIndex(index))
            assertEquals(lightRubricColors.criterionColor(index), hue.color(isDark = false))
            assertEquals(darkRubricColors.criterionColor(index), hue.color(isDark = true))
        }

        assertEquals(CriterionHue.BLUE, CriterionHue.forSiblingIndex(8))
        assertEquals(CriterionHue.AQUA, CriterionHue.forSiblingIndex(10))
        assertEquals(CriterionHue.RED, CriterionHue.forSiblingIndex(-1))
    }

    @Test
    fun criterionPaletteMatchesSpecAndWrapsModuloEight() {
        val expectedLight = listOf(
            Color(0xFF257DE0),
            Color(0xFFF47230),
            Color(0xFF00B894),
            Color(0xFFF2A600),
            Color(0xFFEE7FAC),
            Color(0xFF008A17),
            Color(0xFF6A4CE2),
            Color(0xFFEC4647),
        )
        val expectedDark = listOf(
            Color(0xFF338CED),
            Color(0xFFE76624),
            Color(0xFF00A888),
            Color(0xFFD28E05),
            Color(0xFFE24D8B),
            Color(0xFF0AAC23),
            Color(0xFF9887EF),
            Color(0xFFEB6263),
        )

        assertEquals(8, lightRubricColors.criterionPalette.size)
        assertEquals(8, darkRubricColors.criterionPalette.size)
        assertEquals(8, lightRubricColors.criterionPalette.toSet().size)
        assertEquals(8, darkRubricColors.criterionPalette.toSet().size)

        expectedLight.forEachIndexed { index, expected ->
            assertEquals(expected, lightRubricColors.criterionColor(index))
        }
        expectedDark.forEachIndexed { index, expected ->
            assertEquals(expected, darkRubricColors.criterionColor(index))
        }

        assertEquals(expectedLight[0], lightRubricColors.criterionColor(8))
        assertEquals(expectedLight[2], lightRubricColors.criterionColor(10))
        assertEquals(expectedLight[7], lightRubricColors.criterionColor(-1))
        assertEquals(expectedDark[1], darkRubricColors.criterionColor(9))
        assertEquals(expectedDark[7], darkRubricColors.criterionColor(-1))
    }

    @Test
    fun subCriterionTintFractionHandlesSingleMultipleAndOutOfRangeCounts() {
        assertEquals(0.30f, subCriterionTintFraction(subIndex = 0, subCount = 1), absoluteTolerance = 1e-5f)
        assertEquals(0.30f, subCriterionTintFraction(subIndex = 0, subCount = 0), absoluteTolerance = 1e-5f)
        assertEquals(0.30f, subCriterionTintFraction(subIndex = 0, subCount = -3), absoluteTolerance = 1e-5f)

        assertEquals(0.12f, subCriterionTintFraction(subIndex = 0, subCount = 2), absoluteTolerance = 1e-5f)
        assertEquals(0.62f, subCriterionTintFraction(subIndex = 1, subCount = 2), absoluteTolerance = 1e-5f)

        assertEquals(0.12f, subCriterionTintFraction(subIndex = 0, subCount = 3), absoluteTolerance = 1e-5f)
        assertEquals(0.37f, subCriterionTintFraction(subIndex = 1, subCount = 3), absoluteTolerance = 1e-5f)
        assertEquals(0.62f, subCriterionTintFraction(subIndex = 2, subCount = 3), absoluteTolerance = 1e-5f)

        assertEquals(0.12f, subCriterionTintFraction(subIndex = -2, subCount = 4), absoluteTolerance = 1e-5f)
        assertEquals(0.62f, subCriterionTintFraction(subIndex = 99, subCount = 4), absoluteTolerance = 1e-5f)
    }

    @Test
    fun subCriterionColorMixesInSrgbTowardModeSpecificTintTarget() {
        // Light mode: blue #257DE0 (37, 125, 224) mixed 30% toward #FFFFFF (255, 255, 255)
        // r = 37 + (255 - 37) * 0.30 = 102.4, g = 125 + 130 * 0.30 = 164.0, b = 224 + 31 * 0.30 = 233.3
        val lightSingle = lightRubricColors.subCriterionColor(parentSiblingIndex = 0, subIndex = 0, subCount = 1)
            .convert(ColorSpaces.Srgb)
        assertColorChannelsNear(
            expectedRed = 102.4f / 255f,
            expectedGreen = 164.0f / 255f,
            expectedBlue = 233.3f / 255f,
            actual = lightSingle,
        )

        // Light mode 3 subs: index 1 gets 37% mix
        val lightMiddle = lightRubricColors.subCriterionColor(parentSiblingIndex = 0, subIndex = 1, subCount = 3)
            .convert(ColorSpaces.Srgb)
        assertColorChannelsNear(
            expectedRed = (37f + (255f - 37f) * 0.37f) / 255f,
            expectedGreen = (125f + (255f - 125f) * 0.37f) / 255f,
            expectedBlue = (224f + (255f - 224f) * 0.37f) / 255f,
            actual = lightMiddle,
        )

        // Dark mode: blue #338CED (51, 140, 237) mixed 30% toward #E2E3D8 (226, 227, 216)
        val darkSingle = darkRubricColors.subCriterionColor(parentSiblingIndex = 0, subIndex = 0, subCount = 1)
            .convert(ColorSpaces.Srgb)
        assertColorChannelsNear(
            expectedRed = (51f + (226f - 51f) * 0.30f) / 255f,
            expectedGreen = (140f + (227f - 140f) * 0.30f) / 255f,
            expectedBlue = (237f + (216f - 237f) * 0.30f) / 255f,
            actual = darkSingle,
        )

        // Delegation parity check
        assertEquals(
            darkRubricColors.subCriterionColor(darkRubricColors.criterionColor(2), subIndex = 1, subCount = 4),
            darkRubricColors.subCriterionColor(parentSiblingIndex = 2, subIndex = 1, subCount = 4),
        )
    }

    @Test
    fun levelRampMatchesSpecHasMonotonicLuminanceAndMeetsWcagAaContrast() {
        val expectedLight = listOf(
            LevelRampColor(Color(0xFF00504A), Color(0xFFFFFFFF)),
            LevelRampColor(Color(0xFF006A60), Color(0xFFFFFFFF)),
            LevelRampColor(Color(0xFF3B9B8F), Color(0xFF00201D)),
            LevelRampColor(Color(0xFF7CC7BC), Color(0xFF00201D)),
            LevelRampColor(Color(0xFFB9E6DF), Color(0xFF00201D)),
            LevelRampColor(Color(0xFFDFF3EF), Color(0xFF00201D)),
        )
        val expectedDark = listOf(
            LevelRampColor(Color(0xFFA0F2E5), Color(0xFF00201D)),
            LevelRampColor(Color(0xFF84D5C9), Color(0xFF00201D)),
            LevelRampColor(Color(0xFF4FA89C), Color(0xFF00201D)),
            LevelRampColor(Color(0xFF2A7A70), Color(0xFFE0FFF9)),
            LevelRampColor(Color(0xFF1D554E), Color(0xFFC8F5EE)),
            LevelRampColor(Color(0xFF173A36), Color(0xFFA0F2E5)),
        )

        assertEquals(expectedLight, lightRubricColors.levelRamp)
        assertEquals(expectedDark, darkRubricColors.levelRamp)
        assertEquals(expectedLight[0], lightRubricColors.levelRampColor(6))
        assertEquals(expectedDark[5], darkRubricColors.levelRampColor(-1))

        for (i in 0 until 5) {
            assertTrue(
                lightRubricColors.levelRamp[i].container.luminance() <
                    lightRubricColors.levelRamp[i + 1].container.luminance(),
                "Light ramp container luminance must increase monotonically from level ${i + 1} to ${i + 2}",
            )
            assertTrue(
                darkRubricColors.levelRamp[i].container.luminance() >
                    darkRubricColors.levelRamp[i + 1].container.luminance(),
                "Dark ramp container luminance must decrease monotonically from level ${i + 1} (brightest) to ${i + 2}",
            )
        }

        (lightRubricColors.levelRamp + darkRubricColors.levelRamp).forEachIndexed { idx, pair ->
            val ratio = contrastRatio(pair.container, pair.onContainer)
            assertTrue(ratio >= 4.5f, "Level ramp entry $idx failed WCAG AA contrast: $ratio")
        }
    }

    @Test
    fun warningRolesMeetWcagAaContrastInBothModes() {
        assertTrue(contrastRatio(lightRubricColors.warning, lightRubricColors.raisedCard) >= 4.5f)
        assertTrue(contrastRatio(lightRubricColors.warning, surfaceContainerLight) >= 4.5f)
        assertTrue(contrastRatio(lightRubricColors.onWarningContainer, lightRubricColors.warningContainer) >= 4.5f)

        assertTrue(contrastRatio(darkRubricColors.warning, darkRubricColors.raisedCard) >= 4.5f)
        assertTrue(contrastRatio(darkRubricColors.warning, surfaceContainerDark) >= 4.5f)
        assertTrue(contrastRatio(darkRubricColors.onWarningContainer, darkRubricColors.warningContainer) >= 4.5f)
    }

    @Test
    fun editingRoleIsTheDarkAccentInBothModesAndMeetsWcagAaContrast() {
        val expected = EditingColors(
            container = Color(0xFF006A60),
            onContainer = Color(0xFFFFFFFF),
            selected = Color(0xFF8EF4E7),
            onSelected = Color(0xFF00201D),
        )
        assertEquals(expected, lightRubricColors.editing)
        assertEquals(expected, darkRubricColors.editing)

        assertEquals(6.5f, contrastRatio(expected.container, expected.onContainer), absoluteTolerance = 0.05f)
        assertEquals(13.3f, contrastRatio(expected.selected, expected.onSelected), absoluteTolerance = 0.05f)
        // Clearly different from the neutral title of both modes.
        assertTrue(contrastRatio(expected.container, backgroundLight) >= 3f)
        assertTrue(contrastRatio(expected.container, backgroundDark) >= 2.5f)
    }

    private fun assertColorChannelsNear(
        expectedRed: Float,
        expectedGreen: Float,
        expectedBlue: Float,
        actual: Color,
        tolerance: Float = 0.004f,
    ) {
        assertEquals(expectedRed, actual.red, tolerance)
        assertEquals(expectedGreen, actual.green, tolerance)
        assertEquals(expectedBlue, actual.blue, tolerance)
        assertEquals(1f, actual.alpha, tolerance)
    }

    private fun contrastRatio(
        first: Color,
        second: Color,
    ): Float {
        val l1 = first.luminance()
        val l2 = second.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}

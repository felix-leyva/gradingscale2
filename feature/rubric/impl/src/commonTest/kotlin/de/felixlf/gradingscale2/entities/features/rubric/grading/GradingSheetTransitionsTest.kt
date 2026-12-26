package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.LENA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.rubric
import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput
import de.felixlf.gradingscale2.entities.rubric.ExactPercentParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradingSheetTransitionsTest {
    private val lenaGraded = setOf("range", "wordchoice", "accents")

    private fun afterChoice(
        sheet: GradingSheet?,
        criterionId: String = "conj",
        autoAdvance: Boolean = true,
        graded: Set<String> = lenaGraded,
    ) =
        GradingSheetTransitions.afterChoice(sheet, criterionId, autoAdvance, rubric, graded)

    @Test
    fun afterChoice_autoAdvance_movesToTheFirstUngradedLeafWithAnEmptyField() {
        assertEquals(GradingSheet.Level("structure", ""), afterChoice(GradingSheet.Level("conj", "72,5")))
    }

    @Test
    fun afterChoice_lastGap_closes() {
        assertNull(
            afterChoice(GradingSheet.Level("exec", ""), "exec", graded = setOf("range", "wordchoice", "accents", "conj", "structure")),
        )
    }

    @Test
    fun afterChoice_autoAdvanceOff_closes() {
        assertNull(afterChoice(GradingSheet.Level("conj", ""), autoAdvance = false))
    }

    @Test
    fun afterChoice_otherSheetOrOtherLeaf_isUnchanged() {
        assertEquals(GradingSheet.Students, afterChoice(GradingSheet.Students))
        assertEquals(GradingSheet.Calculation, afterChoice(GradingSheet.Calculation, autoAdvance = false))
        assertEquals(GradingSheet.Level("exec", "5"), afterChoice(GradingSheet.Level("exec", "5")))
        assertNull(afterChoice(null))
    }

    @Test
    fun afterClear_closesOnlyTheClearedLeafsSheet() {
        assertNull(GradingSheetTransitions.afterClear(GradingSheet.Level("accents", "88"), "accents"))
        assertEquals(GradingSheet.Level("conj", ""), GradingSheetTransitions.afterClear(GradingSheet.Level("conj", ""), "accents"))
        assertEquals(GradingSheet.Students, GradingSheetTransitions.afterClear(GradingSheet.Students, "accents"))
    }

    @Test
    fun prefill_showsTheStoredExactValue() {
        assertEquals("", GradingSheetTransitions.prefill(null))
        assertEquals("", GradingSheetTransitions.prefill(GradingTestFixtures.grade(LENA, "range", "de-1")))
        assertEquals("88", prefillOf(0.88))
        assertEquals("72.5", prefillOf(0.725))
        assertEquals("72.12", prefillOf(0.7212000000000001))
        assertEquals("100", prefillOf(1.0))
        assertEquals("0", prefillOf(0.0))
    }

    @Test
    fun prefill_parsedValueJustBelowAThreshold_readsAsTyped() {
        // ExactPercentParser.parse("91.99"): a plain cut would prefill "91.98".
        assertEquals("91.99", prefillOf(0.9198999999999999))
    }

    @Test
    fun prefill_roundTripsEveryTwoDecimalValueThroughTheParser() {
        (0..10_000).forEach { hundredths ->
            val text = "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
            val parsed = ExactPercentParser.parse(text) as ExactPercentInput.Valid
            assertEquals(parsed, ExactPercentParser.parse(prefillOf(parsed.fraction)), text)
        }
    }

    private fun prefillOf(exact: Double) = GradingSheetTransitions.prefill(GradingTestFixtures.grade(LENA, "accents", "de-2", exact))

    @Test
    fun prefill_offersNoDamagedValue() {
        listOf(1.0001, -0.0001, Double.NaN, Double.POSITIVE_INFINITY).forEach { damaged ->
            assertEquals("", prefillOf(damaged), "$damaged")
        }
    }
}

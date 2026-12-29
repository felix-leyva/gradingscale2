package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RubricCalculatorTest {

    private fun germanScale(): GradeScale = GradeScale(
        id = "de",
        gradeScaleName = "German grades 1–6",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.92, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-1"),
            Grade(namedGrade = "2", percentage = 0.81, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-2"),
            Grade(namedGrade = "3", percentage = 0.67, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-3"),
            Grade(namedGrade = "4", percentage = 0.50, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-4"),
            Grade(namedGrade = "5", percentage = 0.30, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-5"),
            Grade(namedGrade = "6", percentage = 0.00, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-6"),
        ),
    )

    private fun nestedRubric(levelMode: LevelMode = LevelMode.OnePerGrade): Rubric = Rubric(
        id = "r-oral",
        name = "Oral exam, year 9",
        subject = "Spanish",
        gradeScaleId = "de",
        levelMode = levelMode,
        criteria = persistentListOf(
            Criterion(
                id = "vocab",
                name = "Vocabulary",
                weight = 0.3,
                subCriteria = persistentListOf(
                    Criterion(id = "range", name = "Range", weight = 0.6),
                    Criterion(id = "word_choice", name = "Word choice", weight = 0.4),
                ),
            ),
            Criterion(
                id = "grammar",
                name = "Grammar",
                weight = 0.4,
                subCriteria = persistentListOf(
                    Criterion(id = "accents", name = "Accents", weight = 0.25),
                    Criterion(id = "conj", name = "Conjugation", weight = 0.5),
                    Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
                ),
            ),
            Criterion(
                id = "exec",
                name = "Execution",
                weight = 0.3,
            ),
        ),
    )

    @Test
    fun gradedPercentage_addsTheThresholdEpsilon_cappedAtOne() {
        assertEquals(0.8 + RubricCalculator.THRESHOLD_EPSILON, RubricCalculator.gradedPercentage(0.8))
        assertTrue(0.25 * 0.27 + 0.75 * 0.99 < 0.81)
        assertTrue(RubricCalculator.gradedPercentage(0.25 * 0.27 + 0.75 * 0.99) >= 0.81)
        assertEquals(1.0, RubricCalculator.gradedPercentage(1.0))
        assertEquals(1.0, RubricCalculator.gradedPercentage(1.0 - RubricCalculator.THRESHOLD_EPSILON / 2))
        assertEquals(RubricCalculator.THRESHOLD_EPSILON, RubricCalculator.gradedPercentage(0.0))
        assertTrue(RubricCalculator.gradedPercentage(Double.NaN).isNaN())
    }

    @Test
    fun workedExampleLenaHoffmannSpecSection6() {
        val scale = germanScale()
        val rubric = nestedRubric()

        // Spec §6 worked example:
        // Range = grade 1 (0.96), Word choice = grade 2 (0.86)
        // Accents = exact 88% (0.88), Conjugation = grade 4 (0.58), Sentence structure = exact 72.5% (0.725)
        // Execution = grade 1 (0.96)
        val grades = persistentListOf(
            CriterionGrade(evaluationId = "eval1", studentId = "lena", criterionId = "range", levelKey = "de-1"),
            CriterionGrade(evaluationId = "eval1", studentId = "lena", criterionId = "word_choice", levelKey = "de-2"),
            CriterionGrade(evaluationId = "eval1", studentId = "lena", criterionId = "accents", levelKey = "de-2", exactPercent = 0.88),
            CriterionGrade(evaluationId = "eval1", studentId = "lena", criterionId = "conj", levelKey = "de-4"),
            CriterionGrade(evaluationId = "eval1", studentId = "lena", criterionId = "structure", levelKey = "de-3", exactPercent = 0.725),
            CriterionGrade(evaluationId = "eval1", studentId = "lena", criterionId = "exec", levelKey = "de-1"),
        )

        val result = RubricCalculator.calculate(rubric, scale, grades)

        assertTrue(result.isFinal)
        assertFalse(result.isProvisional)
        assertEquals(6, result.gradedLeafCount)
        assertEquals(6, result.totalLeafCount)

        // Exact mathematical weighted average is 0.8405 (84.05 %); spec §6 displays 84.0 %
        // because JS Number.toFixed(1) rounds IEEE-754 84.049999999999997 down to 84.0.
        assertClose(0.8405, assertNotNull(result.finalPercentage))
        assertEquals("2", assertNotNull(result.finalGrade).namedGrade)

        val vocab = result.mainCriteria[0]
        assertEquals("vocab", vocab.criterionId)
        assertEquals(0.3, vocab.weight)
        assertTrue(vocab.isComplete)
        assertEquals("range", vocab.leaves[0].criterionId)
        assertEquals(2, vocab.gradedCount)
        assertEquals(2, vocab.totalCount)
        assertClose(0.92, assertNotNull(vocab.subtotalPercentage))
        assertEquals("1", assertNotNull(vocab.subtotalGrade).namedGrade)
        assertClose(0.276, assertNotNull(vocab.weightedContribution))
        assertClose(0.18, vocab.leaves[0].effectiveWeight)
        assertClose(0.96, assertNotNull(vocab.leaves[0].value))
        assertFalse(vocab.leaves[0].isExact)
        assertClose(0.12, vocab.leaves[1].effectiveWeight)
        assertClose(0.86, assertNotNull(vocab.leaves[1].value))
        assertFalse(vocab.leaves[1].isExact)

        val grammar = result.mainCriteria[1]
        assertTrue(grammar.isComplete)
        assertEquals(3, grammar.gradedCount)
        assertEquals(3, grammar.totalCount)
        assertClose(0.69125, assertNotNull(grammar.subtotalPercentage))
        assertEquals("3", assertNotNull(grammar.subtotalGrade).namedGrade)
        assertClose(0.2765, assertNotNull(grammar.weightedContribution))
        assertClose(0.1, grammar.leaves[0].effectiveWeight)
        assertClose(0.88, assertNotNull(grammar.leaves[0].value))
        assertTrue(grammar.leaves[0].isExact)
        assertClose(0.2, grammar.leaves[1].effectiveWeight)
        assertClose(0.58, assertNotNull(grammar.leaves[1].value))
        assertFalse(grammar.leaves[1].isExact)
        assertClose(0.1, grammar.leaves[2].effectiveWeight)
        assertClose(0.725, assertNotNull(grammar.leaves[2].value))
        assertTrue(grammar.leaves[2].isExact)

        val exec = result.mainCriteria[2]
        assertTrue(exec.isComplete)
        assertEquals(1, exec.gradedCount)
        assertEquals(1, exec.totalCount)
        assertClose(0.96, assertNotNull(exec.subtotalPercentage))
        assertEquals("1", assertNotNull(exec.subtotalGrade).namedGrade)
        assertClose(0.288, assertNotNull(exec.weightedContribution))
        assertClose(0.3, exec.leaves[0].effectiveWeight)
        assertEquals(0.3, exec.weight)
        // Leaf effective weights are fractions of the whole rubric.
        assertClose(1.0, result.mainCriteria.flatMap { it.leaves }.sumOf { it.effectiveWeight })
    }

    @Test
    fun provisionalVsFinalAndPartialMainCriteria() {
        val scale = germanScale()
        val rubric = nestedRubric()

        // 0 of 6 graded
        val emptyResult = RubricCalculator.calculate(rubric, scale, persistentListOf())
        assertFalse(emptyResult.isFinal)
        assertFalse(emptyResult.isProvisional)
        assertEquals(0, emptyResult.gradedLeafCount)
        assertEquals(6, emptyResult.totalLeafCount)
        assertNull(emptyResult.finalPercentage)
        assertNull(emptyResult.finalGrade)
        assertTrue(emptyResult.mainCriteria.all { !it.isComplete && it.subtotalPercentage == null })

        // 4 of 6 graded: Vocabulary complete (2/2), Grammar partial (1/3), Execution complete (1/1)
        val partialGrades = persistentListOf(
            CriterionGrade("e1", "s1", "range", "de-1"),
            CriterionGrade("e1", "s1", "word_choice", "de-2"),
            CriterionGrade("e1", "s1", "accents", "de-3"),
            CriterionGrade("e1", "s1", "exec", "de-2"),
        )
        val partial = RubricCalculator.calculate(rubric, scale, partialGrades)
        assertFalse(partial.isFinal)
        assertTrue(partial.isProvisional)
        assertEquals(4, partial.gradedLeafCount)
        assertEquals(6, partial.totalLeafCount)

        val vocab = partial.mainCriteria[0]
        assertTrue(vocab.isComplete)
        assertClose(0.92, assertNotNull(vocab.subtotalPercentage))

        val grammar = partial.mainCriteria[1]
        assertFalse(grammar.isComplete)
        assertEquals(1, grammar.gradedCount)
        assertEquals(3, grammar.totalCount)
        assertNull(grammar.subtotalPercentage)
        assertNull(grammar.subtotalGrade)
        assertNull(grammar.weightedContribution)

        // Expected provisional weighted average over graded leaves:
        // (0.18*0.96 + 0.12*0.86 + 0.10*0.735 + 0.30*0.86) / (0.18 + 0.12 + 0.10 + 0.30)
        val expectedPct = (0.18 * 0.96 + 0.12 * 0.86 + 0.10 * 0.735 + 0.30 * 0.86) / 0.70
        assertClose(expectedPct, assertNotNull(partial.finalPercentage))
        assertEquals("2", assertNotNull(partial.finalGrade).namedGrade)
    }

    @Test
    fun flatRubricAndCustomLevelModeCalculation() {
        val scale = germanScale()
        val customLevels = LevelMode.Custom(
            persistentListOf(
                CustomLevel(id = "L1", name = "Excellent", startPercent = 0.8),
                CustomLevel(id = "L2", name = "Good", startPercent = 0.6),
                CustomLevel(id = "L3", name = "Not yet", startPercent = 0.0),
            ),
        )
        val flatRubric = Rubric(
            id = "r-flat",
            name = "Flat",
            gradeScaleId = "de",
            levelMode = customLevels,
            criteria = persistentListOf(
                Criterion(id = "vocab", name = "Vocabulary", weight = 0.3),
                Criterion(id = "grammar", name = "Grammar", weight = 0.4),
                Criterion(id = "exec", name = "Execution", weight = 0.3),
            ),
        )
        // L1 midpoint = (0.80 + 1.0)/2 = 0.90; L2 midpoint = (0.60 + 0.79)/2 = 0.695; exact = 0.95
        val grades = persistentListOf(
            CriterionGrade("e1", "s1", "vocab", "L1"),
            CriterionGrade("e1", "s1", "grammar", "L2"),
            CriterionGrade("e1", "s1", "exec", "L1", exactPercent = 0.95),
        )
        val result = RubricCalculator.calculate(flatRubric, scale, grades)
        assertTrue(result.isFinal)
        assertFalse(result.mainCriteria[0].leaves[0].isExact)
        assertFalse(result.mainCriteria[1].leaves[0].isExact)
        assertTrue(result.mainCriteria[2].leaves[0].isExact)
        val expected = 0.30 * 0.90 + 0.40 * 0.695 + 0.30 * 0.95
        assertClose(expected, assertNotNull(result.finalPercentage))
        assertEquals("2", assertNotNull(result.finalGrade).namedGrade)
    }

    @Test
    fun avoidsIeee754UnderflowOnExactThresholdHitsAndFractionalTightScales() {
        // Hamburg STS7-STS10 style 1%-wide band at 0.48 with 0.3/0.4/0.3 weights: the weighted average can land
        // one ulp below 0.48 in IEEE-754.
        val hamburgScale = GradeScale(
            id = "hh",
            gradeScaleName = "Hamburg",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade("G2+", 0.48, "hh", "Hamburg", "hh-g2p"),
                Grade("G2-", 0.47, "hh", "Hamburg", "hh-g2m"),
                Grade("G6", 0.00, "hh", "Hamburg", "hh-g6"),
            ),
        )
        val flat304030 = Rubric(
            id = "r-hh",
            name = "HH",
            gradeScaleId = "hh",
            criteria = persistentListOf(
                Criterion("c1", "C1", 0.3),
                Criterion("c2", "C2", 0.4),
                Criterion("c3", "C3", 0.3),
            ),
        )
        val hhResult = RubricCalculator.calculate(
            flat304030,
            hamburgScale,
            persistentListOf(
                CriterionGrade("e1", "s1", "c1", "hh-g2p"),
                CriterionGrade("e1", "s1", "c2", "hh-g2p"),
                CriterionGrade("e1", "s1", "c3", "hh-g2p"),
            ),
        )
        assertEquals("G2+", assertNotNull(hhResult.finalGrade).namedGrade)

        // IHK style 1%-wide band at 0.82 -> 0.8199999999999998 in IEEE-754
        val ihkScale = GradeScale(
            id = "ihk",
            gradeScaleName = "IHK",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade("2,2", 0.83, "ihk", "IHK", "ihk-22"),
                Grade("2,3", 0.82, "ihk", "IHK", "ihk-23"),
                Grade("2,4", 0.81, "ihk", "IHK", "ihk-24"),
                Grade("6,0", 0.00, "ihk", "IHK", "ihk-60"),
            ),
        )
        val ihkResult = RubricCalculator.calculate(
            flat304030.copy(id = "r-ihk", gradeScaleId = "ihk"),
            ihkScale,
            persistentListOf(
                CriterionGrade("e1", "s1", "c1", "ihk-23"),
                CriterionGrade("e1", "s1", "c2", "ihk-23"),
                CriterionGrade("e1", "s1", "c3", "ihk-23"),
            ),
        )
        assertEquals("2,3", assertNotNull(ihkResult.finalGrade).namedGrade)

        // KMK Points 0-15: 80% on 7 pts (0.57) + 20% on 5 pts (0.47) = 0.55 (0.5499999999999999)
        val kmkScale = GradeScale(
            id = "kmk",
            gradeScaleName = "KMK",
            totalPoints = 15.0,
            grades = persistentListOf(
                Grade("8", 0.60, "kmk", "KMK", "k8"),
                Grade("7", 0.55, "kmk", "KMK", "k7"),
                Grade("6", 0.50, "kmk", "KMK", "k6"),
                Grade("5", 0.45, "kmk", "KMK", "k5"),
                Grade("0", 0.00, "kmk", "KMK", "k0"),
            ),
        )
        val kmkRubric = Rubric(
            id = "r-kmk",
            name = "KMK",
            gradeScaleId = "kmk",
            criteria = persistentListOf(
                Criterion("c1", "C1", 0.8),
                Criterion("c2", "C2", 0.2),
            ),
        )
        val kmkResult = RubricCalculator.calculate(
            kmkRubric,
            kmkScale,
            persistentListOf(
                CriterionGrade("e1", "s1", "c1", "k7"),
                CriterionGrade("e1", "s1", "c2", "k5"),
            ),
        )
        assertEquals("7", assertNotNull(kmkResult.finalGrade).namedGrade)

        // Provisional underflow: (0.1*0.30 + 0.1*0.30 + 0.1*0.30)/0.3 can land just below 0.30
        val provisionalScale = germanScale()
        val threeOfFourRubric = Rubric(
            id = "r-prov",
            name = "Prov",
            gradeScaleId = "de",
            criteria = persistentListOf(
                Criterion("c1", "C1", 0.1),
                Criterion("c2", "C2", 0.1),
                Criterion("c3", "C3", 0.1),
                Criterion("c4", "C4", 0.7),
            ),
        )
        val provResult = RubricCalculator.calculate(
            threeOfFourRubric,
            provisionalScale,
            persistentListOf(
                CriterionGrade("e1", "s1", "c1", "de-1", exactPercent = 0.30),
                CriterionGrade("e1", "s1", "c2", "de-1", exactPercent = 0.30),
                CriterionGrade("e1", "s1", "c3", "de-1", exactPercent = 0.30),
            ),
        )
        assertEquals("5", assertNotNull(provResult.finalGrade).namedGrade)

        // Continuous narrow fractional scale round-trip: A = 0.951 below A+ = 0.954
        val tightScale = GradeScale(
            id = "tight",
            gradeScaleName = "Tight",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade("A+", 0.954, "tight", "Tight", "t1"),
                Grade("A", 0.951, "tight", "Tight", "t2"),
                Grade("F", 0.0, "tight", "Tight", "t3"),
            ),
        )
        val tightRubric = Rubric(
            id = "r-tight",
            name = "Tight",
            gradeScaleId = "tight",
            criteria = persistentListOf(Criterion("c1", "All", 1.0)),
        )
        val tightResult = RubricCalculator.calculate(
            tightRubric,
            tightScale,
            persistentListOf(CriterionGrade("e1", "s1", "c1", "t2")),
        )
        assertEquals("A", assertNotNull(tightResult.finalGrade).namedGrade)
        assertEquals("A", assertNotNull(tightResult.mainCriteria[0].subtotalGrade).namedGrade)
    }

    @Test
    fun thirdsAtGradeThresholdResolveToThresholdGrade() {
        val scale = germanScale()
        // Distractor: an ungraded zero-weight main listed first must not change the result.
        val thirdsRubric = Rubric(
            id = "r-thirds",
            name = "Thirds",
            gradeScaleId = "de",
            criteria = persistentListOf(
                Criterion("zero", "Zero", 0.0),
                Criterion("a", "A", 1.0 / 3.0),
                Criterion("b", "B", 1.0 / 3.0),
                Criterion("c", "C", 1.0 / 3.0),
            ),
        )

        fun allExact(value: Double) = persistentListOf(
            CriterionGrade("e1", "s1", "a", "any", exactPercent = value),
            CriterionGrade("e1", "s1", "b", "any", exactPercent = value),
            CriterionGrade("e1", "s1", "c", "any", exactPercent = value),
        )

        // 3 × (1/3 × 0.67) = 0.6699999999999999: still grade "3" thanks to THRESHOLD_EPSILON.
        val at67 = RubricCalculator.calculate(thirdsRubric, scale, allExact(0.67))
        val final67 = assertNotNull(at67.finalPercentage)
        assertClose(0.67, final67)
        assertTrue(final67 < 0.67)
        assertEquals("3", assertNotNull(at67.finalGrade).namedGrade)
        assertTrue(at67.isProvisional)

        val at92 = RubricCalculator.calculate(thirdsRubric, scale, allExact(0.92))
        val final92 = assertNotNull(at92.finalPercentage)
        assertClose(0.92, final92)
        assertTrue(final92 < 0.92)
        assertEquals("1", assertNotNull(at92.finalGrade).namedGrade)
        assertEquals("1", assertNotNull(at92.mainCriteria[1].subtotalGrade).namedGrade)

        // Main 0.5 with sub thirds (0.9, 0.6, 0.3) + leaf main 0.5 (0.6) -> subtotal 0.6, final 0.6 -> grade "4".
        val nested = Rubric(
            id = "r-nested-thirds",
            name = "Nested thirds",
            gradeScaleId = "de",
            criteria = persistentListOf(
                Criterion(
                    id = "m1",
                    name = "M1",
                    weight = 0.5,
                    subCriteria = persistentListOf(
                        Criterion("s1", "S1", 1.0 / 3.0),
                        Criterion("s2", "S2", 1.0 / 3.0),
                        Criterion("s3", "S3", 1.0 / 3.0),
                    ),
                ),
                Criterion("m2", "M2", 0.5),
            ),
        )
        val nestedResult = RubricCalculator.calculate(
            nested,
            scale,
            persistentListOf(
                CriterionGrade("e1", "s1", "s1", "any", exactPercent = 0.9),
                CriterionGrade("e1", "s1", "s2", "any", exactPercent = 0.6),
                CriterionGrade("e1", "s1", "s3", "any", exactPercent = 0.3),
                CriterionGrade("e1", "s1", "m2", "any", exactPercent = 0.6),
            ),
        )
        assertTrue(nestedResult.isFinal)
        assertClose(0.6, assertNotNull(nestedResult.mainCriteria[0].subtotalPercentage))
        assertClose(0.3, assertNotNull(nestedResult.mainCriteria[0].weightedContribution))
        assertClose(1.0 / 6.0, nestedResult.mainCriteria[0].leaves[0].effectiveWeight)
        assertClose(0.6, assertNotNull(nestedResult.finalPercentage))
        assertEquals("4", assertNotNull(nestedResult.finalGrade).namedGrade)
    }

    @Test
    fun partialGradingWithThirdsIsProvisional() {
        val rubric = Rubric(
            id = "r-thirds",
            name = "Thirds",
            gradeScaleId = "de",
            criteria = persistentListOf(
                Criterion("a", "A", 1.0 / 3.0),
                Criterion(
                    id = "b",
                    name = "B",
                    weight = 1.0 / 3.0,
                    subCriteria = persistentListOf(Criterion("b1", "B1", 0.5), Criterion("b2", "B2", 0.5)),
                ),
                Criterion("c", "C", 1.0 / 3.0),
            ),
        )
        val result = RubricCalculator.calculate(
            rubric,
            germanScale(),
            persistentListOf(
                CriterionGrade("e1", "s1", "a", "any", exactPercent = 0.9),
                CriterionGrade("e1", "s1", "b1", "any", exactPercent = 0.3),
                CriterionGrade("e1", "s1", "c", "any", exactPercent = 0.6),
            ),
        )
        assertTrue(result.isProvisional)
        assertNull(result.mainCriteria[1].subtotalPercentage)
        assertNull(result.mainCriteria[1].weightedContribution)
        // Graded weight = 1/3 + 1/6 + 1/3 = 5/6.
        assertClose((0.9 / 3.0 + 0.3 / 6.0 + 0.6 / 3.0) / (5.0 / 6.0), assertNotNull(result.finalPercentage))
        assertClose(0.66, assertNotNull(result.finalPercentage))

        // 2 of 3 thirds graded (Σw = 2/3) -> mean of the graded values.
        val twoOfThree = RubricCalculator.calculate(
            rubric,
            germanScale(),
            persistentListOf(
                CriterionGrade("e1", "s1", "a", "any", exactPercent = 0.9),
                CriterionGrade("e1", "s1", "c", "any", exactPercent = 0.6),
            ),
        )
        assertTrue(twoOfThree.isProvisional)
        assertEquals(2, twoOfThree.gradedLeafCount)
        assertClose(0.75, assertNotNull(twoOfThree.finalPercentage))
        assertEquals("3", assertNotNull(twoOfThree.finalGrade).namedGrade)
    }

    @Test
    fun rejectsMixedStudentsOrDuplicateCriteriaAndValidatesRubricLevel() {
        val scale = germanScale()
        val rubric = nestedRubric()

        assertFailsWith<IllegalArgumentException> {
            RubricCalculator.calculate(
                rubric,
                scale,
                persistentListOf(
                    CriterionGrade("e1", "s1", "range", "de-1"),
                    CriterionGrade("e1", "s2", "word_choice", "de-2"),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            RubricCalculator.calculate(
                rubric,
                scale,
                persistentListOf(
                    CriterionGrade("e1", "s1", "range", "de-1"),
                    CriterionGrade("e2", "s1", "word_choice", "de-2"),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            RubricCalculator.calculate(
                rubric,
                scale,
                persistentListOf(
                    CriterionGrade("e1", "s1", "range", "de-1"),
                    CriterionGrade("e1", "s1", "range", "de-2"),
                ),
            )
        }

        // Duplicate level keys resolve consistently (first wins) in both leafValue and calculate
        val dupRubric = Rubric(
            id = "r-dup",
            name = "Dup",
            gradeScaleId = "de",
            levelMode = LevelMode.Custom(
                persistentListOf(
                    CustomLevel("L1", "High", 0.8),
                    CustomLevel("L1", "Low", 0.0),
                ),
            ),
            criteria = persistentListOf(Criterion("c1", "All", 1.0)),
        )
        val dupGrade = CriterionGrade("e1", "s1", "c1", "L1")
        val dupLevels = Levels.forRubric(dupRubric, scale)
        val leafVal = assertNotNull(RubricCalculator.leafValue(dupGrade, dupLevels))
        val calcVal = assertNotNull(
            RubricCalculator.calculate(dupRubric, scale, persistentListOf(dupGrade)).finalPercentage,
        )
        assertClose(0.90, leafVal)
        assertClose(leafVal, calcVal)

        // RubricLevel invariants (boundaries 0.0..1.0 and start == end are valid)
        assertEquals(0.5, RubricLevel("k", "n", 0.0, 1.0).midpoint)
        assertEquals(0.28, RubricLevel("k", "n", 0.28, 0.28).midpoint)
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", -0.01, 0.5) }
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", Double.NaN, 0.5) }
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", 0.0, Double.POSITIVE_INFINITY) }
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", 1.01, 1.01) }
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", 0.6, 0.5) }
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", 0.0, 1.01) }
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", 0.0, 0.5, midpoint = Double.NaN) }
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", 0.0, 0.5, midpoint = 1.1) }
        assertFailsWith<IllegalArgumentException> { RubricLevel("k", "n", 0.0, 0.5, midpoint = -0.1) }
    }

    @Test
    fun edgeCasesZeroWeightsUnknownLevelsAndEmptyModels() {
        val scale = germanScale()

        // Effective weight checks
        assertClose(0.18, RubricCalculator.effectiveWeight(0.3, 0.6))
        assertClose(0.2, RubricCalculator.effectiveWeight(0.4, 0.5))
        assertClose(1.0 / 9.0, RubricCalculator.effectiveWeight(1.0 / 3.0, 1.0 / 3.0))
        assertEquals(0.0, RubricCalculator.effectiveWeight(0.0, 1.0))
        assertEquals(0.0, RubricCalculator.effectiveWeight(1.0, 0.0))
        assertEquals(1.0, RubricCalculator.effectiveWeight(1.0, 1.0))
        listOf(-0.1, 1.1, Double.NaN, Double.POSITIVE_INFINITY).forEach { invalid ->
            assertFailsWith<IllegalArgumentException>("main $invalid") { RubricCalculator.effectiveWeight(invalid, 0.5) }
            assertFailsWith<IllegalArgumentException>("sub $invalid") { RubricCalculator.effectiveWeight(0.5, invalid) }
        }

        // Only a 0-weight leaf graded -> gradedLeafCount = 1, finalPercentage = null (no NaN)
        val zeroWeightRubric = Rubric(
            id = "r-zw",
            name = "Zero weight",
            gradeScaleId = "de",
            criteria = persistentListOf(
                Criterion(id = "c1", name = "Main", weight = 1.0),
                Criterion(id = "c2", name = "Bonus", weight = 0.0),
            ),
        )
        val onlyZeroGraded = RubricCalculator.calculate(
            zeroWeightRubric,
            scale,
            persistentListOf(CriterionGrade("e1", "s1", "c2", "de-1")),
        )
        assertEquals(1, onlyZeroGraded.gradedLeafCount)
        assertTrue(onlyZeroGraded.isProvisional)
        assertNull(onlyZeroGraded.finalPercentage)
        assertNull(onlyZeroGraded.finalGrade)

        // Unknown levelKey without exactPercent is treated as ungraded; with exactPercent uses exactPercent
        val unknownLevelResult = RubricCalculator.calculate(
            zeroWeightRubric,
            scale,
            persistentListOf(
                CriterionGrade("e1", "s1", "c1", "missing-key"),
                CriterionGrade("e1", "s1", "c2", "missing-key", exactPercent = 0.5),
            ),
        )
        assertNull(unknownLevelResult.mainCriteria[0].leaves[0].value)
        assertClose(0.5, assertNotNull(unknownLevelResult.mainCriteria[1].leaves[0].value))

        // leafValue direct check
        val levels = Levels.forGradeScale(scale)
        assertClose(0.77, assertNotNull(RubricCalculator.leafValue(CriterionGrade("e", "s", "c", "de-1", 0.77), levels)))
        assertClose(0.96, assertNotNull(RubricCalculator.leafValue(CriterionGrade("e", "s", "c", "de-1"), levels)))
        assertNull(RubricCalculator.leafValue(CriterionGrade("e", "s", "c", "unknown"), levels))

        // Empty rubric & empty scale
        val emptyRubric = Rubric(id = "empty", name = "Empty", gradeScaleId = "de", criteria = persistentListOf())
        val emptyRubricResult = RubricCalculator.calculate(emptyRubric, scale, persistentListOf())
        assertFalse(emptyRubricResult.isFinal)
        assertFalse(emptyRubricResult.isProvisional)
        assertNull(emptyRubricResult.finalPercentage)

        val emptyScale = GradeScale(id = "es", gradeScaleName = "Empty", totalPoints = 10.0, grades = persistentListOf())
        val emptyScaleResult = RubricCalculator.calculate(
            zeroWeightRubric,
            emptyScale,
            persistentListOf(
                CriterionGrade("e1", "s1", "c1", "any", exactPercent = 0.8),
                CriterionGrade("e1", "s1", "c2", "any", exactPercent = 0.8),
            ),
        )
        assertTrue(emptyScaleResult.isFinal)
        assertClose(0.8, assertNotNull(emptyScaleResult.finalPercentage))
        assertNull(emptyScaleResult.finalGrade)
    }

    private fun assertClose(expected: Double, actual: Double, tolerance: Double = 1e-9) {
        assertTrue(
            abs(expected - actual) <= tolerance,
            "Expected $expected ± $tolerance, got $actual",
        )
    }

    private fun damagedCaseGrade(criterionId: String, levelKey: String = "de-1", exact: Double? = null) =
        CriterionGrade(evaluationId = "eval1", studentId = "lena", criterionId = criterionId, levelKey = levelKey, exactPercent = exact)

    @Test
    fun damagedGradesCountAsUngradedNextToGoodOnes() {
        val grades = persistentListOf(
            damagedCaseGrade("range", exact = 1.5),
            damagedCaseGrade("word_choice", levelKey = "de-2"),
            damagedCaseGrade("accents", exact = -0.5),
            damagedCaseGrade("conj", exact = 0.8),
            damagedCaseGrade("exec", exact = Double.POSITIVE_INFINITY),
        )

        val result = RubricCalculator.calculate(nestedRubric(), germanScale(), grades)

        val vocab = result.mainCriteria[0]
        assertEquals(1, vocab.damagedCount)
        assertEquals(1, vocab.gradedCount)
        assertNull(vocab.subtotalPercentage)
        assertTrue(vocab.leaves[0].isDamaged)
        // Not the midpoint of its level, which would invent a grade.
        assertNull(vocab.leaves[0].value)
        assertFalse(vocab.leaves[0].isExact)
        assertFalse(vocab.leaves[1].isDamaged)
        val exec = result.mainCriteria[2]
        assertEquals(1, exec.damagedCount)
        assertEquals(0, exec.gradedCount)
        assertNull(exec.subtotalPercentage)
        assertEquals(3, result.damagedCount)
        assertEquals(2, result.gradedLeafCount)
        assertTrue(result.isProvisional)
        // Only the two readable grades: word choice (de-2, 0.86) at 0.12 and conjugation 0.8 at 0.2.
        assertClose((0.12 * 0.86 + 0.2 * 0.8) / 0.32, assertNotNull(result.finalPercentage))
    }

    @Test
    fun onlyDamagedGradesGiveNoResult() {
        val grades = persistentListOf(damagedCaseGrade("range", exact = 1.0001), damagedCaseGrade("exec", exact = -0.0001))

        val result = RubricCalculator.calculate(nestedRubric(), germanScale(), grades)

        assertEquals(2, result.damagedCount)
        assertEquals(0, result.gradedLeafCount)
        assertNull(result.finalPercentage)
        assertNull(result.finalGrade)
        assertFalse(result.isProvisional)
        assertFalse(result.isFinal)
    }

    @Test
    fun leafValueIsNullForADamagedGradeWhoseLevelExists() {
        val levels = Levels.forRubric(nestedRubric(), germanScale())

        assertNull(RubricCalculator.leafValue(damagedCaseGrade("range", levelKey = "de-2", exact = 1.5), levels))
        assertEquals(1.0, RubricCalculator.leafValue(damagedCaseGrade("range", levelKey = "de-2", exact = 1.0), levels))
        assertEquals(0.0, RubricCalculator.leafValue(damagedCaseGrade("range", levelKey = "de-2", exact = 0.0), levels))
    }

    @Test
    fun aGradeWhoseLevelIsGoneCountsAsUngradedNextToGoodOnes() {
        val grades = persistentListOf(
            damagedCaseGrade("range", levelKey = "de-2"),
            damagedCaseGrade("word_choice", levelKey = "gone"),
            damagedCaseGrade("accents", levelKey = "gone"),
            damagedCaseGrade("conj", levelKey = "de-2"),
        )

        val result = RubricCalculator.calculate(nestedRubric(), germanScale(), grades)

        val vocab = result.mainCriteria[0]
        assertEquals(1, vocab.levelGoneCount)
        assertEquals(1, vocab.gradedCount)
        assertNull(vocab.subtotalPercentage)
        assertFalse(vocab.leaves[0].isLevelGone)
        assertTrue(vocab.leaves[1].isLevelGone)
        assertNull(vocab.leaves[1].value)
        assertFalse(vocab.leaves[1].isDamaged)
        // A criterion without a stored grade is not one whose level is gone.
        assertFalse(result.mainCriteria[2].leaves[0].isLevelGone)
        assertEquals(2, result.levelGoneCount)
        assertEquals(0, result.damagedCount)
        assertEquals(2, result.gradedLeafCount)
        // Only range (0.18) and conjugation (0.2), both on de-2.
        assertClose(0.86, assertNotNull(result.finalPercentage))
    }

    /** #122, Q1: the number the teacher typed is still right, only its label changed. */
    @Test
    fun anExactPercentageCountsAlsoWhenItsLevelIsGone() {
        val grades = persistentListOf(damagedCaseGrade("range", levelKey = "gone", exact = 0.0))

        val result = RubricCalculator.calculate(nestedRubric(), germanScale(), grades)

        assertEquals(0.0, result.mainCriteria[0].leaves[0].value)
        assertFalse(result.mainCriteria[0].leaves[0].isLevelGone)
        assertEquals(0, result.levelGoneCount)
        assertEquals(1, result.gradedLeafCount)
    }

    @Test
    fun aDamagedGradeWithAGoneLevelCountsOnlyAsDamaged() {
        val grades = persistentListOf(damagedCaseGrade("range", levelKey = "gone", exact = 1.5))

        val result = RubricCalculator.calculate(nestedRubric(), germanScale(), grades)

        assertEquals(1, result.damagedCount)
        assertEquals(0, result.levelGoneCount)
        assertFalse(result.mainCriteria[0].leaves[0].isLevelGone)
    }

    @Test
    fun onlyGoneLevelsGiveNoResult_andChoosingAgainCounts() {
        val gone = persistentListOf(damagedCaseGrade("range", levelKey = "gone"), damagedCaseGrade("exec", levelKey = "gone"))

        val before = RubricCalculator.calculate(nestedRubric(), germanScale(), gone)
        val after = RubricCalculator.calculate(
            nestedRubric(),
            germanScale(),
            persistentListOf(gone[0], damagedCaseGrade("exec", levelKey = "de-2")),
        )

        assertNull(before.finalPercentage)
        assertNull(before.finalGrade)
        assertFalse(before.isProvisional)
        assertEquals(2, before.levelGoneCount)
        assertEquals(1, after.levelGoneCount)
        assertClose(0.86, assertNotNull(after.finalPercentage))
    }
}

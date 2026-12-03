package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricModelsTest {

    @Test
    fun criterionAllowsValidWeightsAndBlankNames() {
        val zeroWeight = Criterion(id = "c1", name = "", weight = 0)
        val halfWeight = Criterion(id = "c2", name = "   ", weight = 50)
        val fullWeight = Criterion(id = "c3", name = "Grammar", weight = 100)

        assertEquals(0, zeroWeight.weight)
        assertEquals(50, halfWeight.weight)
        assertEquals(100, fullWeight.weight)
        assertTrue(zeroWeight.isLeaf)
        assertTrue(halfWeight.isLeaf)
        assertTrue(fullWeight.isLeaf)
    }

    @Test
    fun criterionRejectsWeightsOutsideZeroToHundred() {
        assertFailsWith<IllegalArgumentException> {
            Criterion(id = "c1", name = "Negative", weight = -1)
        }
        assertFailsWith<IllegalArgumentException> {
            Criterion(id = "c2", name = "Over", weight = 101)
        }
    }

    @Test
    fun criterionAllowsValidSubCriteriaSummingToHundred() {
        val singleSub = Criterion(
            id = "m1",
            name = "Vocabulary",
            weight = 100,
            subCriteria = persistentListOf(
                Criterion(id = "s1", name = "Range", weight = 100),
            ),
        )
        val twoSubs = Criterion(
            id = "m2",
            name = "Vocabulary",
            weight = 60,
            subCriteria = persistentListOf(
                Criterion(id = "s1", name = "Range", weight = 60),
                Criterion(id = "s2", name = "Word choice", weight = 40),
            ),
        )
        val withZeroSub = Criterion(
            id = "m3",
            name = "Execution",
            weight = 40,
            subCriteria = persistentListOf(
                Criterion(id = "s3", name = "Fluency", weight = 100),
                Criterion(id = "s4", name = "Pronunciation", weight = 0),
            ),
        )

        assertFalse(singleSub.isLeaf)
        assertFalse(twoSubs.isLeaf)
        assertFalse(withZeroSub.isLeaf)
    }

    @Test
    fun criterionRejectsSubCriteriaNotSummingToHundred() {
        assertFailsWith<IllegalArgumentException> {
            Criterion(
                id = "m1",
                name = "Grammar",
                weight = 50,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "Accents", weight = 60),
                    Criterion(id = "s2", name = "Conjugation", weight = 30),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Criterion(
                id = "m2",
                name = "Grammar",
                weight = 50,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "Accents", weight = 60),
                    Criterion(id = "s2", name = "Conjugation", weight = 50),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Criterion(
                id = "m3",
                name = "Grammar",
                weight = 50,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "Accents", weight = 0),
                ),
            )
        }
    }

    @Test
    fun criterionRejectsNestingDeeperThanTwoLevels() {
        val subWithChild = Criterion(
            id = "sub",
            name = "Sub",
            weight = 100,
            subCriteria = persistentListOf(
                Criterion(id = "subsub", name = "Sub-sub", weight = 100),
            ),
        )

        assertFailsWith<IllegalArgumentException> {
            Criterion(
                id = "main",
                name = "Main",
                weight = 100,
                subCriteria = persistentListOf(subWithChild),
            )
        }
    }

    @Test
    fun rubricAllowsBlankNameEmptyCriteriaAndValidMainCriteriaWeights() {
        val emptyDraft = Rubric(
            id = "r1",
            name = "",
            gradeScaleId = "gs1",
            criteria = persistentListOf(),
            isDraft = true,
        )
        val singleMain = Rubric(
            id = "r2",
            name = "   ",
            gradeScaleId = "gs1",
            criteria = persistentListOf(
                Criterion(id = "c1", name = "", weight = 100),
            ),
        )
        val multipleMains = Rubric(
            id = "r3",
            name = "Oral exam",
            gradeScaleId = "gs1",
            criteria = persistentListOf(
                Criterion(id = "c1", name = "Vocabulary", weight = 30),
                Criterion(id = "c2", name = "Grammar", weight = 40),
                Criterion(id = "c3", name = "Execution", weight = 30),
            ),
        )
        val withZeroMain = Rubric(
            id = "r4",
            name = "Zero sibling",
            gradeScaleId = "gs1",
            criteria = persistentListOf(
                Criterion(id = "c1", name = "A", weight = 100),
                Criterion(id = "c2", name = "B", weight = 0),
            ),
        )

        assertTrue(emptyDraft.isDraft)
        assertEquals("", singleMain.criteria.first().name)
        assertEquals(3, multipleMains.criteria.size)
        assertEquals(2, withZeroMain.criteria.size)
    }

    @Test
    fun rubricRejectsMainCriteriaNotSummingToHundred() {
        assertFailsWith<IllegalArgumentException> {
            Rubric(
                id = "r1",
                name = "Invalid sum low",
                gradeScaleId = "gs1",
                criteria = persistentListOf(
                    Criterion(id = "c1", name = "A", weight = 30),
                    Criterion(id = "c2", name = "B", weight = 40),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Rubric(
                id = "r2",
                name = "Invalid sum high",
                gradeScaleId = "gs1",
                criteria = persistentListOf(
                    Criterion(id = "c1", name = "A", weight = 60),
                    Criterion(id = "c2", name = "B", weight = 50),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Rubric(
                id = "r3",
                name = "Invalid sum zero",
                gradeScaleId = "gs1",
                criteria = persistentListOf(
                    Criterion(id = "c1", name = "A", weight = 0),
                ),
            )
        }
    }

    @Test
    fun criterionGradeAllowsValidExactPercentOrNull() {
        val noExact = CriterionGrade(
            evaluationId = "e1",
            studentId = "st1",
            criterionId = "c1",
            levelKey = "g1",
            exactPercent = null,
        )
        val minExact = noExact.copy(exactPercent = 0.0)
        val midExact = noExact.copy(exactPercent = 0.725)
        val maxExact = noExact.copy(exactPercent = 1.0)

        assertEquals(null, noExact.exactPercent)
        assertEquals(0.0, minExact.exactPercent)
        assertEquals(0.725, midExact.exactPercent)
        assertEquals(1.0, maxExact.exactPercent)
    }

    @Test
    fun criterionGradeRejectsOutOfRangeOrNonFiniteExactPercent() {
        val invalidValues = listOf(
            -0.001,
            1.001,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
        )
        invalidValues.forEach { invalid ->
            assertFailsWith<IllegalArgumentException> {
                CriterionGrade(
                    evaluationId = "e1",
                    studentId = "st1",
                    criterionId = "c1",
                    levelKey = "g1",
                    exactPercent = invalid,
                )
            }
        }
    }

    @Test
    fun customLevelsDescriptorsStudentsAndEvaluationsAllowBlankOrUnvalidatedStates() {
        val emptyCustom = LevelMode.Custom(levels = persistentListOf())
        val unvalidatedLevel = CustomLevel(id = "l1", name = "", startPercent = 120)
        val blankDescriptor = Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "l1", text = "")
        val blankStudent = Student(id = "s1", name = "")
        val evaluation = Evaluation(
            id = "e1",
            rubricId = "r1",
            name = "",
            groupName = "",
            students = persistentListOf(blankStudent),
        )

        assertTrue(emptyCustom.levels.isEmpty())
        assertEquals("", unvalidatedLevel.name)
        assertEquals("", blankDescriptor.text)
        assertEquals(1, evaluation.students.size)
    }

    @Test
    fun serializationRoundTripsPreserveRubricModels() {
        val rubricOnePerGrade = Rubric(
            id = "r1",
            name = "Oral exam, year 9",
            subject = "Spanish",
            gradeScaleId = "de-1-6",
            levelMode = LevelMode.OnePerGrade,
            criteria = persistentListOf(
                Criterion(
                    id = "c1",
                    name = "Vocabulary",
                    weight = 30,
                    subCriteria = persistentListOf(
                        Criterion(id = "c1a", name = "Range", weight = 60),
                        Criterion(id = "c1b", name = "Word choice", weight = 40),
                    ),
                ),
                Criterion(id = "c2", name = "Grammar", weight = 40),
                Criterion(id = "c3", name = "Execution", weight = 30),
            ),
            descriptors = persistentListOf(
                Descriptor(rubricId = "r1", criterionId = "c1a", levelKey = "g1", text = "Rich and precise"),
            ),
            isDraft = false,
        )
        val rubricCustom = rubricOnePerGrade.copy(
            id = "r2",
            levelMode = LevelMode.Custom(
                levels = persistentListOf(
                    CustomLevel(id = "cl1", name = "Excellent", startPercent = 80),
                    CustomLevel(id = "cl2", name = "Not yet", startPercent = 0),
                ),
            ),
            isDraft = true,
        )
        val evaluation = Evaluation(
            id = "ev1",
            rubricId = "r1",
            name = "Spanish oral exam",
            groupName = "9b",
            students = persistentListOf(
                Student(id = "s1", name = "Lena Hoffmann"),
                Student(id = "s2", name = "Jonas Weber"),
            ),
        )
        val gradeWithoutExact = CriterionGrade(
            evaluationId = "ev1",
            studentId = "s1",
            criterionId = "c1a",
            levelKey = "g1",
            exactPercent = null,
        )
        val gradeWithExact = gradeWithoutExact.copy(
            criterionId = "c2",
            exactPercent = 0.725,
        )

        val encodedRubricOne = Json.encodeToString(rubricOnePerGrade)
        assertEquals(rubricOnePerGrade, Json.decodeFromString<Rubric>(encodedRubricOne))

        val encodedRubricCustom = Json.encodeToString(rubricCustom)
        assertEquals(rubricCustom, Json.decodeFromString<Rubric>(encodedRubricCustom))

        val encodedEval = Json.encodeToString(evaluation)
        assertEquals(evaluation, Json.decodeFromString<Evaluation>(encodedEval))

        val encodedGradeNoExact = Json.encodeToString(gradeWithoutExact)
        assertEquals(gradeWithoutExact, Json.decodeFromString<CriterionGrade>(encodedGradeNoExact))

        val encodedGradeExact = Json.encodeToString(gradeWithExact)
        assertEquals(gradeWithExact, Json.decodeFromString<CriterionGrade>(encodedGradeExact))
    }
}

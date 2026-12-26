package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricModelsTest {

    @Test
    fun criterionAllowsValidWeightsAndBlankNames() {
        val zeroWeight = Criterion(id = "c1", name = "", weight = 0.0)
        val halfWeight = Criterion(id = "c2", name = "   ", weight = 0.5)
        val fullWeight = Criterion(id = "c3", name = "Grammar", weight = 1.0)

        assertEquals(0.0, zeroWeight.weight)
        assertEquals(0.5, halfWeight.weight)
        assertEquals(1.0, fullWeight.weight)
        assertTrue(zeroWeight.isLeaf)
        assertTrue(halfWeight.isLeaf)
        assertTrue(fullWeight.isLeaf)
    }

    @Test
    fun criterionRejectsWeightsOutsideZeroToOneOrNonFinite() {
        listOf(-0.0001, 1.0001, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { weight ->
            assertFailsWith<IllegalArgumentException>("weight $weight") {
                Criterion(id = "c1", name = "Out of range", weight = weight)
            }
        }
    }

    @Test
    fun criterionAllowsValidSubCriteriaSummingToOne() {
        val singleSub = Criterion(
            id = "m1",
            name = "Vocabulary",
            weight = 1.0,
            subCriteria = persistentListOf(
                Criterion(id = "s1", name = "Range", weight = 1.0),
            ),
        )
        val twoSubs = Criterion(
            id = "m2",
            name = "Vocabulary",
            weight = 0.6,
            subCriteria = persistentListOf(
                Criterion(id = "s1", name = "Range", weight = 0.6),
                Criterion(id = "s2", name = "Word choice", weight = 0.4),
            ),
        )
        val withZeroSub = Criterion(
            id = "m3",
            name = "Execution",
            weight = 0.4,
            subCriteria = persistentListOf(
                Criterion(id = "s3", name = "Fluency", weight = 1.0),
                Criterion(id = "s4", name = "Pronunciation", weight = 0.0),
            ),
        )
        val thirdsSubs = Criterion(
            id = "m4",
            name = "Thirds",
            weight = 1.0,
            subCriteria = thirds("t"),
        )

        assertFalse(singleSub.isLeaf)
        assertFalse(twoSubs.isLeaf)
        assertFalse(withZeroSub.isLeaf)
        assertEquals(3, thirdsSubs.subCriteria.size)
    }

    @Test
    fun criterionRejectsSubCriteriaNotSummingToOne() {
        assertFailsWith<IllegalArgumentException> {
            Criterion(
                id = "m1",
                name = "Grammar",
                weight = 0.5,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "Accents", weight = 0.6),
                    Criterion(id = "s2", name = "Conjugation", weight = 0.3),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Criterion(
                id = "m2",
                name = "Grammar",
                weight = 0.5,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "Accents", weight = 0.6),
                    Criterion(id = "s2", name = "Conjugation", weight = 0.5),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Criterion(
                id = "m3",
                name = "Grammar",
                weight = 0.5,
                subCriteria = persistentListOf(
                    Criterion(id = "s1", name = "Accents", weight = 0.0),
                ),
            )
        }
        // 0.99 and 1.0 + 1e-8 are off by more than WeightMath.EPSILON.
        listOf(listOf(0.34, 0.33, 0.32), listOf(0.5, 0.5 + 1e-8)).forEach { weights ->
            assertFailsWith<IllegalArgumentException>("subs $weights") {
                Criterion(
                    id = "m4",
                    name = "Grammar",
                    weight = 0.5,
                    subCriteria = weights.mapIndexed { index, weight -> Criterion("s$index", "Sub", weight) }.toPersistentList(),
                )
            }
        }
    }

    @Test
    fun criterionRejectsNestingDeeperThanTwoLevels() {
        val subWithChild = Criterion(
            id = "sub",
            name = "Sub",
            weight = 1.0,
            subCriteria = persistentListOf(
                Criterion(id = "subsub", name = "Sub-sub", weight = 1.0),
            ),
        )

        assertFailsWith<IllegalArgumentException> {
            Criterion(
                id = "main",
                name = "Main",
                weight = 1.0,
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
                Criterion(id = "c1", name = "", weight = 1.0),
            ),
        )
        val multipleMains = Rubric(
            id = "r3",
            name = "Oral exam",
            gradeScaleId = "gs1",
            criteria = persistentListOf(
                Criterion(id = "c1", name = "Vocabulary", weight = 0.3),
                Criterion(id = "c2", name = "Grammar", weight = 0.4),
                Criterion(id = "c3", name = "Execution", weight = 0.3),
            ),
        )
        val withZeroMain = Rubric(
            id = "r4",
            name = "Zero sibling",
            gradeScaleId = "gs1",
            criteria = persistentListOf(
                Criterion(id = "c1", name = "A", weight = 1.0),
                Criterion(id = "c2", name = "B", weight = 0.0),
            ),
        )

        val thirdsMains = Rubric(
            id = "r5",
            name = "Thirds",
            gradeScaleId = "gs1",
            criteria = (persistentListOf(Criterion(id = "z", name = "Zero", weight = 0.0)) + thirds("m")).toPersistentList(),
        )

        assertTrue(emptyDraft.isDraft)
        assertEquals("", singleMain.criteria.first().name)
        assertEquals(3, multipleMains.criteria.size)
        assertEquals(2, withZeroMain.criteria.size)
        assertEquals(4, thirdsMains.criteria.size)
    }

    @Test
    fun rubricRejectsMainCriteriaNotSummingToOne() {
        assertFailsWith<IllegalArgumentException> {
            Rubric(
                id = "r1",
                name = "Invalid sum low",
                gradeScaleId = "gs1",
                criteria = persistentListOf(
                    Criterion(id = "c1", name = "A", weight = 0.3),
                    Criterion(id = "c2", name = "B", weight = 0.4),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Rubric(
                id = "r2",
                name = "Invalid sum high",
                gradeScaleId = "gs1",
                criteria = persistentListOf(
                    Criterion(id = "c1", name = "A", weight = 0.6),
                    Criterion(id = "c2", name = "B", weight = 0.5),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Rubric(
                id = "r3",
                name = "Invalid sum zero",
                gradeScaleId = "gs1",
                criteria = persistentListOf(
                    Criterion(id = "c1", name = "A", weight = 0.0),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Rubric(
                id = "r4",
                name = "Off by 0.01, zero-weight main counted",
                gradeScaleId = "gs1",
                criteria = persistentListOf(
                    Criterion(id = "c0", name = "Zero", weight = 0.0),
                    Criterion(id = "c1", name = "A", weight = 0.5),
                    Criterion(id = "c2", name = "B", weight = 0.49),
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

    private fun criterionGrade(exactPercent: Double?) =
        CriterionGrade(evaluationId = "e1", studentId = "st1", criterionId = "c1", levelKey = "g1", exactPercent = exactPercent)

    @Test
    fun criterionGradeMarksOutOfRangeOrNonFiniteExactPercentAsDamagedAndKeepsIt() {
        val invalidValues = listOf(
            -0.0001,
            1.0001,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
        )
        invalidValues.forEach { invalid ->
            val grade = criterionGrade(invalid)
            assertTrue(grade.isDamaged, "$invalid")
            assertEquals(invalid, grade.exactPercent)
        }
    }

    @Test
    fun criterionGradeWithinTheRangeOrWithoutExactPercentIsNotDamaged() {
        listOf(null, 0.0, 0.5, 1.0).forEach { valid -> assertFalse(criterionGrade(valid).isDamaged, "$valid") }
    }

    @Test
    fun damagedCriterionGradeRoundTripsWithoutADamagedField() {
        val grade = criterionGrade(1.5)

        val encoded = Json.encodeToString(CriterionGrade.serializer(), grade)

        assertFalse("isDamaged" in encoded)
        val decoded = Json.decodeFromString(CriterionGrade.serializer(), encoded)
        assertEquals(grade, decoded)
        assertTrue(decoded.isDamaged)
    }

    @Test
    fun customLevelsDescriptorsStudentsAndEvaluationsAllowBlankOrUnvalidatedStates() {
        val emptyCustom = LevelMode.Custom(levels = persistentListOf())
        val unvalidatedLevel = CustomLevel(id = "l1", name = "", startPercent = 1.2)
        val blankDescriptor = Descriptor(rubricId = "r1", criterionId = "c1", levelKey = "l1", text = "")
        val blankStudent = Student(id = "s1", name = "")
        val evaluation = Evaluation(
            id = "e1",
            rubricId = "r1",
            name = "",
            classId = "class-1",
            students = persistentListOf(RosterStudent(blankStudent)),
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
                    weight = 0.3,
                    subCriteria = persistentListOf(
                        Criterion(id = "c1a", name = "Range", weight = 0.6),
                        Criterion(id = "c1b", name = "Word choice", weight = 0.4),
                    ),
                ),
                Criterion(id = "c2", name = "Grammar", weight = 0.4),
                Criterion(id = "c3", name = "Execution", weight = 0.3),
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
                    CustomLevel(id = "cl1", name = "Excellent", startPercent = 0.8),
                    CustomLevel(id = "cl2", name = "Not yet", startPercent = 0.0),
                ),
            ),
            isDraft = true,
        )
        val evaluation = Evaluation(
            id = "ev1",
            rubricId = "r1",
            name = "Spanish oral exam",
            classId = "class-9b",
            className = "9b",
            students = persistentListOf(
                RosterStudent(Student(id = "s1", name = "Lena Hoffmann")),
                RosterStudent(Student(id = "s2", name = "Jonas Weber"), leftClass = true),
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

        val rubricThirds = rubricCustom.copy(
            id = "r3",
            criteria = persistentListOf(Criterion(id = "m", name = "Main", weight = 1.0, subCriteria = thirds("t"))),
            levelMode = LevelMode.Custom(
                persistentListOf(
                    CustomLevel(id = "a", name = "A", startPercent = 2.0 / 3.0),
                    CustomLevel(id = "b", name = "B", startPercent = 1.0 / 3.0),
                    CustomLevel(id = "c", name = "C", startPercent = 0.0),
                ),
            ),
        )
        assertEquals(rubricThirds, Json.decodeFromString<Rubric>(Json.encodeToString(rubricThirds)))
    }

    @Test
    fun schoolClassAndRosterStudentDefaultsAndRoundTrip() {
        val emptyClass = SchoolClass(id = "c1", name = "")
        assertFalse(emptyClass.archived)
        assertTrue(emptyClass.studentIds.isEmpty())
        assertFalse(RosterStudent(Student(id = "s1", name = "Anna")).leftClass)

        val schoolClass = SchoolClass(id = "c2", name = "9b", archived = true, studentIds = persistentListOf("s3", "s1", "s2"))
        assertEquals(schoolClass, Json.decodeFromString<SchoolClass>(Json.encodeToString(schoolClass)))
        val evaluation = Evaluation(id = "e1", rubricId = "r1", name = "Oral", classId = "c2")
        assertEquals("", evaluation.className)
        assertTrue(evaluation.students.isEmpty())
    }

    private fun thirds(prefix: String) = persistentListOf(
        Criterion(id = "${prefix}1", name = "One", weight = 1.0 / 3.0),
        Criterion(id = "${prefix}2", name = "Two", weight = 1.0 / 3.0),
        Criterion(id = "${prefix}3", name = "Three", weight = 1.0 / 3.0),
    )
}

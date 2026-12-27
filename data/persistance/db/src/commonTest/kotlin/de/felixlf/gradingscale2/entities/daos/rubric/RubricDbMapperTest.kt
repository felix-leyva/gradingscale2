package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.Criterion
import de.felixlf.gradingscale2.Criterion_grade
import de.felixlf.gradingscale2.Custom_level
import de.felixlf.gradingscale2.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.testfixtures.dbRubric
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import de.felixlf.gradingscale2.entities.models.rubric.Criterion as DomainCriterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor as DomainDescriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric as DomainRubric

class RubricDbMapperTest {

    private val sut = RubricDbMapper { _, _, _ -> }

    @Test
    fun levelModeType_maps_both_modes() {
        assertEquals(RubricDbMapper.LEVEL_MODE_ONE_PER_GRADE, sut.levelModeType(LevelMode.OnePerGrade))
        assertEquals(
            RubricDbMapper.LEVEL_MODE_CUSTOM,
            sut.levelModeType(LevelMode.Custom(kotlinx.collections.immutable.persistentListOf())),
        )
    }

    @Test
    fun toRubric_sorts_unsorted_criteria_subCriteria_and_customLevels_and_maps_flags() {
        val dbRubric = dbRubric(
            id = "r-1",
            name = "Oral Exam",
            subject = "Spanish",
            gradeScaleId = "de-1-6",
            levelModeType = RubricDbMapper.LEVEL_MODE_CUSTOM,
            isDraft = 1L,
        )
        val unsortedCriteria = listOf(
            Criterion(id = "c-2", rubric_id = "r-1", parent_id = null, name = "Second", weight = 0.4, position = 2L),
            Criterion(id = "s-2", rubric_id = "r-1", parent_id = "c-0", name = "Sub B", weight = 0.3, position = 1L),
            Criterion(id = "c-0", rubric_id = "r-1", parent_id = null, name = "Zero", weight = 0.3, position = 0L),
            Criterion(id = "s-1", rubric_id = "r-1", parent_id = "c-0", name = "Sub A", weight = 0.7, position = 0L),
            Criterion(id = "c-1", rubric_id = "r-1", parent_id = null, name = "First", weight = 0.3, position = 1L),
        )
        val unsortedLevels = listOf(
            Custom_level(rubric_id = "r-1", id = "cl-2", name = "Not yet", start_percent = 0.0, position = 2L),
            Custom_level(rubric_id = "r-1", id = "cl-0", name = "Excellent", start_percent = 0.8, position = 0L),
            Custom_level(rubric_id = "r-1", id = "cl-1", name = "Good", start_percent = 0.5, position = 1L),
        )
        val dbDescriptors = listOf(
            Descriptor(rubric_id = "r-1", criterion_id = "s-1", level_key = "cl-0", text = "Great"),
        )

        val mapped = assertNotNull(sut.toRubric(dbRubric, unsortedCriteria, unsortedLevels, dbDescriptors).getOrNull())

        assertEquals("r-1", mapped.id)
        assertEquals("Oral Exam", mapped.name)
        assertEquals("Spanish", mapped.subject)
        assertEquals("de-1-6", mapped.gradeScaleId)
        assertTrue(mapped.isDraft)

        assertEquals(listOf("c-0", "c-1", "c-2"), mapped.criteria.map { it.id })
        assertEquals(listOf("s-1", "s-2"), mapped.criteria[0].subCriteria.map { it.id })
        assertEquals(0.7, mapped.criteria[0].subCriteria[0].weight)
        assertEquals(
            LevelMode.Custom(
                kotlinx.collections.immutable.persistentListOf(
                    CustomLevel("cl-0", "Excellent", 0.8),
                    CustomLevel("cl-1", "Good", 0.5),
                    CustomLevel("cl-2", "Not yet", 0.0),
                ),
            ),
            mapped.levelMode,
        )
        assertEquals(listOf(DomainDescriptor("r-1", "s-1", "cl-0", "Great")), mapped.descriptors)
        assertTrue(mapped.deletedScaleLevels.isEmpty())
    }

    @Test
    fun toRubric_passes_fractional_REAL_columns_through_without_coercion() {
        val third = 1.0 / 3.0
        val dbRubric = dbRubric("r-t", "Thirds", null, "gs-1", RubricDbMapper.LEVEL_MODE_CUSTOM, 0L)
        val criteria = listOf(
            Criterion("m-3", "r-t", null, "Three", third, 2L),
            Criterion("s-b", "r-t", "m-1", "Sub B", 0.5, 1L),
            Criterion("m-1", "r-t", null, "One", third, 0L),
            Criterion("s-a", "r-t", "m-1", "Sub A", 0.5, 0L),
            Criterion("m-2", "r-t", null, "Two", third, 1L),
        )
        val levels = listOf(
            Custom_level("r-t", "cl-c", "Low", 0.0, 2L),
            Custom_level("r-t", "cl-a", "Top", 2.0 / 3.0, 0L),
            Custom_level("r-t", "cl-b", "Mid", third, 1L),
        )

        val mapped = assertNotNull(sut.toRubric(dbRubric, criteria, levels, emptyList()).getOrNull())

        assertEquals(
            DomainRubric(
                id = "r-t",
                name = "Thirds",
                subject = null,
                gradeScaleId = "gs-1",
                levelMode = LevelMode.Custom(
                    kotlinx.collections.immutable.persistentListOf(
                        CustomLevel("cl-a", "Top", 2.0 / 3.0),
                        CustomLevel("cl-b", "Mid", third),
                        CustomLevel("cl-c", "Low", 0.0),
                    ),
                ),
                criteria = kotlinx.collections.immutable.persistentListOf(
                    DomainCriterion(
                        id = "m-1",
                        name = "One",
                        weight = third,
                        subCriteria = kotlinx.collections.immutable.persistentListOf(
                            DomainCriterion("s-a", "Sub A", 0.5),
                            DomainCriterion("s-b", "Sub B", 0.5),
                        ),
                    ),
                    DomainCriterion("m-2", "Two", third),
                    DomainCriterion("m-3", "Three", third),
                ),
                descriptors = kotlinx.collections.immutable.persistentListOf(),
                isDraft = false,
            ),
            mapped,
        )
        assertEquals(third, mapped.criteria[2].weight)
        assertEquals(2.0 / 3.0, (mapped.levelMode as LevelMode.Custom).levels[0].startPercent)
    }

    @Test
    fun toRubric_maps_one_per_grade_explicitly_and_is_draft_zero() {
        val dbRubric = dbRubric(
            id = "r-2",
            name = "Quiz",
            subject = null,
            gradeScaleId = "gs-1",
            levelModeType = RubricDbMapper.LEVEL_MODE_ONE_PER_GRADE,
            isDraft = 0L,
        )
        // The rows are the levels of its deleted scale and must not turn a ONE_PER_GRADE rubric into a custom one.
        val levels = listOf(Custom_level("r-2", "grade-2", "2", 0.0, 1L), Custom_level("r-2", "grade-1", "1", 0.5, 0L))

        val mapped = assertNotNull(sut.toRubric(dbRubric, emptyList(), levels, emptyList()).getOrNull())

        assertEquals(LevelMode.OnePerGrade, mapped.levelMode)
        assertEquals(listOf(CustomLevel("grade-1", "1", 0.5), CustomLevel("grade-2", "2", 0.0)), mapped.deletedScaleLevels)
        assertFalse(mapped.isDraft)
        assertNull(mapped.subject)
        assertTrue(mapped.criteria.isEmpty())
    }

    @Test
    fun toRubric_returns_None_for_unknown_or_differently_cased_level_mode_type() {
        listOf("UNKNOWN", "", "custom", "one_per_grade").forEach { corruptType ->
            val dbRubric = dbRubric("r-bad", "Bad", null, "gs-1", corruptType, 0L)
            assertTrue(sut.toRubric(dbRubric, emptyList(), emptyList(), emptyList()).isNone(), "type=$corruptType")
        }
    }

    @Test
    fun toRubrics_drops_only_rows_with_unknown_level_mode_type() {
        val corruptFirst = dbRubric("r-bad", "Bad", null, "gs-1", "LEGACY", 0L)
        val valid = dbRubric("r-ok", "Ok", null, "gs-1", RubricDbMapper.LEVEL_MODE_ONE_PER_GRADE, 0L)
        val criteria = listOf(
            Criterion("c-bad", "r-bad", null, "Bad", 1.0, 0L),
            Criterion("c-ok", "r-ok", null, "Ok", 1.0, 0L),
        )

        val mapped = sut.toRubrics(listOf(corruptFirst, valid), criteria, emptyList(), emptyList())

        assertEquals(listOf("r-ok"), mapped.map { it.id })
        assertEquals(listOf("c-ok"), mapped.single().criteria.map { it.id })
    }

    @Test
    fun toRubrics_groups_interleaved_children_across_multiple_rubrics_and_handles_empty() {
        assertTrue(sut.toRubrics(emptyList(), emptyList(), emptyList(), emptyList()).isEmpty())

        val r1 = dbRubric("r-1", "R1", null, "gs-1", RubricDbMapper.LEVEL_MODE_ONE_PER_GRADE, 0L)
        val r2 = dbRubric("r-2", "R2", "Math", "gs-2", RubricDbMapper.LEVEL_MODE_CUSTOM, 1L)
        val criteria = listOf(
            Criterion("c-r2", "r-2", null, "Main", 1.0, 0L),
            Criterion("c-r1", "r-1", null, "Only", 1.0, 0L),
        )
        val levels = listOf(Custom_level("r-2", "cl-1", "Pass", 0.5, 0L))
        val descriptors = listOf(Descriptor("r-2", "c-r2", "cl-1", "Good"))

        val mapped = sut.toRubrics(listOf(r1, r2), criteria, levels, descriptors)

        assertEquals(2, mapped.size)
        assertEquals(
            DomainRubric(
                id = "r-1",
                name = "R1",
                subject = null,
                gradeScaleId = "gs-1",
                levelMode = LevelMode.OnePerGrade,
                criteria = kotlinx.collections.immutable.persistentListOf(DomainCriterion("c-r1", "Only", 1.0)),
                descriptors = kotlinx.collections.immutable.persistentListOf(),
                isDraft = false,
            ),
            mapped[0],
        )
        assertEquals(
            DomainRubric(
                id = "r-2",
                name = "R2",
                subject = "Math",
                gradeScaleId = "gs-2",
                levelMode = LevelMode.Custom(
                    kotlinx.collections.immutable.persistentListOf(CustomLevel("cl-1", "Pass", 0.5)),
                ),
                criteria = kotlinx.collections.immutable.persistentListOf(DomainCriterion("c-r2", "Main", 1.0)),
                descriptors = kotlinx.collections.immutable.persistentListOf(DomainDescriptor("r-2", "c-r2", "cl-1", "Good")),
                isDraft = true,
            ),
            mapped[1],
        )
    }

    @Test
    fun toCriterionGrade_maps_nullable_and_boundary_exactPercent() {
        val noExact = sut.toCriterionGrade(Criterion_grade("ev-1", "st-1", "c-1", "g1", null))
        val zeroExact = sut.toCriterionGrade(Criterion_grade("ev-1", "st-1", "c-1", "g1", 0.0))
        val midExact = sut.toCriterionGrade(Criterion_grade("ev-1", "st-1", "c-1", "g1", 0.875))

        assertEquals(CriterionGrade("ev-1", "st-1", "c-1", "g1", null), noExact)
        assertEquals(CriterionGrade("ev-1", "st-1", "c-1", "g1", 0.0), zeroExact)
        assertEquals(CriterionGrade("ev-1", "st-1", "c-1", "g1", 0.875), midExact)
    }
}

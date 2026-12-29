package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which thresholds come back is what every result on the scale depends on. */
class DeletedScaleRestoreTest {
    private val nds = ShippedScaleFixtures.nds
    private val shipped = persistentListOf(ShippedScaleFixtures.grundschule, nds)

    private fun levels(vararg starts: Double, prefix: String = "own-"): PersistentList<CustomLevel> = starts
        .mapIndexed { index, start -> CustomLevel("$prefix${index + 1}", "${index + 1}", start) }
        .toPersistentList()

    /** As a version before #328 stored it. */
    private fun rounded(scale: GradeScale): PersistentList<CustomLevel> = Levels.forGradeScale(scale)
        .map { CustomLevel(it.key, it.name, it.startPercent) }
        .toPersistentList()

    private fun rubric(
        id: String,
        scaleId: String,
        copy: PersistentList<CustomLevel> = persistentListOf(),
        vararg textKeys: String,
    ) = Rubric(
        id = id,
        name = "Rubric $id",
        gradeScaleId = scaleId,
        criteria = persistentListOf(Criterion("c-$id", "Content", 1.0)),
        descriptors = textKeys.map { Descriptor(id, "c-$id", it, "Text") }.toPersistentList(),
        deletedScaleLevels = copy,
    )

    private fun restore(rubric: Rubric, vararg siblings: Rubric, gradedKeys: Set<String> = emptySet()): RestorableScale? {
        val results = listOf(siblings.toList(), siblings.reversed()).map {
            DeletedScaleRestore.scaleFor(
                rubric = rubric,
                siblings = it.toImmutableList(),
                shipped = shipped,
                fallbackName = "Restored",
                gradedLevelKeys = persistentSetOf<String>().addAll(gradedKeys),
            )
        }
        assertEquals(results.first(), results.last(), "the order of the rubrics decides nothing")
        return results.first()
    }

    private fun assertStarts(expected: List<Double>, isExact: Boolean, actual: RestorableScale?) {
        assertEquals(expected, assertNotNull(actual).scale.grades.map { it.percentage })
        assertEquals(isExact, actual.isExact)
    }

    @Test
    fun a_scale_is_rebuilt_with_its_ids_names_and_order() {
        val copy = persistentListOf(CustomLevel("a", "A", 0.625), CustomLevel("b", "B", 0.625), CustomLevel("c", "C", 0.0))

        val restored = assertNotNull(restore(rubric("r", "own", copy)))

        val expected = GradeScale(
            id = "own",
            gradeScaleName = "Restored",
            totalPoints = 10.0,
            grades = persistentListOf(
                Grade("A", 0.625, "own", "Restored", "a"),
                Grade("B", 0.625, "own", "Restored", "b"),
                Grade("C", 0.0, "own", "Restored", "c"),
            ),
        )
        assertEquals(RestorableScale(expected, isExact = true), restored)
    }

    @Test
    fun a_copy_is_exact_with_a_fraction_of_a_percent_or_a_lowest_start_above_0() {
        listOf(
            levels(0.875, 0.5, 0.0) to true,
            levels(0.9, 0.5, 0.01) to true,
            levels(0.9, 0.5, 0.005) to true,
            // 0.29 * 100 is 28.999999999999996
            levels(0.57, 0.29, 0.0) to false,
            levels(1.0, 0.0) to false,
            levels(1.0) to true,
            levels(0.0) to false,
        ).forEach { (copy, isExact) -> assertStarts(copy.map { it.startPercent }, isExact, restore(rubric("r", "own", copy))) }
    }

    @Test
    fun shipped_values_replace_the_rounded_ones_of_an_untouched_scale() {
        val restored = restore(rubric("r", "nds", rounded(nds)))

        assertStarts(listOf(0.875, 0.75, 0.625, 0.5, 0.25, 0.0), isExact = false, restored)
        assertEquals(nds, restored?.scale)
    }

    @Test
    fun a_copy_in_whole_percents_is_never_called_exact_as_a_limit_may_have_been_rounded() {
        val wholePercents = nds.copy(
            id = "whole",
            grades = nds.grades.mapIndexed { index, grade -> grade.copy(percentage = listOf(0.88, 0.75, 0.57, 0.5, 0.29, 0.0)[index]) }
                .toPersistentList(),
        )
        val restored = DeletedScaleRestore.scaleFor(
            rubric("r", "whole", Levels.copyOf(wholePercents)),
            persistentListOf(),
            persistentListOf(nds, wholePercents),
            "Restored",
        )
        assertEquals(RestorableScale(wholePercents, isExact = false), restored)
    }

    @Test
    fun an_edited_shipped_scale_keeps_the_teachers_values_and_the_shipped_name() {
        val copy = rounded(nds)
        val renamedGrade = copy.set(1, copy[1].copy(name = "2+"))
        val movedLimit = copy.set(1, copy[1].copy(startPercent = 0.76))
        val addedGrade = copy.add(1, CustomLevel("new", "1-", 0.8))
        val otherId = copy.set(1, copy[1].copy(id = "new"))
        listOf(renamedGrade, movedLimit, addedGrade, otherId, copy.removeAt(4)).forEach { edited ->
            val restored = restore(rubric("r", "nds", edited))

            assertStarts(edited.map { it.startPercent }, isExact = false, restored)
            assertEquals(edited.map { it.id }, restored?.scale?.grades?.map { it.uuid })
            assertEquals(edited.map { it.name }, restored?.scale?.grades?.map { it.namedGrade })
            assertEquals("nds", restored?.scale?.gradeScaleName)
        }
    }

    /** 0.63 is what 0.625 rounds to, but the fractions of the other limits say that this copy is exact. */
    @Test
    fun an_exact_copy_of_an_edited_shipped_scale_wins() {
        val edited = Levels.copyOf(nds).let { it.set(2, it[2].copy(startPercent = 0.63)) }

        assertStarts(listOf(0.875, 0.75, 0.63, 0.5, 0.25, 0.0), isExact = true, restore(rubric("r", "nds", edited)))
    }

    @Test
    fun without_a_copy_only_a_shipped_scale_comes_back() {
        assertEquals(RestorableScale(nds, isExact = false), restore(rubric("r", "nds")))
        assertNull(restore(rubric("r", "own")))
        assertNull(restore(rubric("r", "own"), rubric("s", "other", levels(0.5, 0.0)), rubric("t", "own")))
    }

    /** Made by a version before #97: the scale had the shipped id, but other grades. */
    @Test
    fun shipped_values_are_not_used_for_a_rubric_with_other_grades() {
        assertNull(restore(rubric("r", "nds", persistentListOf(), "nds-1", "other")))
        assertNull(restore(rubric("r", "nds"), gradedKeys = setOf("nds-1", "other")))
        assertEquals(nds, restore(rubric("r", "nds", persistentListOf(), "nds-1"), gradedKeys = setOf("nds-6"))?.scale)
    }

    @Test
    fun blank_texts_and_texts_of_other_criteria_need_no_level() {
        val rubric = rubric("r", "nds").copy(
            descriptors = persistentListOf(Descriptor("r", "c-r", "other", " "), Descriptor("r", "removed", "other", "Text")),
        )
        assertEquals(nds, restore(rubric)?.scale)
    }

    @Test
    fun an_exact_copy_elsewhere_beats_the_rounded_own_one_only_if_it_is_the_same_scale() {
        val own = rubric("r", "own", levels(0.88, 0.63, 0.0))
        val same = rubric("s", "own", levels(0.875, 0.625, 0.01))
        val changed = rubric("a", "own", levels(0.875, 0.7, 0.0))

        assertStarts(listOf(0.88, 0.63, 0.0), isExact = false, restore(own, changed))
        assertStarts(listOf(0.875, 0.625, 0.01), isExact = true, restore(own, changed, same))
        assertStarts(listOf(0.88, 0.63, 0.0), isExact = false, restore(own, rubric("s", "own", levels(0.88, 0.63, 0.0))))
    }

    @Test
    fun an_exact_own_copy_is_used_whatever_others_have() {
        val own = rubric("r", "own", levels(0.875, 0.0))
        assertStarts(listOf(0.875, 0.0), isExact = true, restore(own, rubric("a", "own", levels(0.884, 0.0))))
    }

    @Test
    fun of_two_others_that_disagree_the_exact_one_wins_then_the_lower_id() {
        val rounded = rubric("a", "own", levels(0.9, 0.0))
        val exact = rubric("b", "own", levels(0.875, 0.0))
        val laterExact = rubric("c", "own", levels(0.811, 0.0))

        assertStarts(listOf(0.875, 0.0), isExact = true, restore(rubric("r", "own"), laterExact, rounded, exact))
        assertStarts(listOf(0.9, 0.0), isExact = false, restore(rubric("r", "own"), rubric("b", "own", levels(0.8, 0.0)), rounded))
    }

    @Test
    fun another_copy_must_have_every_level_that_the_rubric_uses() {
        val exact = rubric("a", "own", levels(0.875, 0.0))
        val withThree = rubric("b", "own", levels(0.9, 0.5, 0.0))

        assertStarts(listOf(0.9, 0.5, 0.0), isExact = false, restore(rubric("r", "own", persistentListOf(), "own-3"), exact, withThree))
        assertStarts(listOf(0.9, 0.5, 0.0), isExact = false, restore(rubric("r", "own"), exact, withThree, gradedKeys = setOf("own-3")))
        assertNull(restore(rubric("r", "own", persistentListOf(), "own-4"), exact, withThree))
    }

    /** Its own levels do not come from the scale. */
    @Test
    fun a_rubric_with_own_levels_takes_any_copy() {
        val custom = LevelMode.Custom(persistentListOf(CustomLevel("L1", "All", 0.0)))
        val rubric = rubric("r", "own", persistentListOf(), "L1").copy(levelMode = custom)

        val other = rubric("s", "own", levels(0.875, 0.0))
        assertStarts(listOf(0.875, 0.0), isExact = true, restore(rubric, other, gradedKeys = setOf("L1")))
        assertNull(restore(rubric, other.copy(levelMode = custom)))
        assertEquals(nds, restore(rubric.copy(gradeScaleId = "nds"), gradedKeys = setOf("L1"))?.scale)
    }

    @Test
    fun a_copy_that_no_scale_can_be_made_from_is_skipped() {
        val valid = rubric("s", "own", levels(0.7, 0.0))
        listOf(
            levels(1.01, 0.0),
            levels(0.5, -0.01),
            levels(0.5, 0.0, prefix = " ").let { it.set(0, it[0].copy(id = " ")) },
            levels(0.5, 0.0).let { it.set(0, it[0].copy(id = it[1].id)) },
        ).forEach { invalid ->
            assertNull(restore(rubric("r", "own", invalid)))
            assertNull(restore(rubric("r", "own"), rubric("a", "own", invalid)))
            assertStarts(listOf(0.7, 0.0), isExact = false, restore(rubric("r", "own", invalid), rubric("a", "own", invalid), valid))
            assertTrue(restore(rubric("r", "nds", invalid))?.scale == nds)
        }
    }
}

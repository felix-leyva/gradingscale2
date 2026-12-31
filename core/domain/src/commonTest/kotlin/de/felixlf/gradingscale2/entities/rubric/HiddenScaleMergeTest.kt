package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricMergeFixture.textsByCell
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Whether a device has the scales must not decide which texts a merge keeps: neither one too many nor one too few. All texts
 * are on levels of their own version; stale ones have their tests in [DescriptorThreeWayMergeTest].
 */
class HiddenScaleMergeTest {
    private val scales = listOf(ShippedScaleFixtures.grundschule, ShippedScaleFixtures.nds, ShippedScaleFixtures.scaleWithGrades(3))
    private val split = persistentListOf(Criterion("one-a", "A", 0.5), Criterion("one-b", "B", 0.5))
    private val trees = listOf(
        persistentListOf(Criterion("one", "One", 0.5), Criterion("two", "Two", 0.5)),
        persistentListOf(Criterion("one", "One", 0.5, split), Criterion("two", "Two", 0.5)),
        persistentListOf(Criterion("one", "One", 0.4), Criterion("three", "Three", 0.6)),
    )

    /** Sets of levels whose ids repeat in another set. */
    private val ownLevels = listOf(listOf("l1", "l2", "l3"), listOf("l2", "l4"), listOf("l1", "l5")).map { ids ->
        val levels = ShippedScaleFixtures.levels(80, 50, 0).zip(ids) { level, id -> level.copy(id = id) }
        LevelMode.Custom(levels.toPersistentList())
    }

    @Test
    fun aMergeWithHiddenScales_equalsTheOneWithAllScales() {
        val merges = (0 until RUNS).map { seed -> RandomMerge(seed) }

        merges.forEach { assertEquals(it.withAllScales(), it.withSomeScales(), "$it") }
        // Without these the comparison would prove little
        assertTrue(merges.count { it.withAllScales().isNotEmpty() } > RUNS / 2, "texts stay")
        assertTrue(merges.count { it.hasLostLevel() } > RUNS / 4, "texts go with their level")
    }

    private inner class RandomMerge(private val seed: Int) {
        private val random = Random(seed)
        private val base = Rubric(id = "r", name = "", gradeScaleId = "", criteria = trees.random(random)).withLevels().withNewTexts()
        private val local = base.edited()
        private val server = base.edited()
        private val known = scales.filter { random.nextBoolean() }

        fun withAllScales() = merged(scales).textsByCell()

        fun withSomeScales() = merged(known).textsByCell()

        /** A text on a criterion that is still graded has no place among the levels that won. */
        fun hasLostLevel(): Boolean {
            val merged = merged(scales)
            return (local.descriptors + server.descriptors)
                .any { it.criterionId in merged.leafCriterionIds && it.levelKey !in merged.levelKeys() }
        }

        private fun merged(known: List<GradeScale>) = RubricThreeWayMerge.merge(base, local, server, known.toImmutableList())

        private fun Rubric.edited(): Rubric = this
            .let { if (random.nextInt(3) == 0) it.copy(criteria = trees.random(random)) else it }
            .let { if (random.nextInt(2) == 0) it.withLevels() else it }
            .withNewTexts()

        /** A scale with or without a copy of its levels, as after its deletion or after a restore; or own levels. */
        private fun Rubric.withLevels(): Rubric {
            val scale = scales.random(random)
            val copy = if (random.nextInt(3) == 0) Levels.copyOf(scale) else persistentListOf()
            return when (random.nextInt(3)) {
                0 -> copy(gradeScaleId = scale.id, levelMode = ownLevels.random(random), deletedScaleLevels = persistentListOf())
                else -> copy(gradeScaleId = scale.id, levelMode = LevelMode.OnePerGrade, deletedScaleLevels = copy)
            }
        }

        /** Most texts of the same level stay as they are, so that a text can also be removed or changed on one side only. */
        private fun Rubric.withNewTexts(): Rubric = copy(descriptors = leafCriterionIds.flatMap { textsOf(it) }.toPersistentList())

        private fun Rubric.textsOf(leaf: String): List<Descriptor> = levelKeys().mapNotNull { level ->
            val old = descriptors.firstOrNull { it.criterionId == leaf && it.levelKey == level }
            when (random.nextInt(6)) {
                0 -> null
                1, 2 -> Descriptor(rubricId = id, criterionId = leaf, levelKey = level, text = "${random.nextInt()}")
                else -> old
            }
        }

        private fun Rubric.levelKeys(): List<String> = when (val mode = levelMode) {
            is LevelMode.Custom -> mode.levels.map { it.id }
            LevelMode.OnePerGrade -> scales.first { it.id == gradeScaleId }.grades.map { it.uuid }
        }

        override fun toString() = "seed $seed, known ${known.map { it.id }}\nbase $base\nlocal $local\nserver $server"
    }

    private companion object {
        const val RUNS = 4_000
    }
}

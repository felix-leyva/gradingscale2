package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** The preinstalled example in two languages, each on another built-in scale. Their criteria and levels have the same ids. */
internal object ExampleFixtures {
    const val ID = ExampleRubricId.PREINSTALLED
    val key = ShippedContent.EXAMPLE

    private val inGerman = BundledExample(
        gradeScaleId = SetupFixtures.BUILT_IN,
        rubric = example("Präsentation", levels = listOf("Gut", "Schwach"), criteria = listOf("Inhalt", "Sprache")),
    )
    private val inEnglish = BundledExample(
        gradeScaleId = SetupFixtures.OTHER_BUILT_IN,
        rubric = example("Presentation", levels = listOf("Good", "Weak"), criteria = listOf("Content", "Speaking")),
    )

    val shipped: ImmutableList<BundledExample> = persistentListOf(inEnglish, inGerman)

    /** What the app brings: [SetupFixtures.shipped] and the examples. */
    val content = ShippedContent(SetupFixtures.shipped, shipped)

    fun german(sortKey: Long = 0): SyncItem.Rubric = installed(inGerman, sortKey)

    fun english(sortKey: Long = 0): SyncItem.Rubric = installed(inEnglish, sortKey)

    fun SyncItem.Rubric.changed(change: Rubric.() -> Rubric): SyncItem.Rubric = copy(rubric = rubric.change())

    private fun installed(example: BundledExample, sortKey: Long): SyncItem.Rubric =
        SyncItem.Rubric(checkNotNull(example.rubric.toRubric(ID, example.gradeScaleId).getOrNull()), sortKey)

    private fun example(name: String, levels: List<String>, criteria: List<String>) = ExampleRubric(
        order = 1,
        name = name,
        levels = levels.mapIndexed { place, level -> ExampleRubric.Level(level, if (place == 0) 50 else 0) }.toPersistentList(),
        criteria = criteria.map { criterion ->
            ExampleRubric.Criterion(criterion, 50, levels.map { "$criterion $it" }.toPersistentList())
        }.toPersistentList(),
    )
}

package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** A rubric on the shipped Grundschule scale, and short ways to change one part of it. */
internal object RubricMergeFixture {
    val scales = persistentListOf(ShippedScaleFixtures.grundschule, ShippedScaleFixtures.nds)

    val content = Criterion(id = "content", name = "Content", weight = 0.6)
    val grammar = Criterion(id = "grammar", name = "Grammar", weight = 0.5)
    val spelling = Criterion(id = "spelling", name = "Spelling", weight = 0.5)
    val language = Criterion(id = "language", name = "Language", weight = 0.4, subCriteria = persistentListOf(grammar, spelling))

    val best = gradeKey(ShippedScaleFixtures.grundschule, "1")
    val good = gradeKey(ShippedScaleFixtures.grundschule, "2")

    val custom = LevelMode.Custom(ShippedScaleFixtures.levels(80, 50, 0))

    val base = Rubric(
        id = "rubric-1",
        name = "Essay",
        subject = "German",
        gradeScaleId = ShippedScaleFixtures.grundschule.id,
        criteria = persistentListOf(content, language),
        descriptors = persistentListOf(
            text("content", best, "Deep"),
            text("content", good, "Solid"),
            text("grammar", best, "Flawless"),
        ),
    )

    fun gradeKey(scale: GradeScale, name: String): String = scale.grades.first { it.namedGrade == name }.uuid

    fun text(criterionId: String, levelKey: String, text: String) =
        Descriptor(rubricId = "rubric-1", criterionId = criterionId, levelKey = levelKey, text = text)

    fun Rubric.withTexts(vararg texts: Descriptor): Rubric = copy(descriptors = texts.toList().toPersistentList())

    fun Rubric.withCriteria(vararg criteria: Criterion): Rubric = copy(criteria = criteria.toList().toPersistentList())

    fun merge(local: Rubric, server: Rubric, base: Rubric? = this.base): Rubric =
        RubricThreeWayMerge.merge(base = base, local = local, server = server, gradeScales = scales)

    /** Cells and texts without the list order, which carries no meaning. */
    fun Rubric.textsByCell(): Map<Pair<String, String>, String> =
        descriptors.associate { (it.criterionId to it.levelKey) to it.text }
}

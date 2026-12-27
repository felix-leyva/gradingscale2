package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/** Every free text a share makes public, the ones the form holds first. */
internal object SharedTexts {
    fun of(share: NewShare): List<PlacedText> = formTexts(share.meta) + contentTexts(share.content)

    private fun formTexts(meta: ShareMeta): List<PlacedText> =
        listOfNotNull(meta.name, meta.city, meta.subject, meta.sharedBy, meta.language).placed(SharedTextPlace.Form)

    private fun contentTexts(content: SharedContent): List<PlacedText> {
        val scale = (listOf(content.scale.gradeScaleName) + content.scale.grades.map { it.namedGrade }).placed(SharedTextPlace.Scale)
        return when (content) {
            is SharedContent.Scale -> scale
            is SharedContent.RubricWithScale -> rubricTexts(content.rubric).placed(SharedTextPlace.Rubric) + scale
        }
    }

    private fun rubricTexts(rubric: Rubric): List<String> {
        val levels = (rubric.levelMode as? LevelMode.Custom)?.levels.orEmpty()
        return listOfNotNull(rubric.name, rubric.subject) +
            rubric.allCriteria.map { it.name } +
            levels.map { it.name } +
            rubric.descriptors.map { it.text }
    }

    private fun List<String>.placed(place: SharedTextPlace): List<PlacedText> = map { PlacedText(place, it) }
}

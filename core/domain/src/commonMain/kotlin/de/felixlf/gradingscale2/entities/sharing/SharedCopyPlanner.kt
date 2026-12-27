package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.toPersistentList

/**
 * Turns a share into the teacher's own copy. Everything written gets a new id from [plan]'s `newId`, because rubrics keep
 * the id of a deleted scale, and the same share can be imported twice.
 */
object SharedCopyPlanner {
    fun plan(
        item: SharedItem,
        own: OwnScales,
        countryName: String,
        importedAt: Long,
        newId: () -> String,
    ): SharedCopy {
        val origin = ShareOrigin(item.id, item.meta.country, item.meta.city, importedAt)
        return when (val content = item.content) {
            is SharedContent.Scale -> SharedCopy(
                scale = newScale(content.scale, item.id, own, countryName, newId),
                rubric = null,
                origin = origin,
            )

            is SharedContent.RubricWithScale -> {
                val reused = SharedScaleMatch.reusableScale(content, item.id, own)
                if (reused != null) {
                    rubricCopy(content, CopyScale.Reused(reused.id), reused, origin, newId)
                } else {
                    val copied = newScale(content.scale, content.scaleShareId ?: item.id, own, countryName, newId)
                    rubricCopy(content, copied, copied.scale, origin, newId)
                }
            }
        }
    }

    private fun rubricCopy(
        content: SharedContent.RubricWithScale,
        scale: CopyScale,
        target: GradeScale,
        origin: ShareOrigin,
        newId: () -> String,
    ): SharedCopy = SharedCopy(scale, SharedRubricCopy.of(content.rubric, content.scale, target, newId), origin)

    private fun newScale(
        shared: GradeScale,
        source: ShareId,
        own: OwnScales,
        countryName: String,
        newId: () -> String,
    ): CopyScale.New {
        val id = newId()
        val name = freeName(shared.gradeScaleName, countryName, own.scales.map { it.gradeScaleName }.toSet())
        val grades = shared.grades
            .map { it.copy(uuid = newId(), idOfGradeScale = id, nameOfScale = name) }
            .toPersistentList()
        return CopyScale.New(GradeScale(id, name, shared.totalPoints, grades), source)
    }

    /** The names of the scale list stay distinct, like those of the official list's imports. */
    private fun freeName(name: String, countryName: String, taken: Set<String>): String {
        if (name !in taken) return name
        val withCountry = "$name - $countryName"
        if (withCountry !in taken) return withCountry
        return generateSequence(1) { it + 1 }.map { "$withCountry ($it)" }.first { it !in taken }
    }
}

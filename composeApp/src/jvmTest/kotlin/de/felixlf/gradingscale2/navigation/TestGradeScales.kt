package de.felixlf.gradingscale2.navigation

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.toPersistentList

internal object TestGradeScales {
    val first = scale(id = "first", grades = listOf("1" to 0.8, "2" to 0.5, "3" to 0.0))
    val second = scale(id = "second", grades = listOf("A" to 0.9, "B" to 0.4, "C" to 0.0))

    private fun scale(id: String, grades: List<Pair<String, Double>>) = GradeScale(
        id = id,
        gradeScaleName = "Scale $id",
        totalPoints = 100.0,
        grades = grades.map { (name, percentage) ->
            Grade(namedGrade = name, percentage = percentage, idOfGradeScale = id, nameOfScale = "Scale $id", uuid = "$id-$name")
        }.toPersistentList(),
    )
}

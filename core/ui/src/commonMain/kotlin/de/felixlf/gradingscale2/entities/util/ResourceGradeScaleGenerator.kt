package de.felixlf.gradingscale2.entities.util

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.core.ui.resources.Res
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** The ids are written in the files, not derived from positions: two installs must agree on them, whatever the order in them. */
class ResourceGradeScaleGenerator(
    private val dispatcherProvider: DispatcherProvider,
) : GradeScaleGenerator, RetiredGradeScales {
    override suspend fun getGradeScales(): List<GradeScale> = readScales("files/grade_in_scale.json")

    override suspend fun getRetiredGradeScales(): List<GradeScale> = readScales("files/retired_grade_scales.json")

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun readScales(path: String): List<GradeScale> = withContext(dispatcherProvider.io) {
        val jsonFile = Res.readBytes(path)
        val jsonString = jsonFile.decodeToString()
        val decodedJsonGradeScales = Json.decodeFromString<List<JsonGradeScale>>(jsonString)
        decodedJsonGradeScales.map { jsonGradeScale ->
            GradeScale(
                id = jsonGradeScale.id,
                gradeScaleName = jsonGradeScale.gradeScaleName,
                totalPoints = 10.0,
                grades = jsonGradeScale.grades.map {
                    Grade(
                        namedGrade = it.namedGrade,
                        percentage = it.percentage,
                        idOfGradeScale = jsonGradeScale.id,
                        nameOfScale = jsonGradeScale.gradeScaleName,
                        uuid = it.id,
                    )
                }.toPersistentList(),
            )
        }
    }

    @Serializable
    private data class JsonGradeScale(
        val id: String,
        val country: String,
        val gradeScaleName: String,
        val grades: List<Grade>,
    ) {
        @Serializable
        data class Grade(
            val id: String,
            val namedGrade: String,
            val percentage: Double,
        )
    }
}

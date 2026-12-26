package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import arrow.core.raise.ensure
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import kotlinx.collections.immutable.toPersistentList
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal class ImportRemoteGradeScaleIntoDbUseCaseImpl(
    private val gradeScaleRepository: GradeScaleRepository,
) : ImportRemoteGradeScaleIntoDbUseCase {
    @Suppress("MemberExtensionConflict")
    @OptIn(ExperimentalUuidApi::class)
    override suspend fun invoke(remoteGradeScaleDTO: GradeScaleDTO): Option<String> = option {
        ensure(remoteGradeScaleDTO.grades.isNotEmpty())
        ensure(remoteGradeScaleDTO.grades.all { it.percentage.isFinite() && it.percentage in 0.0..1.0 })
        // An unreadable list must fail the import: read as "no names", it would let a duplicate name in.
        val currentNames = ensureNotNull(ReadCap.firstOf(gradeScaleRepository.gradeScales)).map { it.gradeScaleName }

        // Random, not "highest + 1": rubrics keep the id of a deleted scale, so an id must never be used twice.
        val gradeScaleId = Uuid.random().toString()

        val newGradeScaleName = generateUniqueName(
            originalName = remoteGradeScaleDTO.gradeScaleName,
            countryName = remoteGradeScaleDTO.country,
            existingNames = currentNames,
        )

        val newGradeScale = GradeScale(
            id = gradeScaleId,
            gradeScaleName = newGradeScaleName,
            totalPoints = 10.0,
            grades = remoteGradeScaleDTO.grades.map {
                Grade(
                    nameOfScale = newGradeScaleName,
                    namedGrade = it.gradeName,
                    percentage = it.percentage,
                    idOfGradeScale = gradeScaleId,
                    uuid = Uuid.random().toString(),
                )
            }.toPersistentList(),
        )
        gradeScaleRepository.upsertGradeScale(newGradeScale).bind()
    }

    private fun generateUniqueName(
        originalName: String,
        countryName: String,
        existingNames: List<String>,
    ): String {
        if (originalName !in existingNames) return originalName

        val countryPrefixedName = "$originalName - $countryName"
        if (countryPrefixedName !in existingNames) return countryPrefixedName

        var counter = 1
        while (true) {
            val numberedName = "$countryPrefixedName ($counter)"
            if (numberedName !in existingNames) return numberedName
            counter++
        }
    }
}

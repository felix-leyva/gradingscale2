package de.felixlf.gradingscale2.entities.sharing

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.sync.SyncFixtures
import kotlinx.collections.immutable.persistentListOf

internal object SharingFixtures {
    val scale = GradeScale(
        id = "de-1-6",
        gradeScaleName = "Deutschland 1–6",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.875, idOfGradeScale = "de-1-6", nameOfScale = "Deutschland 1–6", uuid = "grade-1"),
            Grade(namedGrade = "6", percentage = 0.0, idOfGradeScale = "de-1-6", nameOfScale = "Deutschland 1–6", uuid = "grade-6"),
        ),
    )

    val customRubric = SyncFixtures.rubric

    val onePerGradeRubric = SyncFixtures.rubric.copy(
        levelMode = LevelMode.OnePerGrade,
        descriptors = persistentListOf(Descriptor("r-1", "c-exec", "grade-1", "Fluent")),
    )

    val scaleContent = SharedContent.Scale(scale)
    val rubricContent = SharedContent.RubricWithScale(customRubric, scale, ShareId.parseOrNull("AAAAAAAAAAAAAAAAAAAAAA"))
    val onePerGradeContent = SharedContent.RubricWithScale(onePerGradeRubric, scale)

    val id = checkNotNull(ShareId.parseOrNull("3q2-7wAAQJmZ8Q2qVb1aWg"))
    val code = checkNotNull(SharerCode.parseOrNull("Sharer-code_of-22chars"))
    val meta = ShareMeta(country = "DE", name = "Oral exam", language = "de", city = "München", subject = "English", sharedBy = "Ms K")

    fun share(content: SharedContent = rubricContent, meta: ShareMeta = this.meta) = NewShare(id, meta, content)

    fun prepared(content: SharedContent = rubricContent, meta: ShareMeta = this.meta): PreparedShare =
        SharedRequests.prepare(share(content, meta)).getOrElse { error("Not valid: $it") }
}

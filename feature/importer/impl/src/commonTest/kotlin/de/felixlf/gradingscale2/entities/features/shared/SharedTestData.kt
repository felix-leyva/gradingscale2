package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareMeta
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import de.felixlf.gradingscale2.entities.sharing.SharedItem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.collections.immutable.persistentListOf

internal object SharedTestData {
    fun id(number: Int): ShareId = checkNotNull(ShareId.parseOrNull("testtesttesttesttest${number.toString().padStart(2, '0')}"))

    fun entry(
        number: Int,
        name: String,
        type: SharedType = SharedType.Rubrics,
        country: String = "DE",
        by: SharerCode = sharer,
    ) = SharedEntry(id(number), type, country, name, city = null, subject = null, count = 1, levelCount = 2, createdAt = 0, by = by)

    val sharer = checkNotNull(SharerCode.parseOrNull("sharersharersharer1234"))
    val otherSharer = checkNotNull(SharerCode.parseOrNull("othersharer12345678901"))

    private fun grade(name: String, percentage: Double) =
        Grade(namedGrade = name, percentage = percentage, idOfGradeScale = "s", nameOfScale = "Two grades", uuid = "g-$name")

    /** Worst grade first, so that an order kept by accident is noticed. */
    val scale = GradeScale("s", "Two grades", totalPoints = 10.0, grades = persistentListOf(grade("fail", 0.0), grade("pass", 0.5)))

    private val rubric = Rubric(
        id = "r",
        name = "Oral",
        gradeScaleId = "s",
        criteria = persistentListOf(
            Criterion(
                id = "grammar",
                name = "Grammar",
                weight = 0.6,
                subCriteria = persistentListOf(Criterion("accents", "Accents", 0.25), Criterion("verbs", "Verbs", 0.75)),
            ),
            Criterion("fluency", "Fluency", 0.4),
        ),
        descriptors = persistentListOf(
            Descriptor("r", "verbs", "g-pass", "Right tenses"),
            Descriptor("r", "fluency", "g-fail", "Stops often"),
            // Of a level and a criterion which carry no texts: not counted.
            Descriptor("r", "fluency", "g-gone", "Old level"),
            Descriptor("r", "grammar", "g-pass", "Main criterion"),
        ),
    )

    val meta = ShareMeta(country = "DE", name = "Oral exam", city = "Berlin", subject = "Spanish", sharedBy = "R. K.")

    fun rubricItem(number: Int, by: SharerCode = sharer, sharedBy: String? = meta.sharedBy) = SharedItem(
        id = id(number),
        meta = meta.copy(sharedBy = sharedBy),
        content = SharedContent.RubricWithScale(rubric, scale),
        createdAt = 5,
        listed = true,
        by = by,
    )

    fun scaleItem(number: Int) =
        SharedItem(id(number), meta, SharedContent.Scale(scale), createdAt = 5, listed = true, by = sharer)
}

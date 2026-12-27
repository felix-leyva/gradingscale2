package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf

/** A rubric as a teacher keeps it: a local name with the class in it, a sub-criterion tree and leftovers of texts. */
internal object ShareFixtures {
    val scale = GradeScale(
        id = "scale",
        gradeScaleName = "Class 9b grades",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade("1", 0.9, "scale", "Class 9b grades", "g1"),
            Grade("6", 0.0, "scale", "Class 9b grades", "g6"),
        ),
    )

    val shownText = Descriptor("rubric", "words", "g1", "Rich vocabulary")

    private val hiddenTexts = listOf(
        Descriptor("rubric", "language", "g1", "old text of the parent criterion"),
        Descriptor("rubric", "words", "deleted-grade", "old text on a removed level"),
        Descriptor("rubric", "grammar", "g6", "  "),
    )

    val rubric = Rubric(
        id = "rubric",
        name = "Oral exam 9b, Ms Muster",
        subject = "Spanish with Anna",
        gradeScaleId = "scale",
        criteria = persistentListOf(
            Criterion("language", "Language", 0.6, persistentListOf(Criterion("words", "Words", 1.0))),
            Criterion("grammar", "Grammar", 0.4),
        ),
        descriptors = persistentListOf<Descriptor>().addingAll(hiddenTexts + shownText),
    )

    val item = ShareItem.Rubric(rubric, scale)

    val details = ShareDetails(name = "Oral exam, year 9", country = "DE", subject = "Spanish")
}

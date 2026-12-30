package de.felixlf.gradingscale2.features.import.shared

import de.felixlf.gradingscale2.entities.features.shared.ModerationLists
import de.felixlf.gradingscale2.entities.features.shared.OfficialScale
import de.felixlf.gradingscale2.entities.features.shared.SharedCriterionRow
import de.felixlf.gradingscale2.entities.features.shared.SharedDescriptorGroup
import de.felixlf.gradingscale2.entities.features.shared.SharedDescriptorText
import de.felixlf.gradingscale2.entities.features.shared.SharedGradeRow
import de.felixlf.gradingscale2.entities.features.shared.SharedPreview
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState
import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.collections.immutable.persistentListOf

/** What the previews and the renders show, after the approved screens. */
internal object SharedPreviewData {
    private const val DEC_2026 = 1_797_000_000_000
    private const val NOV_2026 = 1_795_000_000_000

    private fun id(number: Int) = checkNotNull(ShareId.parseOrNull("previewpreviewpreview$number"))

    private val sharer = checkNotNull(SharerCode.parseOrNull("previewpreviewpreview0"))

    val officialScales = persistentListOf(
        OfficialScale("Germany", "German grades 1–6"),
        OfficialScale("Germany", "Oberstufe 0–15 points"),
    )

    val scaleEntries = persistentListOf(
        SharedEntry(id(1), SharedType.GradeScales, "DE", "Vocational school 100 points", "Hamburg", null, 6, null, DEC_2026, sharer),
        SharedEntry(id(2), SharedType.GradeScales, "DE", "Grades 1–6, strict", "München", null, 6, null, NOV_2026, sharer),
    )

    val rubricEntries = persistentListOf(
        SharedEntry(id(3), SharedType.Rubrics, "DE", "Oral exam, year 9", "Berlin", "Spanish", 4, 6, DEC_2026, sharer),
        SharedEntry(id(4), SharedType.Rubrics, "DE", "Oral exam A2/B1", null, "Spanish", 5, 4, NOV_2026, sharer),
    )

    private val grades = persistentListOf(
        SharedGradeRow("1", 0.92),
        SharedGradeRow("2", 0.81),
        SharedGradeRow("3", 0.67),
        SharedGradeRow("4", 0.5),
        SharedGradeRow("5", 0.23),
        SharedGradeRow("6", 0.0),
    )

    val scale = SharedPreview.Scale("Vocational school 100 points", "DE", "Hamburg", null, null, DEC_2026, grades)

    val rubric = SharedPreview.Rubric(
        name = "Oral exam, year 9",
        country = "DE",
        city = "Berlin",
        subject = "Spanish",
        sharedBy = "R. Klein",
        createdAt = DEC_2026,
        grades = grades,
        scaleName = "German grades 1–6",
        criteria = persistentListOf(
            SharedCriterionRow("v", "Vocabulary", 0.3, isSub = false),
            SharedCriterionRow("r", "Range", 0.6, isSub = true),
            SharedCriterionRow("w", "Word choice", 0.4, isSub = true),
            SharedCriterionRow("g", "Grammar", 0.4, isSub = false),
            SharedCriterionRow("a", "Accents", 0.25, isSub = true),
            SharedCriterionRow("c", "Conjugation", 0.75, isSub = true),
            SharedCriterionRow("f", "Fluency", 0.2, isSub = false),
            SharedCriterionRow("t", "Content", 0.1, isSub = false),
        ),
        descriptors = persistentListOf(
            SharedDescriptorGroup(
                "r",
                "Range",
                persistentListOf(
                    SharedDescriptorText("1", "Varied and precise, well beyond the topics of the year."),
                    SharedDescriptorText("2", "Enough for every task, with a few repetitions."),
                    SharedDescriptorText("3", null),
                ),
            ),
        ),
        writtenDescriptors = 32,
        possibleDescriptors = 36,
    )

    val shownRubric = SharedPreviewState.Shown(rubricEntries.first().id, rubric, sharer)

    private const val DAY_MILLIS = 86_400_000L

    /** 29 and 12 December, as on screen 07. */
    val moderation = ModerationLists(
        hidden = persistentListOf(HiddenShare(id(5), SharedType.GradeScales, "Points scale", DEC_2026 + DAY_MILLIS)),
        blocked = persistentListOf(BlockedSharer(sharer, "R. Klein", "Oral exam, year 9", DEC_2026 + 18 * DAY_MILLIS)),
    )
}

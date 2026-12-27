package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType

internal object OwnShares {
    val first = OwnShare(id("A"), SharedType.Rubrics, "Oral exam", "DE", "Berlin", createdAt = 2, waitsForReview = true)
    val second = OwnShare(id("B"), SharedType.GradeScales, "Grades 1–6", "DE", null, createdAt = 1, waitsForReview = false)

    private fun id(letter: String) = checkNotNull(ShareId.parseOrNull(letter.repeat(22)))
}

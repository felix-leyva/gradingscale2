package de.felixlf.gradingscale2.features.sharing

import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIState
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import kotlinx.collections.immutable.persistentListOf

/** The items of board 32. */
internal object MySharedPreviewData {
    val waiting = OwnShare(
        id = checkNotNull(ShareId.parseOrNull("AAAAAAAAAAAAAAAAAAAAAA")),
        type = SharedType.Rubrics,
        name = "Oral exam, year 9",
        country = "DE",
        city = "Berlin",
        createdAt = 1_798_243_200_000,
        waitsForReview = true,
    )

    private val online = OwnShare(
        id = checkNotNull(ShareId.parseOrNull("BBBBBBBBBBBBBBBBBBBBBB")),
        type = SharedType.GradeScales,
        name = "Grades 1–6, strict",
        country = "DE",
        city = null,
        createdAt = 1_790_985_600_000,
        waitsForReview = false,
    )

    val loaded = MySharedUIState.Loaded(persistentListOf(waiting, online))

    val empty = MySharedUIState.Loaded(persistentListOf())
}

package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** Repositories retry a failing read forever, so the form stops waiting and says so. */
private val READ_TIMEOUT = 10.seconds

/** Reads the item from the database, at opening and again when it is sent. */
internal class ShareSource(
    private val getRubric: GetRubricUseCase,
    private val getGradeScale: GetGradeScaleByIdUseCase,
) {
    suspend fun read(target: ShareTarget): Either<ShareBlocker, ShareItem> =
        withTimeoutOrNull(READ_TIMEOUT) { readStored(target) } ?: ShareBlocker.Unreadable.left()

    private suspend fun readStored(target: ShareTarget): Either<ShareBlocker, ShareItem> = either {
        when (target) {
            is ShareTarget.GradeScale ->
                ShareItem.Scale(ensureNotNull(getGradeScale(target.gradeScaleId).first()) { ShareBlocker.Missing })
            is ShareTarget.Rubric -> {
                val rubric = ensureNotNull(getRubric(target.rubricId).first()) { ShareBlocker.Missing }
                ShareItem.Rubric(rubric, getGradeScale(rubric.gradeScaleId).first())
            }
        }
    }
}

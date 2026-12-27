package de.felixlf.gradingscale2.entities.sharing

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode

/** The limits of sharing §3, checked before sending: the server would only answer that it refuses. */
internal object SharePreparation {
    private const val MAX_NAME = 120
    private const val MAX_SHORT_TEXT = 80
    private const val MAX_LANGUAGE = 35
    private const val MAX_PAYLOAD = 200_000
    private val country = Regex("[A-Z]{2}")

    fun prepare(share: NewShare): Either<SharingError, PreparedShare> = either {
        val meta = checked(share.meta)
        SharedContentValidator.problem(share.content)?.let { raise(SharingError.Invalid(it)) }
        blockedWord(share)?.let { raise(it) }
        val payload = SharedPayloadCodec.encode(share.content)
        ensure(payload.length <= MAX_PAYLOAD) { SharingError.TooLarge }
        PreparedShare(share.id, share.content.type, meta, payload, count(share.content), levelCount(share.content))
    }

    fun isCountry(code: String): Boolean = country.matches(code)

    private fun blockedWord(share: NewShare): SharingError.BlockedWord? = SharedTexts.of(share).firstNotNullOfOrNull { placed ->
        WordFilter.firstBlocked(placed.text)?.let { SharingError.BlockedWord(it, placed.place) }
    }

    private fun Raise<SharingError>.checked(meta: ShareMeta): ShareMeta {
        ensure(isCountry(meta.country)) { SharingError.Invalid(ShareProblem.Country) }
        val name = meta.name.trim()
        ensure(name.length in 1..MAX_NAME) { SharingError.Invalid(ShareProblem.Name) }
        return ShareMeta(
            country = meta.country,
            name = name,
            language = optional(meta.language, MAX_LANGUAGE, ShareProblem.Language),
            city = optional(meta.city, MAX_SHORT_TEXT, ShareProblem.City),
            subject = optional(meta.subject, MAX_SHORT_TEXT, ShareProblem.Subject),
            sharedBy = optional(meta.sharedBy, MAX_SHORT_TEXT, ShareProblem.SharedBy),
        )
    }

    private fun Raise<SharingError>.optional(text: String?, limit: Int, problem: ShareProblem): String? {
        val trimmed = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        ensure(trimmed.length <= limit) { SharingError.Invalid(problem) }
        return trimmed
    }

    private fun count(content: SharedContent): Int = when (content) {
        is SharedContent.Scale -> content.scale.grades.size
        is SharedContent.RubricWithScale -> content.rubric.criteria.size
    }

    private fun levelCount(content: SharedContent): Int? = when (content) {
        is SharedContent.Scale -> null
        is SharedContent.RubricWithScale -> when (val levelMode = content.rubric.levelMode) {
            LevelMode.OnePerGrade -> content.scale.grades.size
            is LevelMode.Custom -> levelMode.levels.size
        }
    }
}

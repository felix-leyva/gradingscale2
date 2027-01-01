package de.felixlf.gradingscale2.account

import arrow.core.Either

/**
 * Null for anything which is not an answer of Google. [extra] gives a text extra of the intent by its name: `state`,
 * and `error` or `id_token`. Never the intent's address: Android writes that to the system log (#448).
 *
 * Any app can call the Activity, so [extra] may throw: before Android 13 reading one extra unpacks all of them, also
 * one of a class which this app does not have. Then there is no answer.
 */
internal fun readGoogleAnswer(extra: (name: String) -> String?): GoogleAnswer? = Either.catch { answerIn(extra) }.getOrNull()

private fun answerIn(extra: (name: String) -> String?): GoogleAnswer? {
    fun valueOf(name: String): String? = extra(name)?.ifEmpty { null }

    val state = valueOf("state") ?: return null
    // Google says no, whatever else it says.
    valueOf("error")?.let { return GoogleAnswer.Refused(state, it) }
    return valueOf("id_token")?.let { GoogleAnswer.Token(state, it) }
}

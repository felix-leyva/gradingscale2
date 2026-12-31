package de.felixlf.gradingscale2.utils

import kotlin.math.abs
import kotlin.math.max

/** A sent number comes back through a division and a product, which costs it its last bits. */
private const val SAME_NUMBER_TOLERANCE = 1e-9

/**
 * What [numberFieldManager] knows about its field: whose text is in it, and which numbers it sent.
 * The first text counts as the app's, also a restored one: only what the teacher edited may be sent.
 */
internal class NumberFieldMemory(initialText: String, initialNumber: Double?) {
    private var appText = initialText
    private var number = initialNumber
    private var attemptedText: String? = null
    private var isAttemptRefused = false

    /** In order. Stays after the answer with the last one alone, so that its noise is no change. */
    private var sentNumbers = emptyList<Double>()
    private var isWaiting = false

    var isTeachersText = false
        private set

    val hasNumber: Boolean
        get() = number != null

    /** The teacher's text stays the teacher's when it returns to what the app wrote: whoever types it means it. */
    fun sees(text: String) {
        if (text != appText) isTeachersText = true
    }

    fun appWrote(text: String) {
        appText = text
        isTeachersText = false
        attemptedText = null
        isAttemptRefused = false
    }

    fun isUnattempted(text: String): Boolean = isTeachersText && text != attemptedText

    fun isToAttemptOnLeaving(text: String): Boolean = isTeachersText && (text != attemptedText || isAttemptRefused)

    /**
     * [sentNumber] is null when nothing was sent.
     * @return Whether an answer is expected. The state says nothing when it has the number already.
     */
    fun attempted(text: String, sentNumber: Double?): Boolean {
        attemptedText = text
        isAttemptRefused = sentNumber == null
        val current = number
        if (sentNumber == null || current == null) return false
        if (!isWaiting && sentNumber.isSameNumberAs(current)) return false
        sentNumbers = sentNumbers + sentNumber
        isWaiting = true
        return true
    }

    /** Answers can be merged, so an earlier number may never come and must not hide a real change for long. */
    fun forgetEarlierNumbers() {
        sentNumbers = sentNumbers.takeLast(1)
    }

    fun numberIs(newNumber: Double?): NumberChange {
        val change = changeTo(newNumber)
        number = newNumber
        when (change) {
            NumberChange.Answer -> {
                forgetEarlierNumbers()
                isWaiting = false
            }

            NumberChange.Real -> {
                sentNumbers = emptyList()
                isWaiting = false
            }

            NumberChange.None, NumberChange.LateAnswer -> Unit
        }
        return change
    }

    private fun changeTo(newNumber: Double?): NumberChange = when {
        newNumber == number -> NumberChange.None
        newNumber == null || number == null -> NumberChange.Real
        sentNumbers.lastOrNull()?.isSameNumberAs(newNumber) == true -> NumberChange.Answer
        sentNumbers.any { it.isSameNumberAs(newNumber) } -> NumberChange.LateAnswer
        else -> NumberChange.Real
    }
}

private fun Double.isSameNumberAs(other: Double): Boolean =
    abs(this - other) <= SAME_NUMBER_TOLERANCE * max(1.0, max(abs(this), abs(other)))

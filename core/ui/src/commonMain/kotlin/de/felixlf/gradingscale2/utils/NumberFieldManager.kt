package de.felixlf.gradingscale2.utils

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** Lets the answer to a commit made on leaving arrive before the old number is written. */
private const val SETTLE_AFTER_LEAVING_MILLIS = 100L

private const val FORGET_EARLIER_NUMBERS_MILLIS = 1_000L

/**
 * A field for an exact number that is shown rounded. It knows its own commit by the number, not by how close two texts are:
 * with whole numbers 56.67 comes back as "57".
 * @param shownText How the app writes [number], with '.'; the field shows it with [LocalDecimalSeparator].
 * @param number The exact number behind [shownText]. Null: there is none (yet).
 * @param selectAllOnSettle A change that does not come from this field selects the text while [isFocused], so that the
 * next key replaces it.
 * @param onCommit Sends the text and returns the number the state will have if nothing else happens: clamped as the model
 * clamps it, or null if nothing was sent. In the unit of [number]. A fallback it writes into the field counts as the app's.
 */
@Composable
fun numberFieldManager(
    shownText: String,
    number: Double?,
    isFocused: Boolean,
    delay: Long = 400,
    selectAllOnSettle: Boolean = false,
    onCommit: TextFieldState.(String) -> Double?,
): TextFieldState {
    val localShownText = shownText.withDecimalSeparator(LocalDecimalSeparator.current)
    val fieldState = rememberTextFieldState(localShownText)
    val memory = remember { NumberFieldMemory(initialText = fieldState.text.toString(), initialNumber = number) }
    val latestShownText by rememberUpdatedState(localShownText)
    val latestOnCommit by rememberUpdatedState(onCommit)
    var expectedAnswers by remember { mutableIntStateOf(0) }

    fun attempt(text: String) {
        val sentNumber = fieldState.latestOnCommit(text)
        if (memory.attempted(text, sentNumber)) expectedAnswers++
        val textAfterwards = fieldState.text.toString()
        if (textAfterwards != text) memory.appWrote(textAfterwards)
    }

    // Before the effect of leaving: a real change drops what was typed, also when both come together.
    LaunchedEffect(number, localShownText) {
        val text = fieldState.seenBy(memory)
        val isBeingEdited = memory.isTeachersText && (isFocused || memory.isUnattempted(text))
        when (memory.numberIs(number)) {
            NumberChange.Real -> fieldState.writeShownText(localShownText, memory, selectAll = isFocused && selectAllOnSettle)
            NumberChange.Answer, NumberChange.None -> if (!isBeingEdited) fieldState.writeShownText(localShownText, memory)
            NumberChange.LateAnswer -> Unit
        }
    }

    LaunchedEffect(isFocused) {
        if (isFocused) return@LaunchedEffect
        val text = fieldState.seenBy(memory)
        if (memory.isToAttemptOnLeaving(text)) attempt(text)
        val leftText = fieldState.text.toString()
        delay(SETTLE_AFTER_LEAVING_MILLIS)
        // Another text is not the one that was left: a quick button wrote it.
        val isStillLeftText = fieldState.text.toString() == leftText
        if (memory.hasNumber && isStillLeftText) fieldState.writeShownText(latestShownText, memory)
    }

    LaunchedEffect(fieldState.text, delay) {
        fieldState.seenBy(memory)
        if (delay > 0L) delay(delay)
        val text = fieldState.seenBy(memory)
        if (memory.isUnattempted(text)) attempt(text)
    }

    LaunchedEffect(expectedAnswers) {
        delay(FORGET_EARLIER_NUMBERS_MILLIS)
        memory.forgetEarlierNumbers()
    }

    return fieldState
}

private fun TextFieldState.seenBy(memory: NumberFieldMemory): String = text.toString().also(memory::sees)

private fun TextFieldState.writeShownText(shownText: String, memory: NumberFieldMemory, selectAll: Boolean = false) {
    memory.appWrote(shownText)
    when {
        selectAll -> edit {
            replace(0, length, shownText)
            selectAll()
        }

        text.toString() != shownText -> setTextAndPlaceCursorAtEnd(shownText)
    }
}

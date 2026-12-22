package de.felixlf.gradingscale2.utils

/**
 * Tells a late UIState echo of the user's own typing from a real external change. The UIState answers every edit, but
 * asynchronously: while "Paul" is typed, the answer to "P" may arrive when the field already says "Pau". Writing that
 * answer into the field would delete the letters typed since.
 *
 * Every edit sent to the UIState stays pending until its answer arrives. A value that matches a pending edit is an
 * echo; anything else was changed elsewhere (loaded, cleared after an add, reverted) and wins over the field.
 *
 * Known limit: a text typed twice before its first answer arrives ("P", "Pa", back to "P"). The first answer "P" then
 * looks like the answer to the newest text and settles all edits, so the late "Pa" counts as an external change: the
 * deleted letter is back until the last answer arrives. An answer carries no number, so the two cannot be told apart.
 *
 * @param normalize Maps texts the UIState cannot tell apart to one form (e.g. "" and "0" of a number field).
 */
internal class TextFieldEchoTracker(initialText: String, private val normalize: (String) -> String = { it }) {
    private var syncedText = initialText
    private val pendingEdits = ArrayDeque<String>()

    /** True when [text] is an edit of the user that has to be sent; false for the text the field already sent or got. */
    fun recordEdit(text: String): Boolean {
        if (text == syncedText) return false
        syncedText = text
        pendingEdits.addLast(normalize(text))
        return true
    }

    /** True when [value] is an external change the field has to show; false for an echo. */
    fun receive(value: String): Boolean {
        val answer = normalize(value)
        val answeredEdit = pendingEdits.indexOf(answer)
        return when {
            answeredEdit < 0 -> {
                pendingEdits.clear()
                syncedText = value
                true
            }
            // The newest text is answered: edits whose own answer was skipped (a StateFlow conflates) are settled too.
            answer == normalize(syncedText) -> {
                pendingEdits.clear()
                false
            }
            else -> {
                repeat(answeredEdit + 1) { pendingEdits.removeFirst() }
                false
            }
        }
    }
}

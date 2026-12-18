package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer

internal object SingleParagraphInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val current = asCharSequence()
        for (i in current.length - 1 downTo 0) {
            val ch = current[i]
            if (ch == '\n' || ch == '\r') {
                replace(i, i + 1, "")
            }
        }
    }
}

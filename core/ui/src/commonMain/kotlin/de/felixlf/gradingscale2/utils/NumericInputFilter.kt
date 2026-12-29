package de.felixlf.gradingscale2.utils

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.input.KeyboardType

/**
 * InputTransformation that filters numeric input to allow only digits, a single decimal separator (both are accepted and
 * turned into [decimalSeparator]), and an optional leading minus sign.
 */
data class NumericInputFilter(private val allowNegative: Boolean = false, private val decimalSeparator: Char = '.') : InputTransformation {
    override val keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    override fun TextFieldBuffer.transformInput() {
        val current = asCharSequence()
        var decimalSeparatorCount = 0
        for (i in 0 until current.length) {
            val char = current[i]
            val isValid = when {
                char.isDigit() -> true
                char == '.' || char == ',' -> {
                    decimalSeparatorCount++
                    decimalSeparatorCount <= 1
                }
                allowNegative && char == '-' -> i == 0
                else -> false
            }
            if (!isValid) {
                revertAllChanges()
                return
            }
        }
        val separator = normalizedDecimalSeparator(decimalSeparator)
        for (i in 0 until length) {
            val char = asCharSequence()[i]
            if ((char == '.' || char == ',') && char != separator) {
                replace(i, i + 1, separator.toString())
            }
        }
    }

    override fun toString(): String = "InputTransformation.numericOnly(allowNegative=$allowNegative)"
}

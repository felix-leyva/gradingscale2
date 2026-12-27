package de.felixlf.gradingscale2.utils

/** How [fractionToPercentText] drops the decimals it does not show. */
enum class PercentRounding {
    /** Half up on the fraction's shortest decimal form: weight and share texts (`1/3` → `"33.33"`). */
    HalfUp,

    /**
     * Cut toward zero, never rounding up: results whose grade is looked up from the raw fraction, so the text never
     * shows a threshold the grade has not reached (`0.80999` → `"80.99"`, not `"81"`).
     */
    Truncate,
}

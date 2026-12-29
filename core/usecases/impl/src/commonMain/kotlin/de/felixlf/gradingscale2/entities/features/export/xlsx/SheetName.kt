package de.felixlf.gradingscale2.entities.features.export.xlsx

/** Excel's limit, in UTF-16 units. */
private const val MAX_SHEET_NAME_LENGTH = 31
private const val FORBIDDEN_CHARACTERS = ":\\/?*[]"

/** A name Excel accepts for a sheet; it refuses the whole file for another one. */
internal object SheetName {
    fun of(name: String): String {
        val allowed = name.map { if (it.isISOControl() || it in FORBIDDEN_CHARACTERS) '-' else it }
            .joinToString("")
            .take(MAX_SHEET_NAME_LENGTH)
            .dropLastWhile { it.isHighSurrogate() }
            .trim { it == '\'' || it == ' ' }
        return when {
            allowed.isBlank() -> "Sheet1"
            // Excel keeps this name for itself.
            allowed.equals("History", ignoreCase = true) -> "${allowed}_"
            else -> allowed
        }
    }
}

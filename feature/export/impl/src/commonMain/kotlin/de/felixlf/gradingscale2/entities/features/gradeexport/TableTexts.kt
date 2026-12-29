package de.felixlf.gradingscale2.entities.features.gradeexport

/** The words of a table and its file, read where the language is known. */
internal data class TableTexts(
    val student: String,
    val percent: String,
    val grade: String,
    /** In file names: "9b grades.xlsx". */
    val grades: String,
)

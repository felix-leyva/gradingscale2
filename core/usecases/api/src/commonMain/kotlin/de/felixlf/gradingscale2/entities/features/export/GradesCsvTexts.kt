package de.felixlf.gradingscale2.entities.features.export

/** Every word of the grades CSV: the column headers in file order, then the cell values. */
data class GradesCsvTexts(
    val classHeader: String,
    val evaluationHeader: String,
    val rubricHeader: String,
    val subjectHeader: String,
    val studentHeader: String,
    val leftClassHeader: String,
    val statusHeader: String,
    val gradedCriteriaHeader: String,
    val totalCriteriaHeader: String,
    val percentHeader: String,
    val gradeHeader: String,
    val yes: String,
    val notStarted: String,
    val inProgress: String,
    val complete: String,
    val unreadable: String,
    val notCalculated: String,
)

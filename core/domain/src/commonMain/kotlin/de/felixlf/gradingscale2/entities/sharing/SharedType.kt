package de.felixlf.gradingscale2.entities.sharing

/** [payloadVersion] is per type, so that a change to rubrics does not stop older apps from reading grade scales. */
enum class SharedType(val wireName: String, val payloadVersion: Int) {
    GradeScales(wireName = "gradeScales", payloadVersion = 1),
    Rubrics(wireName = "rubrics", payloadVersion = 1),
}

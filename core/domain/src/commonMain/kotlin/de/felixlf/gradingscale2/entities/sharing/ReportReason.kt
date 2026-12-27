package de.felixlf.gradingscale2.entities.sharing

/** [wireName] is what the server stores and the review script reads; it looks at [Person] first. */
enum class ReportReason(val wireName: String) {
    Person("person"),
    Offensive("offensive"),
    Other("other"),
}

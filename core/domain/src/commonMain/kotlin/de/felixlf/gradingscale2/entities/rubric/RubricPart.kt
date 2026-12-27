package de.felixlf.gradingscale2.entities.rubric

/** What a merge of two versions of a rubric tells apart. The names are stored in notices: never rename one. */
enum class RubricPart {
    Name,
    Subject,
    Levels,
    Criteria,
    Descriptors,
}

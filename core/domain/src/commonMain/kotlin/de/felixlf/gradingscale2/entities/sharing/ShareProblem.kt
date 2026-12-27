package de.felixlf.gradingscale2.entities.sharing

/** What is wrong with a share, before anything is sent. */
enum class ShareProblem {
    Country,
    Name,
    City,
    Subject,
    SharedBy,
    Language,
    Scale,
    Rubric,
}

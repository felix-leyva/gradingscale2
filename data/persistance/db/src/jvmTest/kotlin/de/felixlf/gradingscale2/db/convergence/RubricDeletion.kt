package de.felixlf.gradingscale2.db.convergence

/** A teacher deleted a rubric on a device that had or had deleted [knownEvaluations]. */
internal class RubricDeletion(val rubricId: String, val knownEvaluations: Set<String>)

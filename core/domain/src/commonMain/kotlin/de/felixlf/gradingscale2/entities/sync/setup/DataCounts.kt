package de.felixlf.gradingscale2.entities.sync.setup

/**
 * How much of a teacher's own work one side has, for the question of the first sign-in (#116). [ownScales] leaves out
 * built-in scales nobody touched: no card shows the number, but changed scales can be all there is.
 */
data class DataCounts(val rubrics: Int, val classes: Int, val students: Int, val evaluations: Int, val ownScales: Int)

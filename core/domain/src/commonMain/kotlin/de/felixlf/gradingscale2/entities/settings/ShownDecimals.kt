package de.felixlf.gradingscale2.entities.settings

/** How many decimals a number beside a grade has. The names are stored: never rename one. */
enum class ShownDecimals(val count: Int) {
    Whole(0),
    One(1),
    Two(2),
}

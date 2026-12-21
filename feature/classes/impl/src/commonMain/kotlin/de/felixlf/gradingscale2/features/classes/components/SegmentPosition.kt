package de.felixlf.gradingscale2.features.classes.components

/** Where a lazy item sits inside a card drawn across several items: only the card's ends get rounded corners. */
internal enum class SegmentPosition(val roundsTop: Boolean, val roundsBottom: Boolean) {
    Top(roundsTop = true, roundsBottom = false),
    Middle(roundsTop = false, roundsBottom = false),
    Bottom(roundsTop = false, roundsBottom = true),
    Single(roundsTop = true, roundsBottom = true),
    ;

    companion object {
        /** Position of item [index] in a run of [count] items. */
        fun of(index: Int, count: Int): SegmentPosition = when {
            count == 1 -> Single
            index == 0 -> Top
            index == count - 1 -> Bottom
            else -> Middle
        }
    }
}

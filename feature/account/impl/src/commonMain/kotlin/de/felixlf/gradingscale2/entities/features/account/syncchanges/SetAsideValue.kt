package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.utils.fractionToPercentText

/** What a set-aside grade was, as far as the teacher needs it to enter it again. */
internal sealed interface SetAsideValue {
    /**
     * [exactPercentText] is written as it was typed, whatever decimals the teacher chose. Only for a grade typed as a
     * percentage: the level alone would not give it back.
     */
    data class Level(val name: String, val exactPercentText: String?) : SetAsideValue

    /** The level has no name that anybody knows. */
    data class Percent(val text: String) : SetAsideValue

    /** A damaged grade, or one of which neither the level nor a percentage is known. */
    data object Unreadable : SetAsideValue

    companion object {
        fun of(setAside: SetAsideGrade): SetAsideValue {
            val isExact = setAside.grade.exactPercent != null
            val percentText = setAside.percent?.fractionToPercentText()
            val levelName = setAside.levelName
            return when {
                isExact && percentText == null -> Unreadable
                levelName != null -> Level(levelName, percentText.takeIf { isExact })
                percentText != null -> Percent(percentText)
                else -> Unreadable
            }
        }
    }
}

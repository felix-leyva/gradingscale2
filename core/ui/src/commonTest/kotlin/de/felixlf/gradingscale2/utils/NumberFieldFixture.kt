package de.felixlf.gradingscale2.utils

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.util.toLocaleDoubleOrNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.assertEquals

/** A number field with a state behind it that takes the numbers from [minimum] to 100. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class NumberFieldFixture(
    private val scope: TestScope,
    initial: Double?,
    decimals: ShownDecimals = ShownDecimals.Two,
    isFocused: Boolean = true,
    private val delay: Long = 0L,
    private val minimum: Double = 0.01,
    private val selectAllOnSettle: Boolean = false,
    private val separator: Char = '.',
    restored: Map<String, List<Any?>>? = null,
) {
    /** Late or never answering: the test sets [number] itself. */
    var isAnswering = true

    /** What the field writes back when it takes no text, like the calculator; null like the dialog. */
    var fallbackOnRefusal: String? = null
    var isSendingAllowed = true

    var number by mutableStateOf(initial)
    var decimals by mutableStateOf(decimals)
    var isFocused by mutableStateOf(isFocused)
    val commits = mutableListOf<String>()
    private val registry = SaveableStateRegistry(restored) { true }
    lateinit var fieldState: TextFieldState
        private set

    val text: String get() = fieldState.text.toString()

    init {
        scope.backgroundScope.launchMolecule(RecompositionMode.Immediate) {
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry, LocalDecimalSeparator provides separator) {
                fieldState = numberFieldManager(
                    shownText = shown(),
                    number = number,
                    isFocused = this.isFocused,
                    delay = delay,
                    selectAllOnSettle = selectAllOnSettle,
                    onCommit = { commit(this, it) },
                )
            }
        }
        scope.runCurrent()
    }

    private fun shown(): String = number?.let {
        CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals)).percentText(it / 100.0, gradeScale = null)
    }.orEmpty()

    private fun commit(state: TextFieldState, text: String): Double? {
        commits += text
        if (!isSendingAllowed) return null
        val accepted = text.toLocaleDoubleOrNull()?.coerceIn(minimum, 100.0)
        if (accepted == null) {
            fallbackOnRefusal?.let { fallback -> if (!isFocused) state.edit { replace(0, length, fallback) } }
            return null
        }
        if (isAnswering) number = accepted
        return accepted
    }

    fun type(text: String) {
        write(text)
        settle()
    }

    /** Without the time a commit needs. */
    fun write(text: String) {
        fieldState.edit {
            replace(0, length, text)
            selection = TextRange(length)
        }
        scope.runCurrent()
    }

    fun answer(answer: Double?) {
        number = answer
        scope.runCurrent()
    }

    fun leave() {
        isFocused = false
        scope.runCurrent()
    }

    fun focus() {
        isFocused = true
        scope.runCurrent()
    }

    fun show(decimals: ShownDecimals) {
        this.decimals = decimals
        scope.runCurrent()
    }

    fun pass(millis: Long) {
        scope.advanceTimeBy(millis)
        scope.runCurrent()
    }

    fun assertShows(text: String, commits: List<String>) {
        assertEquals(text, this.text)
        assertEquals(commits, this.commits.toList())
    }

    fun save(): Map<String, List<Any?>> = registry.performSave()

    private fun settle() = pass(delay)
}

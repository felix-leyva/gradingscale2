package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import kotlinx.collections.immutable.PersistentList

/** The only place that changes where the user is. Every change is one new [AppNavState], never a step in between. */
internal interface AppNavController {
    /** The whole place, for the host that keeps the screens of every stack alive. */
    val state: AppNavState

    /** What is on top, for the lit tab and whether the bar shows. */
    val current: NavKey

    /** Never changes a stack: the tab comes back as it was left. */
    fun selectTab(tab: Destinations)

    /**
     * Puts [route] on top of the lit tab. A second call for the [current] one is ignored: two taps in the same frame
     * both arrive before the screen is left. So is a call while a tab without a stack is lit: the screen that asked for
     * it is gone.
     */
    fun open(route: NavKey)

    /**
     * Opens a student for grading in the lit tab and always puts the evaluation under them, so Back from a student is the
     * evaluation wherever the tap was.
     *
     * Every link to it is on a screen that has no student above it (the list of evaluations, an evaluation). While a
     * student is open it does nothing: that is the second tap in the frame of the first one. So the same student is never
     * opened twice, which would show the one reached with Next instead.
     */
    fun openGrading(evaluationId: String, studentId: String)

    /**
     * For late answers ("deleted", "saved as draft"): the screen may be hidden or covered, so it names its own route
     * instead of "the top one". Does nothing when the route is gone.
     */
    fun close(route: NavKey)

    /** Like [close], but puts [newRoute] in its place (wizard → editor after saving, rubric → its duplicate). */
    fun replace(route: NavKey, newRoute: NavKey)

    /** One level up in the lit tab, then to Grades List. There it does nothing: the system leaves the app. */
    fun back()
}

@Composable
internal fun rememberAppNavController(): AppNavController =
    rememberSaveable(saver = AppNavControllerSaver) { AppNavControllerImpl(AppNavState.Start) }

/** Accepts any stored type: before this one, the app stored a NavBackStack, which is not text. */
internal val AppNavControllerSaver = Saver<AppNavControllerImpl, Any>(
    save = { AppNavStateCodec.encode(it.state) },
    restore = { saved -> AppNavControllerImpl((saved as? String)?.let(AppNavStateCodec::decode) ?: AppNavState.Start) },
)

internal class AppNavControllerImpl(initialState: AppNavState) : AppNavController {
    override var state: AppNavState by mutableStateOf(initialState)
        private set

    override val current: NavKey get() = state.stackOf(state.tab)?.lastOrNull() ?: state.tab

    override fun selectTab(tab: Destinations) {
        state = state.copy(tab = tab)
    }

    override fun open(route: NavKey) {
        val stack = state.stackOf(state.tab) ?: return
        if (current != route) state = state.withStack(state.tab, stack.adding(route))
    }

    override fun openGrading(evaluationId: String, studentId: String) {
        val stack = state.stackOf(state.tab) ?: return
        if (current is GradeStudentRoute) return
        val evaluation = EvaluationRoute(evaluationId)
        val stackWithEvaluation = if (current == evaluation) stack else stack.adding(evaluation)
        state = state.withStack(state.tab, stackWithEvaluation.adding(GradeStudentRoute(evaluationId, studentId)))
    }

    override fun close(route: NavKey) = changeStackWith(route) { stack, index -> stack.removingAt(index) }

    override fun replace(route: NavKey, newRoute: NavKey) =
        changeStackWith(route) { stack, index -> stack.replacingAt(index, newRoute) }

    override fun back() {
        val stack = state.stackOf(state.tab)
        state = if (stack.isNullOrEmpty()) {
            state.copy(tab = Destinations.GradeScaleList)
        } else {
            state.withStack(state.tab, stack.removingAt(stack.lastIndex))
        }
    }

    /** The lit tab first, and the topmost of equal routes: that is the one the user looks at. */
    private fun changeStackWith(route: NavKey, change: (stack: PersistentList<NavKey>, index: Int) -> PersistentList<NavKey>) {
        val owner = (listOf(state.tab) + Destinations.entries).firstOrNull { route in state.stackOf(it).orEmpty() } ?: return
        val stack = state.stackOf(owner) ?: return
        state = state.withStack(owner, change(stack, stack.lastIndexOf(route)))
    }
}

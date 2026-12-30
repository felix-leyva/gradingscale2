package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** The only place that changes where the user is. Every change is one new [AppNavState], never a step in between. */
internal interface AppNavController {
    /** The whole place, for the host that keeps the screens of every part alive, and for the lit tab and part. */
    val state: AppNavState

    /** What is on top: a main tab, the list of a part, or a route above it. */
    val current: NavKey

    /** Never changes a stack: the tab comes back as it was left. */
    fun selectTab(tab: Destinations)

    /** Never changes a stack: a wizard may be open there. Nor the lit tab: that was another tap in the same frame. */
    fun selectPart(part: RubricPart)

    /**
     * Back to the list of the lit part. Does nothing while a wizard or editor is open: only their own arrow or × knows
     * whether something would be lost. Nor while another main tab is lit: that was another tap in the same frame.
     */
    fun tapOnLitPart()

    /**
     * Shows [route] in the part that owns it ([partOf]) and lights that part, so Back never depends on where the tap
     * was. It takes the place of what was open there, because each part has one screen above its list. Only in Rubrics
     * an open screen stays and is just shown: a wizard or editor can hold work that is not finished.
     *
     * Does nothing while another main tab is lit: this is then a second tap or a late answer in the frame of the tab
     * change, and must not pull the user back.
     */
    fun open(route: NavKey)

    /**
     * Opens a student for grading and always puts the evaluation under them, so Back from a student is the evaluation
     * wherever the tap was (the list, the evaluation, the form for a new one over the editor).
     *
     * None of these screens is above an open student. So while a student is on top this is the second tap in the frame
     * of the first one, and does nothing. The same student is therefore never opened twice, which would show the one
     * reached with Next instead. Like [open] it does nothing while another main tab is lit.
     */
    fun openGrading(evaluationId: String, studentId: String)

    /**
     * For late answers ("deleted", "saved as draft"): the screen may be hidden or covered, so it names its own route
     * instead of "the top one". What is above it goes too: without the evaluation the arrow of its student would lie.
     * Never changes the lit tab or part. Does nothing when the route is gone.
     */
    fun close(route: NavKey)

    /** Puts [newRoute] in the place of [route] (wizard → editor after saving, rubric → its duplicate). Else like [close]. */
    fun replace(route: NavKey, newRoute: NavKey)

    /** Keeps the part and country of Import. Nothing while another tab is lit: a late tap in the frame of the change. */
    fun changeImport(place: ImportPlace)

    /**
     * Lights Import on [part], keeping the country. For the way from Rubrics & Classes: nothing while another tab is lit.
     */
    fun openImport(part: ImportPart)

    /**
     * From Import to the list which holds a copy made there: Grades List or Rubrics. False, and nothing happens, while
     * another tab is lit (a late answer must not pull the user back) or while a rubric wizard or editor is open, which
     * would be shown in place of the copy.
     */
    fun showCopies(part: ImportPart): Boolean

    /**
     * Opens the editor of a rubric which the user asked for, from any tab. A wizard or editor which was open stays
     * below it, so no unfinished work is lost.
     */
    fun openCopy(rubricId: String)

    /**
     * Opens a class which the user asked for, from any tab. It takes the place of what was open in Classes, where every
     * change is saved at once.
     */
    fun openClass(classId: String)

    /** As after an installation: Grades List, and nothing above the lists. What was unfinished is lost. */
    fun startOver()

    /** Nothing above the lists, on the tab and part where the teacher is. What was unfinished is lost. */
    fun closeScreens()

    /** One level up in the lit part, then to Grades List. There it does nothing: the system leaves the app. */
    fun back()
}

/**
 * For callbacks of [screen] that lead to another one. They can come late: the answer ("evaluation created") or the second
 * tap may arrive in the frame in which the user already went to another part, and must not pull them out of it.
 */
internal fun AppNavController.whileOnTop(screen: NavKey, change: AppNavController.() -> Unit) {
    if (current == screen) change()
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

    private val isInRubricsAndClasses: Boolean get() = state.tab == Destinations.RubricsAndClasses

    override val current: NavKey
        get() = if (isInRubricsAndClasses) state.stackOf(state.part).lastOrNull() ?: state.part else state.tab

    override fun selectTab(tab: Destinations) {
        state = state.copy(tab = tab)
    }

    override fun selectPart(part: RubricPart) {
        state = state.copy(part = part)
    }

    override fun tapOnLitPart() {
        if (!isInRubricsAndClasses || current == CreateRubricRoute || current is EditRubricRoute) return
        state = state.withStack(state.part, persistentListOf())
    }

    override fun open(route: NavKey) {
        val owner = partOf(route) ?: return
        if (!isInRubricsAndClasses) return
        val keepsOpenScreen = owner == RubricPart.Rubrics && state.rubrics.isNotEmpty()
        val shown = if (keepsOpenScreen) state else state.withStack(owner, persistentListOf(route))
        state = shown.copy(part = owner)
    }

    override fun openGrading(evaluationId: String, studentId: String) {
        if (!isInRubricsAndClasses || current is GradeStudentRoute) return
        state = state.copy(
            part = RubricPart.Evaluations,
            evaluations = persistentListOf(EvaluationRoute(evaluationId), GradeStudentRoute(evaluationId, studentId)),
        )
    }

    override fun close(route: NavKey) =
        changeStackWith(route) { stack, index -> stack.take(index).toPersistentList() }

    override fun replace(route: NavKey, newRoute: NavKey) =
        changeStackWith(route) { stack, index -> stack.replacingAt(index, newRoute) }

    override fun changeImport(place: ImportPlace) {
        if (state.tab == Destinations.GradeImporter) state = state.copy(importPlace = place)
    }

    override fun openImport(part: ImportPart) {
        if (!isInRubricsAndClasses) return
        state = state.copy(tab = Destinations.GradeImporter, importPlace = state.importPlace.copy(part = part))
    }

    override fun showCopies(part: ImportPart): Boolean {
        val isRubricsBusy = part == ImportPart.Rubrics && state.rubrics.isNotEmpty()
        if (state.tab != Destinations.GradeImporter || isRubricsBusy) return false
        state = when (part) {
            ImportPart.GradeScales -> state.copy(tab = Destinations.GradeScaleList)
            ImportPart.Rubrics -> state.copy(tab = Destinations.RubricsAndClasses, part = RubricPart.Rubrics)
        }
        return true
    }

    override fun openCopy(rubricId: String) {
        val route = EditRubricRoute(rubricId)
        state = state.copy(
            tab = Destinations.RubricsAndClasses,
            part = RubricPart.Rubrics,
            rubrics = state.rubrics.removing(route).adding(route),
        )
    }

    override fun openClass(classId: String) {
        state = state.copy(
            tab = Destinations.RubricsAndClasses,
            part = RubricPart.Classes,
            classes = persistentListOf(ClassRoute(classId)),
        )
    }

    override fun startOver() {
        state = AppNavState.Start
    }

    override fun closeScreens() {
        state = state.copy(evaluations = persistentListOf(), rubrics = persistentListOf(), classes = persistentListOf())
    }

    override fun back() {
        val stack = state.stackOf(state.part)
        state = if (isInRubricsAndClasses && stack.isNotEmpty()) {
            state.withStack(state.part, stack.removingAt(stack.lastIndex))
        } else {
            state.copy(tab = Destinations.GradeScaleList)
        }
    }

    private fun changeStackWith(route: NavKey, change: (stack: PersistentList<NavKey>, index: Int) -> PersistentList<NavKey>) {
        val owner = partOf(route) ?: return
        val stack = state.stackOf(owner)
        val index = stack.indexOf(route)
        if (index >= 0) state = state.withStack(owner, change(stack, index))
    }
}

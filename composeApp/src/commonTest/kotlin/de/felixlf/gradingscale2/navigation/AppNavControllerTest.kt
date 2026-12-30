package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.navigation.Destinations.RubricsAndClasses
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

class AppNavControllerTest {
    private val evaluation = EvaluationRoute("e1")
    private val student = GradeStudentRoute("e1", "s1")
    private val editor = EditRubricRoute("r1")
    private val schoolClass = ClassRoute("c1")
    private val otherTabs = Destinations.entries - RubricsAndClasses

    /** Every part is deep, so a change in the wrong stack is never missed. */
    private val deep = stateOf(RubricPart.Evaluations, listOf(evaluation, student), listOf(editor), listOf(schoolClass))

    private fun stateOf(
        part: RubricPart,
        evaluations: List<NavKey> = emptyList(),
        rubrics: List<NavKey> = emptyList(),
        classes: List<NavKey> = emptyList(),
        tab: Destinations = RubricsAndClasses,
    ) = AppNavState(
        tab = tab,
        part = part,
        evaluations = evaluations.toPersistentList(),
        rubrics = rubrics.toPersistentList(),
        classes = classes.toPersistentList(),
        importPlace = AppNavState.Start.importPlace,
    )

    private fun after(before: AppNavState, change: AppNavController.() -> Unit): AppNavState =
        AppNavControllerImpl(before).apply(change).state

    private fun assertChange(before: AppNavState, after: AppNavState, change: AppNavController.() -> Unit) =
        assertEquals(after, after(before, change))

    @Test
    fun start_isGradesList_andTheFirstPartIsEvaluations() {
        assertEquals(stateOf(RubricPart.Evaluations, tab = Destinations.GradeScaleList), AppNavState.Start)
        val sut = AppNavControllerImpl(AppNavState.Start)
        assertEquals(Destinations.GradeScaleList, sut.current)
        sut.selectTab(RubricsAndClasses)
        assertEquals(RubricPart.Evaluations, sut.current)
    }

    @Test
    fun closeScreens_leavesNothingAboveTheLists_andKeepsTheRest() = Destinations.entries.forEach { tab ->
        RubricPart.entries.forEach { part ->
            val place = ImportPlace(ImportPart.Rubrics, country = "Spain")
            val before = deep.copy(tab = tab, part = part, importPlace = place)
            assertChange(before, stateOf(part).copy(tab = tab, importPlace = place)) { closeScreens() }
        }
    }

    @Test
    fun startOver_leavesNothingOpen_whereverTheUserIs() = listOf(deep, deep.copy(tab = Destinations.GradeImporter)).forEach {
        assertChange(it, AppNavState.Start) { startOver() }
    }

    @Test
    fun current_isTheTopOfTheLitPart_orTheLitTab() {
        fun current(state: AppNavState) = AppNavControllerImpl(state).current
        assertEquals(student, current(deep))
        assertEquals(editor, current(deep.copy(part = RubricPart.Rubrics)))
        assertEquals(schoolClass, current(deep.copy(part = RubricPart.Classes)))
        RubricPart.entries.forEach { part -> assertEquals(part, current(stateOf(part))) }
        otherTabs.forEach { tab -> assertEquals(tab, current(deep.copy(tab = tab))) }
    }

    @Test
    fun selectTab_changesOnlyTheTab() = Destinations.entries.forEach { from ->
        Destinations.entries.forEach { to -> assertChange(deep.copy(tab = from), deep.copy(tab = to)) { selectTab(to) } }
    }

    @Test
    fun selectPart_changesOnlyThePart() = Destinations.entries.forEach { tab ->
        RubricPart.entries.forEach { from ->
            RubricPart.entries.forEach { to ->
                assertChange(deep.copy(tab = tab, part = from), deep.copy(tab = tab, part = to)) { selectPart(to) }
            }
        }
    }

    /** Table 2.2: the arrow (close) and system Back (back) of each screen lead to the same place. */
    @Test
    fun arrowAndBack_goOneLevelUpInsideThePart() {
        val rows = listOf(
            listOf(evaluation) to emptyList(),
            listOf(evaluation, student) to listOf(evaluation),
            listOf(CreateRubricRoute) to emptyList(),
            listOf(editor) to emptyList(),
            listOf(schoolClass) to emptyList(),
            listOf(AllStudentsRoute) to emptyList(),
        )
        assertEquals(allRoutes.map { it::class }.toSet(), rows.map { (stack, _) -> stack.last()::class }.toSet())
        rows.forEach { (stack, stackAfter) ->
            val part = checkNotNull(partOf(stack.last()))
            val before = deep.copy(part = part).withStack(part, stack.toPersistentList())
            val expected = before.withStack(part, stackAfter.toPersistentList())
            assertChange(before, expected) { close(stack.last()) }
            assertChange(before, expected) { back() }
        }
    }

    /** Table 2.2, last column. */
    @Test
    fun tapOnLitPart_goesToTheList_butNeverClosesAWizardOrEditor() {
        val rows = listOf(
            listOf(evaluation) to emptyList(),
            listOf(evaluation, student) to emptyList(),
            listOf(CreateRubricRoute) to listOf(CreateRubricRoute),
            listOf(editor) to listOf(editor),
            listOf(schoolClass) to emptyList(),
            listOf(AllStudentsRoute) to emptyList(),
        )
        assertEquals(allRoutes.map { it::class }.toSet(), rows.map { (stack, _) -> stack.last()::class }.toSet())
        rows.forEach { (stack, stackAfter) ->
            val part = checkNotNull(partOf(stack.last()))
            val before = deep.copy(part = part).withStack(part, stack.toPersistentList())
            assertChange(before, before.withStack(part, stackAfter.toPersistentList())) { tapOnLitPart() }
        }
    }

    @Test
    fun tapOnLitPart_atAList_doesNothing() = RubricPart.entries.forEach { part ->
        val list = deep.copy(part = part).withStack(part, emptyList<NavKey>().toPersistentList())
        assertChange(list, list) { tapOnLitPart() }
    }

    /** The other tab was tapped in the same frame: the part is not lit any more. */
    @Test
    fun tapOnLitPart_whileAnotherTabIsLit_doesNothing() = otherTabs.forEach { tab ->
        RubricPart.entries.forEach { part ->
            assertChange(
                deep.copy(tab = tab, part = part),
                deep.copy(tab = tab, part = part),
            ) { tapOnLitPart() }
        }
    }

    @Test
    fun whileOnTop_changesOnlyFromTheShownScreen() {
        assertChange(deep, deep.withStack(RubricPart.Evaluations, persistentStack(evaluation))) { whileOnTop(student) { back() } }
        assertChange(deep, deep) { whileOnTop(evaluation) { back() } }
        assertChange(deep.copy(part = RubricPart.Classes), deep.copy(part = RubricPart.Classes)) { whileOnTop(student) { back() } }
        otherTabs.forEach { tab -> assertChange(deep.copy(tab = tab), deep.copy(tab = tab)) { whileOnTop(student) { back() } } }
    }

    @Test
    fun back_atEveryRoot_goesToGradesList_keepsPartAndStacks_andStaysThere() {
        RubricPart.entries.forEach { part ->
            val list = deep.copy(part = part).withStack(part, emptyList<NavKey>().toPersistentList())
            assertChange(list, list.copy(tab = Destinations.GradeScaleList)) { back() }
        }
        Destinations.entries.filter { it != RubricsAndClasses }.forEach { tab ->
            assertChange(deep.copy(tab = tab), deep.copy(tab = Destinations.GradeScaleList)) { back() }
        }
    }

    @Test
    fun open_fromEveryPart_landsInTheOwnerAndLeavesTheOthers() = RubricPart.entries.forEach { from ->
        val otherEvaluation = EvaluationRoute("e2")
        assertChange(
            deep.copy(part = from),
            deep.copy(part = RubricPart.Evaluations).withStack(RubricPart.Evaluations, persistentStack(otherEvaluation)),
        ) { open(otherEvaluation) }
        assertChange(
            deep.copy(part = from),
            deep.copy(part = RubricPart.Classes).withStack(RubricPart.Classes, persistentStack(AllStudentsRoute)),
        ) { open(AllStudentsRoute) }
        val noRubricOpen = deep.copy(part = from).withStack(RubricPart.Rubrics, persistentStack())
        assertChange(
            noRubricOpen,
            noRubricOpen.copy(part = RubricPart.Rubrics).withStack(RubricPart.Rubrics, persistentStack(CreateRubricRoute)),
        ) { open(CreateRubricRoute) }
    }

    @Test
    fun open_theSameEvaluationAgain_goesBackToIt() =
        assertChange(deep, deep.withStack(RubricPart.Evaluations, persistentStack(evaluation))) { open(evaluation) }

    /** "New rubric" of the empty list of evaluations: a wizard or editor may hold work, so it is only shown. */
    @Test
    fun open_whileARubricIsOpen_onlyShowsIt() = listOf(CreateRubricRoute, editor).forEach { openRoute ->
        listOf(CreateRubricRoute, EditRubricRoute("r2")).forEach { route ->
            val before = stateOf(RubricPart.Evaluations, rubrics = listOf(openRoute), classes = listOf(schoolClass))
            assertChange(before, before.copy(part = RubricPart.Rubrics)) { open(route) }
        }
    }

    @Test
    fun openCopy_putsTheEditorOnTop_andNeverTwiceIntoTheStack() {
        val other = EditRubricRoute("r2")
        fun rubrics(vararg routes: NavKey) = stateOf(RubricPart.Rubrics, rubrics = routes.toList())

        assertChange(rubrics(editor), rubrics(editor, other)) { openCopy("r2") }
        assertChange(rubrics(editor), rubrics(editor)) { openCopy("r1") }
        assertChange(rubrics(editor, other), rubrics(other, editor)) { openCopy("r1") }
        assertChange(rubrics(CreateRubricRoute).copy(tab = Destinations.GradeScaleList), rubrics(CreateRubricRoute, editor)) {
            openCopy("r1")
        }
    }

    @Test
    fun openClass_takesThePlaceOfWhatWasOpenInClasses_fromAnyTab() = Destinations.entries.forEach { tab ->
        val before = deep.copy(tab = tab)
        val after = before.copy(tab = RubricsAndClasses, part = RubricPart.Classes, classes = persistentListOf(ClassRoute("c2")))
        assertChange(before, after) { openClass("c2") }
    }

    /** A second tap or a late answer in the frame in which the first tap already chose the calculator. */
    @Test
    fun open_whileAnotherTabIsLit_doesNothing() = otherTabs.forEach { tab ->
        val before = deep.copy(tab = tab)
        allRoutes.forEach { route -> assertChange(before, before) { open(route) } }
        assertChange(before.copy(part = RubricPart.Rubrics), before.copy(part = RubricPart.Rubrics)) { openGrading("e2", "s2") }
    }

    /** They are no routes: nobody owns them. */
    @Test
    fun open_aTabOrAPart_doesNothing() =
        (Destinations.entries + RubricPart.entries).forEach { root -> assertChange(deep, deep) { open(root) } }

    /**
     * Every link to a student: a row of the list, an evaluation (opened from the list or from a class), and the form for
     * a new evaluation in the list and over the editor. None of them is above an open student.
     */
    @Test
    fun openGrading_everyPath_endsWithTheEvaluationUnderTheStudent() = listOf(
        stateOf(RubricPart.Evaluations, rubrics = listOf(CreateRubricRoute)),
        stateOf(RubricPart.Evaluations, evaluations = listOf(evaluation), classes = listOf(schoolClass)),
        stateOf(RubricPart.Rubrics, rubrics = listOf(editor)),
        // From the editor, over another evaluation that was open, and over a student who was left there.
        stateOf(RubricPart.Rubrics, evaluations = listOf(EvaluationRoute("e2")), rubrics = listOf(editor)),
        stateOf(
            RubricPart.Rubrics,
            evaluations = listOf(EvaluationRoute("e2"), GradeStudentRoute("e2", "s2")),
            rubrics = listOf(editor),
        ),
    ).forEach { before ->
        val expected = before.copy(part = RubricPart.Evaluations)
            .withStack(RubricPart.Evaluations, persistentStack(evaluation, student))
        assertChange(before, expected) { openGrading("e1", "s1") }
    }

    /** Class → evaluation → Back → Classes, and editor → grading → Back, Back → Rubrics: what was open there still is. */
    @Test
    fun linksBetweenParts_keepWhatWasOpen() {
        val sut = AppNavControllerImpl(stateOf(RubricPart.Classes, classes = listOf(schoolClass)))
        sut.open(evaluation)
        sut.back()
        assertEquals(RubricPart.Evaluations, sut.current)
        sut.selectPart(RubricPart.Classes)
        assertEquals(schoolClass, sut.current)

        sut.selectPart(RubricPart.Rubrics)
        sut.open(editor)
        sut.openGrading("e1", "s1")
        sut.back()
        assertEquals(evaluation, sut.current)
        sut.back()
        assertEquals(RubricPart.Evaluations, sut.current)
        sut.selectPart(RubricPart.Rubrics)
        assertEquals(editor, sut.current)
        assertEquals(stateOf(RubricPart.Rubrics, rubrics = listOf(editor), classes = listOf(schoolClass)), sut.state)
    }

    @Test
    fun close_reachesAHiddenRouteAndKeepsTabAndPart() = listOf(
        RubricPart.Evaluations to evaluation,
        RubricPart.Rubrics to editor,
        RubricPart.Classes to schoolClass,
    ).forEach { (owner, route) ->
        Destinations.entries.forEach { tab ->
            RubricPart.entries.forEach { lit ->
                val before = deep.copy(tab = tab, part = lit)
                assertChange(before, before.withStack(owner, persistentStack())) { close(route) }
            }
        }
    }

    /** "Delete evaluation" while its student is open: alone, the arrow of the student would name an evaluation that is gone. */
    @Test
    fun close_aCoveredRoute_removesWhatIsAboveItToo() =
        assertChange(deep, deep.withStack(RubricPart.Evaluations, persistentStack())) { close(evaluation) }

    /** "Closed" arrives after the user came back and opened another one: the arrow has closed the first one already. */
    @Test
    fun close_goneRoute_doesNothing() {
        assertChange(deep, deep) {
            close(EvaluationRoute("e2"))
            close(GradeStudentRoute("e1", "s2"))
            close(EditRubricRoute("r2"))
            close(CreateRubricRoute)
            close(AllStudentsRoute)
        }
        assertChange(
            stateOf(RubricPart.Rubrics, rubrics = listOf(CreateRubricRoute)),
            stateOf(RubricPart.Rubrics, rubrics = listOf(editor)),
        ) {
            close(CreateRubricRoute)
            open(editor)
            close(CreateRubricRoute)
        }
    }

    @Test
    fun replace_swapsTheNamedRoute_onTopOrHidden() = Destinations.entries.forEach { tab ->
        RubricPart.entries.forEach { lit ->
            val wizard = stateOf(lit, listOf(evaluation, student), listOf(CreateRubricRoute), listOf(schoolClass), tab)
            assertChange(wizard, wizard.withStack(RubricPart.Rubrics, persistentStack(editor))) { replace(CreateRubricRoute, editor) }
            assertChange(wizard, wizard.withStack(RubricPart.Classes, persistentStack(ClassRoute("copy")))) {
                replace(schoolClass, ClassRoute("copy"))
            }
        }
    }

    @Test
    fun replace_goneRoute_doesNothing() = assertChange(deep, deep) { replace(CreateRubricRoute, EditRubricRoute("r2")) }

    /** Two fingers, or a double tap: both taps get past the resumed guard of the screen. Each pair in both orders. */
    @Test
    fun twoTapsInOneFrame_neverMixTwoWays() {
        val list = stateOf(RubricPart.Evaluations, rubrics = listOf(editor))
        val openFirst = list.copy(evaluations = persistentStack(evaluation))
        val gradingFirst = list.copy(evaluations = persistentStack(evaluation, student))
        val second = EvaluationRoute("e2")
        val calculator = Destinations.GradeScaleCalculator

        assertChange(list, openFirst.copy(tab = calculator)) {
            open(evaluation)
            selectTab(calculator)
        }
        assertChange(list, list.copy(tab = calculator)) {
            selectTab(calculator)
            open(evaluation)
        }
        assertChange(list, openFirst.copy(part = RubricPart.Classes)) {
            open(evaluation)
            selectPart(RubricPart.Classes)
        }
        assertChange(list, openFirst) {
            selectPart(RubricPart.Classes)
            open(evaluation)
        }
        assertChange(list, list.copy(tab = calculator, part = RubricPart.Classes)) {
            selectTab(calculator)
            selectPart(RubricPart.Classes)
        }
        assertChange(list, list.copy(tab = calculator, part = RubricPart.Classes)) {
            selectPart(RubricPart.Classes)
            selectTab(calculator)
        }

        assertChange(list, openFirst) {
            open(evaluation)
            open(evaluation)
        }
        assertChange(list, openFirst) {
            open(second)
            open(evaluation)
        }
        assertChange(list, gradingFirst) {
            openGrading("e1", "s1")
            openGrading("e1", "s1")
        }
        assertChange(list, gradingFirst) {
            openGrading("e1", "s1")
            openGrading("e2", "s2")
        }
        assertChange(list, gradingFirst) {
            open(second)
            openGrading("e1", "s1")
        }
        assertChange(list, list.copy(evaluations = persistentStack(second))) {
            openGrading("e1", "s1")
            open(second)
        }

        assertChange(openFirst, list) {
            openGrading("e1", "s1")
            close(evaluation)
        }
        assertChange(openFirst, gradingFirst) {
            close(evaluation)
            openGrading("e1", "s1")
        }
        assertChange(gradingFirst, openFirst) {
            close(student)
            close(student)
        }

        val rubrics = stateOf(RubricPart.Rubrics)
        assertChange(rubrics, stateOf(RubricPart.Rubrics, rubrics = listOf(CreateRubricRoute))) {
            open(CreateRubricRoute)
            open(editor)
        }
        assertChange(rubrics, stateOf(RubricPart.Rubrics, rubrics = listOf(editor))) {
            open(editor)
            open(CreateRubricRoute)
        }
    }

    private fun persistentStack(vararg routes: NavKey) = routes.toList().toPersistentList()
}

package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/** One app: the stored items, the server, and the publisher which outlives the windows. */
internal class ShareTestRun(private val testScope: TestScope) {
    val rubric = MutableStateFlow<Rubric?>(ShareFixtures.rubric)
    val scale = MutableStateFlow<GradeScale?>(ShareFixtures.scale)
    var isDatabaseStuck = false

    /** Holds every later read of the rubric until it completes. */
    var readGate: CompletableDeferred<Unit>? = null
    val catalog = FakeSharedCatalog()
    val accounts = FakeSessionAccountService()
    val rules = FakeAcceptedRules()
    val snackbars = mutableListOf<UiText>()
    private val dispatcher = UnconfinedTestDispatcher(testScope.testScheduler)
    private val publisher = SharePublisher(
        catalog = catalog,
        showSnackbar = ShowTextSnackbarUseCase { message, _ -> snackbars += message },
        scope = CoroutineScope(dispatcher + SupervisorJob()),
    )

    fun openWindow(target: ShareTarget = ShareTarget.Rubric("rubric"), defaultCountry: String? = "DE"): ShareUIModelImpl {
        val sut = ShareUIModelImpl(
            scope = CoroutineScope(dispatcher + SupervisorJob()),
            source = ShareSource(
                getRubric = GetRubricUseCase {
                    val hold = readGate
                    if (isDatabaseStuck) rubric.filter { false } else rubric.onStart { hold?.await() }
                },
                getGradeScale = GetGradeScaleByIdUseCase { id -> MutableStateFlow(scale.value?.takeIf { it.id == id }) },
            ),
            publisher = publisher,
            rules = ShareRulesGate(rules.get, rules.accept),
            accountService = accounts,
            defaultCountry = defaultCountry,
        )
        sut.uiState.filterNotNull().launchIn(testScope.backgroundScope + dispatcher)
        sut.sendCommand(ShareCommand.Load(target))
        testScope.testScheduler.runCurrent()
        return sut
    }
}

internal val ShareUIModelImpl.form: ShareUIState.Form get() = uiState.value as ShareUIState.Form

internal fun ShareUIModelImpl.edit(change: (ShareDetails) -> ShareDetails) = sendCommand(ShareCommand.Edit(change))

internal fun ShareUIModelImpl.submit() = sendCommand(ShareCommand.Submit)

private operator fun CoroutineScope.plus(dispatcher: kotlinx.coroutines.CoroutineDispatcher) =
    CoroutineScope(coroutineContext.plus(dispatcher))

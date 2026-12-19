package de.felixlf.gradingscale2.entities.features.rubric.overview

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RubricOverviewUIModelTest {
    private val first = Rubric(id = "r1", name = "Oral", gradeScaleId = LevelsTestFixtures.grundschule.id, criteria = persistentListOf())
    private val second = first.copy(id = "r2", name = "Essay", gradeScaleId = LevelsTestFixtures.kmk.id)
    private val rubrics = listOf(first, second).associateBy { it.id }
    private val scales = listOf(LevelsTestFixtures.grundschule, LevelsTestFixtures.kmk).associateBy { it.id }

    @Test
    fun overview_loadsRubricWithScaleAndSwitchesOnSecondLoad() = runTest {
        val sut = RubricOverviewUIModelImpl(
            scope = backgroundScope,
            getRubric = { id -> flowOf(rubrics[id]) },
            getGradeScaleById = { id -> flowOf(scales[id]) },
        )
        sut.uiState.test {
            assertEquals(RubricOverviewUIState.Loading, awaitItem())
            sut.sendCommand(RubricOverviewCommand.Load("r1"))
            assertEquals(RubricOverviewUIState(isLoading = false, rubric = first, gradeScale = LevelsTestFixtures.grundschule), awaitItem())
            sut.sendCommand(RubricOverviewCommand.Load("r2"))
            assertEquals(RubricOverviewUIState(isLoading = false, rubric = second, gradeScale = LevelsTestFixtures.kmk), awaitItem())
            sut.sendCommand(RubricOverviewCommand.Load("missing"))
            assertEquals(RubricOverviewUIState(isLoading = false, rubric = null, gradeScale = null), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}

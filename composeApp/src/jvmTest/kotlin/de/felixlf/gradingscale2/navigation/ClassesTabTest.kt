package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import arrow.core.None
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import de.felixlf.gradingscale2.entities.usecases.classes.CreateClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentError
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentDetailsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberError
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.classes.di.classesFeatureModule
import de.felixlf.gradingscale2.feature.export.api.ClassExportWindowEntry
import de.felixlf.gradingscale2.feature.gradescales.api.GradeScalesScreenEntry
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module
import kotlin.test.Test

/** The part Classes comes back as it was left (#68), with the real Classes screen on a wide window. */
@OptIn(ExperimentalTestApi::class)
class ClassesTabTest {
    private val classes = listOf(
        SchoolClass(id = "a", name = "9a"),
        SchoolClass(id = "b", name = "9b"),
        SchoolClass(id = "old", name = "8c", archived = true),
    )
    private val app = NavTestApp(
        listOf(
            classesFeatureModule,
            module {
                single { SharingAvailability(isAvailable = false) }
                single { SnackbarHostState() }
                single<DispatcherProvider> { MainDispatchers }
                single { ClassExportWindowEntry { _, _ -> } }
                single { GradeScalesScreenEntry { _, _, _, _, _ -> } }
                single { GetClassesUseCase { flowOf(classes.map { ClassSummary(it, persistentListOf(), 0) }.toImmutableList()) } }
                single {
                    GetClassUseCase { id ->
                        flowOf(ClassDetails(classes.first { it.id == id }, persistentListOf(), persistentListOf()))
                    }
                }
                single { GetStudentsUseCase { flowOf(persistentListOf()) } }
                single { GetStudentDetailsUseCase { flowOf(null) } }
                single { RenameStudentUseCase { _, _ -> None } }
                single { DeleteStudentUseCase { _, _ -> DeleteStudentError.NotFound.left() } }
                single { RestoreStudentUseCase { None } }
                single { ShowTextSnackbarUseCase { _, _ -> } }
                single { AddClassMembersUseCase { _, _, _ -> None } }
                single { UndoAddClassMembersUseCase { None } }
                single { RemoveClassMemberUseCase { _, _ -> RemoveClassMemberError.NotMember.left() } }
                single { RestoreClassMemberUseCase { None } }
                single { CreateClassUseCase { _, _ -> None } }
                single { DeleteClassUseCase { error("not used") } }
                single { RenameClassUseCase { _, _ -> None } }
                single { SetClassArchivedUseCase { _, _ -> None } }
            },
        ),
    )

    @Test
    fun `Classes keeps the chosen class and the open archive after a tab change`() = app.run(widthDp = 1300) {
        with(app) {
            navigate {
                selectTab(Destinations.RubricsAndClasses)
                selectPart(RubricPart.Classes)
            }
        }
        onNode(isSelectable() and hasText("9a")).assertIsSelected()
        onNode(isSelectable() and hasText("8c")).assertDoesNotExist()
        onNode(isSelectable() and hasText("9b")).performClick()
        onNode(hasText("Archived", substring = true)).performClick()
        waitForIdle()

        with(app) { navigate { selectTab(Destinations.GradeScaleList) } }
        onNode(isSelectable() and hasText("9b")).assertDoesNotExist()
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }

        onNode(isSelectable() and hasText("9b")).assertIsSelected()
        onNode(isSelectable() and hasText("9a")).assertIsNotSelected()
        onNode(isSelectable() and hasText("8c")).assertIsDisplayed()
    }
}

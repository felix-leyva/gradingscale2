package de.felixlf.gradingscale2.feature.classes.di

import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassCreator
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassLifecycleActions
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassMemberActions
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIModel
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIModel
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIModel
import de.felixlf.gradingscale2.entities.features.classes.students.StudentActions
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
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
import de.felixlf.gradingscale2.feature.classes.api.EditClassWindowEntry
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.features.classes.components.ComposeClassesTexts
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotSame

/** The production module with fake use cases: every UIModel and collaborator resolves (construction only). */
class ClassesFeatureModuleTest {
    @Test
    fun koinGraph_resolvesUIModels() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakes = module {
            single<DispatcherProvider> {
                object : DispatcherProvider {
                    override val main: CoroutineDispatcher = dispatcher
                    override val immediate: CoroutineDispatcher = dispatcher
                    override val io: CoroutineDispatcher = dispatcher
                }
            }
            single<ShowTextSnackbarUseCase> { ShowTextSnackbarUseCase { _, _ -> } }
            single<GetClassesUseCase> { GetClassesUseCase { flowOf(persistentListOf()) } }
            single<GetStudentsUseCase> { GetStudentsUseCase { flowOf(persistentListOf()) } }
            single<GetClassUseCase> { GetClassUseCase { flowOf(null) } }
            single<RenameClassUseCase> { RenameClassUseCase { _, _ -> Some(Unit) } }
            single<CreateClassUseCase> { CreateClassUseCase { _, _ -> Some("new") } }
            single<DeleteClassUseCase> { DeleteClassUseCase { SchoolClass(it, "").right() } }
            single<SetClassArchivedUseCase> { SetClassArchivedUseCase { _, _ -> Some(Unit) } }
            single<AddClassMembersUseCase> { AddClassMembersUseCase { _, _, _ -> arrow.core.None } }
            single<UndoAddClassMembersUseCase> { UndoAddClassMembersUseCase { Some(Unit) } }
            single<RemoveClassMemberUseCase> { RemoveClassMemberUseCase { _, _ -> RemoveClassMemberError.NotMember.left() } }
            single<RestoreClassMemberUseCase> { RestoreClassMemberUseCase { Some(Unit) } }
            single<GetResultRoundingUseCase> { GetResultRoundingUseCase { flowOf(CalculationStrategies.defaultRounding) } }
            single<GetStudentDetailsUseCase> { GetStudentDetailsUseCase { flowOf(null) } }
            single<RenameStudentUseCase> { RenameStudentUseCase { _, _ -> Some(Unit) } }
            single<DeleteStudentUseCase> { DeleteStudentUseCase { _, _ -> DeleteStudentError.NotFound.left() } }
            single<RestoreStudentUseCase> { RestoreStudentUseCase { Some(Unit) } }
        }
        val koin = koinApplication { modules(classesFeatureModule, fakes) }.koin

        assertIs<ComposeClassesTexts>(koin.get<ClassesTexts>())
        koin.get<ClassCreator>()
        koin.get<ClassMemberActions>()
        koin.get<ClassLifecycleActions>()
        koin.get<StudentActions>()
        koin.get<NewClassWindowEntry>()
        koin.get<EditClassWindowEntry>()
        val list = koin.get<ClassesUIModel>()
        val first = koin.get<ClassUIModel>()
        val second = koin.get<ClassUIModel>()
        assertNotSame(first, second)
        val students = koin.get<AllStudentsUIModel>()
        listOf(list.scope, first.scope, second.scope, students.scope).forEach { it.cancel() }
    }
}

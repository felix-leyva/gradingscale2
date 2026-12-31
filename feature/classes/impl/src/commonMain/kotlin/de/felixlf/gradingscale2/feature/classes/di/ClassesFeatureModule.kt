package de.felixlf.gradingscale2.feature.classes.di

import de.felixlf.gradingscale2.entities.features.classes.common.ClassCreator
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassLifecycleActions
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassMemberActions
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIModel
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIModelImpl
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIModel
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIModelImpl
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIModel
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIModelImpl
import de.felixlf.gradingscale2.entities.features.classes.students.StudentActions
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentDetailsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameStudentUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.ClassScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.ClassesScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.EditClassWindowEntry
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.features.classes.components.ComposeClassesTexts
import de.felixlf.gradingscale2.features.classes.detail.ClassScreen
import de.felixlf.gradingscale2.features.classes.detail.ClassViewModel
import de.felixlf.gradingscale2.features.classes.detail.EditClassWindow
import de.felixlf.gradingscale2.features.classes.list.ClassesScreen
import de.felixlf.gradingscale2.features.classes.list.ClassesViewModel
import de.felixlf.gradingscale2.features.classes.newclass.NewClassWindow
import de.felixlf.gradingscale2.features.classes.students.AllStudentsScreen
import de.felixlf.gradingscale2.features.classes.students.AllStudentsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** The part Classes (#46): list + desktop panes, class route, All students route. */
val classesFeatureModule = module {
    single<ComposeClassesTexts>() bind ClassesTexts::class
    factory<ClassCreator>()
    factory<ClassMemberActions>()
    factory<ClassLifecycleActions>()
    factory<StudentActions>()
    factory { create(::provideClassesUIModel) } bind ClassesUIModel::class
    factory { create(::provideClassUIModel) } bind ClassUIModel::class
    factory { create(::provideAllStudentsUIModel) } bind AllStudentsUIModel::class
    viewModel<ClassesViewModel>()
    viewModel<ClassViewModel>()
    viewModel<AllStudentsViewModel>()
    single<ClassesScreenEntry> {
        ClassesScreenEntry { modifier, onOpenClass, onOpenAllStudents, onOpenEvaluation, exportWindow ->
            ClassesScreen(
                onOpenClass = onOpenClass,
                onOpenAllStudents = onOpenAllStudents,
                onOpenEvaluation = onOpenEvaluation,
                exportWindow = exportWindow,
                modifier = modifier,
            )
        }
    }
    single<ClassScreenEntry> {
        ClassScreenEntry { classId, modifier, onBack, onOpenClass, onOpenEvaluation, exportWindow ->
            ClassScreen(
                classId = classId,
                onBack = onBack,
                onOpenClass = onOpenClass,
                onOpenEvaluation = onOpenEvaluation,
                exportWindow = exportWindow,
                modifier = modifier,
            )
        }
    }
    single<AllStudentsScreenEntry> {
        AllStudentsScreenEntry { modifier, onBack -> AllStudentsScreen(onBack = onBack, modifier = modifier) }
    }
    single<NewClassWindowEntry> {
        NewClassWindowEntry { onCreated, onDismiss -> NewClassWindow(onCreated = onCreated, onDismiss = onDismiss) }
    }
    single<EditClassWindowEntry> {
        EditClassWindowEntry { classId, onDismiss -> EditClassWindow(classId = classId, onDismiss = onDismiss) }
    }
}

/** Rubric precedent: each UIModel owns a main-immediate scope that its ViewModel cancels. */
private fun uiModelScope(
    dispatcherProvider: DispatcherProvider,
): CoroutineScope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob())

private fun provideClassesUIModel(
    dispatcherProvider: DispatcherProvider,
    getClasses: GetClassesUseCase,
    getStudents: GetStudentsUseCase,
    classCreator: ClassCreator,
): ClassesUIModelImpl = ClassesUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getClasses = getClasses,
    getStudents = getStudents,
    classCreator = classCreator,
)

private fun provideClassUIModel(
    dispatcherProvider: DispatcherProvider,
    getClass: GetClassUseCase,
    getStudents: GetStudentsUseCase,
    getClasses: GetClassesUseCase,
    renameClass: RenameClassUseCase,
    memberActions: ClassMemberActions,
    lifecycleActions: ClassLifecycleActions,
    classCreator: ClassCreator,
): ClassUIModelImpl = ClassUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getClass = getClass,
    getStudents = getStudents,
    getClasses = getClasses,
    renameClass = renameClass,
    memberActions = memberActions,
    lifecycleActions = lifecycleActions,
    classCreator = classCreator,
)

private fun provideAllStudentsUIModel(
    dispatcherProvider: DispatcherProvider,
    getStudents: GetStudentsUseCase,
    getClasses: GetClassesUseCase,
    getStudentDetails: GetStudentDetailsUseCase,
    renameStudent: RenameStudentUseCase,
    studentActions: StudentActions,
    getResultRounding: GetResultRoundingUseCase,
): AllStudentsUIModelImpl = AllStudentsUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getStudents = getStudents,
    getClasses = getClasses,
    getStudentDetails = getStudentDetails,
    renameStudent = renameStudent,
    studentActions = studentActions,
    getResultRounding = getResultRounding,
)

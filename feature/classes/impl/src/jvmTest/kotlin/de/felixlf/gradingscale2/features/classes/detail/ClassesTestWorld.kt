package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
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
import de.felixlf.gradingscale2.entities.usecases.classes.RemovedClassMember
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.classes.di.classesFeatureModule
import de.felixlf.gradingscale2.uicomponents.uitext.resolveString
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/**
 * The real module of the feature on one in-memory table of classes and one of students (the data of
 * [ClassesTestFixtures]), so a change made in one window is seen in every other.
 */
internal class ClassesTestWorld {
    val classes = MutableStateFlow(ClassesTestFixtures.classes)
    val students = MutableStateFlow(ALL_STUDENTS)

    /** Set = a slow database: every rename of a class waits for it. */
    var renameClassGate: CompletableDeferred<Unit>? = null

    /** Ids of students whose deletion has to be confirmed, as they have grades in one evaluation. */
    var gradedStudentIds: Set<String> = emptySet()

    /** Every removal from a class fails, as with a full disk. */
    var failsToRemoveMembers = false

    private val snackbarHostState = SnackbarHostState()
    private val appScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }

    val koin = koinApplication().apply { koin.loadModules(listOf(classesFeatureModule, coreFakes(), classFakes(), studentFakes())) }

    fun reset() {
        classes.value = ClassesTestFixtures.classes
        students.value = ALL_STUDENTS
        snackbarHostState.currentSnackbarData?.dismiss()
    }

    fun addToClass(classId: String, added: List<Student>) {
        students.update { it + added }
        changeClass(classId) { schoolClass -> schoolClass.copy(studentIds = schoolClass.studentIds.addingAll(added.map { it.id })) }
    }

    fun close() {
        appScope.cancel()
        koin.close()
    }

    private fun coreFakes() = module {
        single { snackbarHostState }
        single { GetResultRoundingUseCase { flowOf(CalculationStrategies.defaultRounding) } }
        single<DispatcherProvider> {
            object : DispatcherProvider {
                override val main = Dispatchers.Main
                override val immediate = Dispatchers.Main.immediate
                override val io = Dispatchers.Main
            }
        }
        single {
            // As the app's: it lives longer than the window, and it suspends until the snackbar is gone.
            ShowTextSnackbarUseCase { message, onUndo ->
                appScope.launch {
                    val undo = if (onUndo == null) null else "Undo"
                    val result = snackbarHostState.showSnackbar(message.resolveString(), undo, duration = SnackbarDuration.Indefinite)
                    if (result == SnackbarResult.ActionPerformed) onUndo?.invoke()
                }
            }
        }
    }

    private fun classFakes() = module {
        single {
            GetClassUseCase { id ->
                combine(
                    classes,
                    students,
                ) { all, people -> all.firstOrNull { it.id == id }?.let { detailsOf(it, all, people) } }
            }
        }
        single {
            GetClassesUseCase {
                combine(classes, students) { all, people -> all.sortedBy { it.name }.map { summaryOf(it, people) }.toImmutableList() }
            }
        }
        single {
            RenameClassUseCase { id, name ->
                renameClassGate?.await()
                changeClass(id) { it.copy(name = name) }
            }
        }
        single {
            AddClassMembersUseCase { id, studentIds, _ ->
                changeClass(id) { it.copy(studentIds = it.studentIds.addingAll(studentIds)) }
                Some(AddedClassMembers(id, studentIds.toPersistentList(), persistentListOf()))
            }
        }
        single { UndoAddClassMembersUseCase { None } }
        single {
            RemoveClassMemberUseCase { id, studentId ->
                if (failsToRemoveMembers) {
                    RemoveClassMemberError.Failed.left()
                } else {
                    changeClass(id) { it.copy(studentIds = it.studentIds.removing(studentId)) }
                    RemovedClassMember(id, students.value.first { it.id == studentId }).right()
                }
            }
        }
        single {
            RestoreClassMemberUseCase { removed ->
                changeClass(removed.classId) { it.copy(studentIds = it.studentIds.adding(removed.student.id)) }
            }
        }
        single { CreateClassUseCase { _, _ -> None } }
        single { DeleteClassUseCase { error("not used") } }
        single { SetClassArchivedUseCase { _, _ -> None } }
    }

    private fun studentFakes() = module {
        single {
            GetStudentsUseCase {
                combine(classes, students) { all, people ->
                    people.sortedBy { it.name }.map { ClassesTestFixtures.withClasses(it, all) }.toImmutableList()
                }
            }
        }
        single {
            GetStudentDetailsUseCase { id ->
                combine(classes, students) { all, people ->
                    people.firstOrNull { it.id == id }?.let {
                        StudentDetails(it, ClassesTestFixtures.withClasses(it, all).classes, evaluations = persistentListOf())
                    }
                }
            }
        }
        single {
            RenameStudentUseCase { id, name ->
                students.update { all -> all.map { if (it.id == id) it.copy(name = name) else it } }
                Some(Unit)
            }
        }
        single {
            DeleteStudentUseCase { id, confirmedGradedEvaluations ->
                if (id in gradedStudentIds && confirmedGradedEvaluations == 0) {
                    DeleteStudentError.NeedsConfirmation(gradedEvaluationCount = 1).left()
                } else {
                    delete(id).right()
                }
            }
        }
        single {
            RestoreStudentUseCase { deleted ->
                students.update { it + deleted.student }
                deleted.classIds.forEach { id -> changeClass(id) { it.copy(studentIds = it.studentIds.adding(deleted.student.id)) } }
                Some(Unit)
            }
        }
    }

    private fun delete(studentId: String): DeletedStudent {
        val student = students.value.first { it.id == studentId }
        val classIds = classes.value.filter { studentId in it.studentIds }.map { it.id }
        students.update { it - student }
        classIds.forEach { id -> changeClass(id) { it.copy(studentIds = it.studentIds.removing(studentId)) } }
        return DeletedStudent(student, classIds.toImmutableList(), rosterEntries = persistentListOf(), grades = persistentListOf())
    }

    private fun changeClass(id: String, transform: (SchoolClass) -> SchoolClass): Option<Unit> {
        classes.update { all -> all.map { if (it.id == id) transform(it) else it } }
        return Some(Unit)
    }

    private fun membersOf(schoolClass: SchoolClass, people: List<Student>) =
        people.filter { it.id in schoolClass.studentIds }.sortedBy { it.name }

    private fun detailsOf(schoolClass: SchoolClass, all: List<SchoolClass>, people: List<Student>) = ClassDetails(
        schoolClass = schoolClass,
        members = membersOf(schoolClass, people).map { ClassesTestFixtures.withClasses(it, all) }.toImmutableList(),
        evaluations = persistentListOf(ClassesTestFixtures.oralExam),
    )

    private fun summaryOf(schoolClass: SchoolClass, people: List<Student>) =
        ClassSummary(schoolClass, membersOf(schoolClass, people).toImmutableList(), evaluationCount = 0)

    private companion object {
        val ALL_STUDENTS = ClassesTestFixtures.run { listOf(jonas, mia, sofia, lena) }
    }
}

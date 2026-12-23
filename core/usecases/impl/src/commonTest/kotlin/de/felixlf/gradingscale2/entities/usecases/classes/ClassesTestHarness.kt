package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.TestDispatcherProvider
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeClassRoster
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.FakeSchoolClassDao
import de.felixlf.gradingscale2.entities.repositories.FakeStudentDao
import de.felixlf.gradingscale2.entities.repositories.GatedSchoolClassDao
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepositoryImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricIdGenerator
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertEvaluationUseCaseImpl
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope

/**
 * Real repositories and use cases over the stateful fakes (zero mocks). The wrap parameters let a test swap one
 * repository for a delegate whose read never answers, to prove the ReadCap.
 */
internal class ClassesTestHarness(
    scope: TestScope,
    wrapEvaluations: (EvaluationRepository) -> EvaluationRepository = { it },
    wrapGrades: (CriterionGradeRepository) -> CriterionGradeRepository = { it },
    wrapStudents: (StudentRepository) -> StudentRepository = { it },
) {
    val state = FakeRubricStateHolder()
    val classDao = GatedSchoolClassDao(FakeSchoolClassDao(state))
    val gradeScales = FakeGradeScaleRepository().apply { addGradeScale(germanScale) }
    var generatedIds = 0
        private set
    private val idGenerator = RubricIdGenerator { "gen-${++generatedIds}" }

    val rubricRepository = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { scope.backgroundScope })
    val evaluationRepository = wrapEvaluations(EvaluationRepositoryImpl(FakeEvaluationDao(state)))
    val gradeRepository = wrapGrades(CriterionGradeRepositoryImpl(FakeCriterionGradeDao(state)))
    val studentRepository = wrapStudents(StudentRepositoryImpl(FakeStudentDao(state)))
    val classRepository = SchoolClassRepositoryImpl(classDao)
    val getResults = GetEvaluationResultsUseCaseImpl(evaluationRepository, rubricRepository, gradeScales, gradeRepository)
    val getProgress = progressUseCase(TestDispatcherProvider(StandardTestDispatcher(scope.testScheduler)))

    val getClasses = GetClassesUseCaseImpl(classRepository, studentRepository, evaluationRepository)
    val getClass = GetClassUseCaseImpl(classRepository, studentRepository, getProgress)
    val getStudents = GetStudentsUseCaseImpl(studentRepository, classRepository)
    val getStudentDetails =
        GetStudentDetailsUseCaseImpl(
            studentRepository,
            classRepository,
            evaluationRepository,
            rubricRepository,
            gradeRepository,
            getResults,
        )
    val createClass = CreateClassUseCaseImpl(classRepository, idGenerator)
    val renameClass = RenameClassUseCaseImpl(classRepository)
    val setArchived = SetClassArchivedUseCaseImpl(classRepository)
    val deleteClass = DeleteClassUseCaseImpl(classRepository, evaluationRepository)
    val restoreClass = RestoreClassUseCaseImpl(classRepository, studentRepository)
    val addMembers = AddClassMembersUseCaseImpl(classRepository, idGenerator)
    val undoAdd = UndoAddClassMembersUseCaseImpl(classRepository, studentRepository)
    val removeMember = RemoveClassMemberUseCaseImpl(classRepository, studentRepository)
    val restoreMember = RestoreClassMemberUseCaseImpl(classRepository, studentRepository)
    val renameStudent = RenameStudentUseCaseImpl(studentRepository)
    val deleteStudent = DeleteStudentUseCaseImpl(studentRepository, evaluationRepository, gradeRepository)
    val restoreStudent = RestoreStudentUseCaseImpl(studentRepository)
    val upsertEvaluation = UpsertEvaluationUseCaseImpl(evaluationRepository, idGenerator)
    val renameEvaluation = RenameEvaluationUseCaseImpl(evaluationRepository)

    fun progressUseCase(dispatcherProvider: DispatcherProvider) = GetEvaluationProgressUseCaseImpl(
        evaluationRepository,
        rubricRepository,
        gradeScales,
        gradeRepository,
        classRepository,
        dispatcherProvider,
    )

    fun schoolClass(id: String) = state.snapshot.value.classes.firstOrNull { it.id == id }

    fun memberIds(classId: String): List<String> = schoolClass(classId)?.studentIds.orEmpty()

    fun storedEvaluation(id: String): Evaluation {
        val snapshot = state.snapshot.value
        return FakeClassRoster.join(snapshot, snapshot.evaluations.single { it.id == id })
    }

    companion object {
        val germanScale = GradeScale(
            id = "de",
            gradeScaleName = "German grades 1–6",
            totalPoints = 100.0,
            grades = persistentListOf(
                Grade(namedGrade = "1", percentage = 0.92, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-1"),
                Grade(namedGrade = "2", percentage = 0.81, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-2"),
                Grade(namedGrade = "3", percentage = 0.67, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-3"),
                Grade(namedGrade = "4", percentage = 0.50, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-4"),
                Grade(namedGrade = "5", percentage = 0.30, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-5"),
                Grade(namedGrade = "6", percentage = 0.00, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-6"),
            ),
        )

        val oralRubric = Rubric(
            id = "r1",
            name = "Oral exam, year 9",
            gradeScaleId = "de",
            criteria = persistentListOf(Criterion("c1", "Speaking", 0.5), Criterion("c2", "Listening", 0.5)),
        )

        /** Its scale is not stored, so no result can be computed for its evaluations. */
        val noScaleRubric = Rubric("r2", "Essay", gradeScaleId = "missing-scale", criteria = persistentListOf(Criterion("c3", "Text", 1.0)))

        val anna = Student("anna", "Anna Becker")
        val jonas = Student("jonas", "Jonas Weber")
        val lena = Student("lena", "Lena Hoffmann")
        val mia = Student("mia", "Mia Schulz")
        val zoe = Student("zoe", "Zoe Neumann")

        fun schoolClass(id: String, name: String, vararg members: Student, archived: Boolean = false) =
            SchoolClass(id, name, archived = archived, studentIds = members.map { it.id }.toPersistentList())

        fun evaluation(id: String, classId: String, vararg roster: RosterStudent, rubricId: String = "r1") =
            Evaluation(id = id, rubricId = rubricId, name = "Evaluation $id", classId = classId, students = persistentListOf(*roster))

        fun grade(evaluationId: String, student: Student, criterionId: String = "c1") =
            CriterionGrade(evaluationId, student.id, criterionId, levelKey = "de-1", exactPercent = 0.95)
    }
}

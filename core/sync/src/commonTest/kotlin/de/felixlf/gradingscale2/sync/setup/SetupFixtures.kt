package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.StoredRubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentList

/** Short builders for the two sides of a first sign-in. Grade ids are `<scale>-<place>`, as for the shipped scales. */
internal object SetupFixtures {
    class GradeSpec(val name: String, val percentage: Double)

    fun g(name: String, percentage: Double) = GradeSpec(name, percentage)

    fun scale(
        id: String,
        vararg grades: GradeSpec,
        name: String = "Scale $id",
        total: Double = 10.0,
        sortKey: Long = 0,
        share: String? = null,
    ): List<SyncItem> = listOf<SyncItem>(SyncItem.GradeScale(id, name, total, sortKey, share)) +
        grades.mapIndexed { place, grade -> SyncItem.Grade("$id-${place + 1}", grade.name, grade.percentage, id, place.toLong()) }

    fun builtIn(id: String = BUILT_IN, sortKey: Long = 0): List<SyncItem> =
        scale(id, g("1", 0.9), g("2", 0.5), g("6", 0.0), name = "Shipped $id", sortKey = sortKey)

    val shipped: ImmutableList<GradeScale> = persistentListOf(shippedScale(BUILT_IN), shippedScale(OTHER_BUILT_IN))

    const val BUILT_IN = "builtin-1"
    const val OTHER_BUILT_IN = "builtin-2"

    private fun shippedScale(id: String): GradeScale {
        val grades = builtIn(id).filterIsInstance<SyncItem.Grade>()
            .map { Grade(it.name, it.percentage, id, "Shipped $id", it.id) }
            .toPersistentList()
        return GradeScale(id, "Shipped $id", 10.0, grades)
    }

    fun criterion(id: String, name: String = id.substringAfter('-'), weight: Double = 0.5) = Criterion(id, name, weight)

    fun rubric(
        id: String,
        scaleId: String,
        name: String = "Rubric $id",
        criteria: List<Criterion> = listOf(criterion("$id-content"), criterion("$id-style")),
        descriptors: List<Descriptor> = emptyList(),
        levels: List<CustomLevel>? = null,
        deletedScaleLevels: List<CustomLevel> = emptyList(),
        subject: String? = null,
        share: String? = null,
        isDraft: Boolean = false,
        sortKey: Long = 0,
    ) = SyncItem.Rubric(
        rubric = Rubric(
            id = id,
            name = name,
            subject = subject,
            gradeScaleId = scaleId,
            levelMode = levels?.let { LevelMode.Custom(it.toPersistentList()) } ?: LevelMode.OnePerGrade,
            criteria = criteria.toPersistentList(),
            descriptors = descriptors.toPersistentList(),
            isDraft = isDraft,
            deletedScaleLevels = deletedScaleLevels.toPersistentList(),
        ),
        sortKey = sortKey,
        sourceShareId = share,
    )

    fun text(rubricId: String, criterionId: String, levelKey: String, text: String = "Text $criterionId $levelKey") =
        Descriptor(rubricId, criterionId, levelKey, text)

    fun schoolClass(id: String, name: String = "Class $id") = SyncItem.SchoolClass(id, name, archived = false, sortKey = 0)

    fun student(id: String, name: String = "Pupil $id") = SyncItem.Student(id, name, sortKey = 0)

    fun member(classId: String, studentId: String, position: Int = 0) = SyncItem.ClassMember(classId, studentId, position)

    fun evaluation(id: String, rubricId: String, classId: String = "k", name: String = "Evaluation $id") =
        SyncItem.Evaluation(id, rubricId, name, classId, sortKey = 0)

    fun roster(evaluationId: String, studentId: String, leftClass: Boolean = false) =
        SyncItem.RosterRow(evaluationId, studentId, position = 0, leftClass = leftClass)

    fun cell(evaluationId: String, studentId: String, criterionId: String, levelKey: String, exact: Double? = null) =
        SyncItem.CriterionGrade(evaluationId, studentId, criterionId, levelKey, exact)

    /** This row in another place of its list. A cell has none. */
    fun SyncItem.at(place: Long): SyncItem = when (this) {
        is SyncItem.GradeScale -> copy(sortKey = place)
        is SyncItem.Grade -> copy(sortKey = place)
        is SyncItem.Rubric -> copy(sortKey = place)
        is SyncItem.SchoolClass -> copy(sortKey = place)
        is SyncItem.Student -> copy(sortKey = place)
        is SyncItem.ClassMember -> copy(position = place.toInt())
        is SyncItem.Evaluation -> copy(sortKey = place)
        is SyncItem.RosterRow -> copy(position = place.toInt())
        is SyncItem.CriterionGrade -> this
    }

    fun key(collection: SyncCollectionType, vararg ids: String) = RowKey(collection, ids.toList().toImmutableList())

    fun damaged(id: String, scaleId: String, vararg leaves: String) =
        StoredRubric(id, scaleId, leaves.toList().toImmutableSet())

    fun storedRubricOf(item: SyncItem.Rubric) =
        StoredRubric(item.rubric.id, item.rubric.gradeScaleId, item.rubric.leafCriterionIds)

    fun local(vararg parts: Any, damaged: List<StoredRubric> = emptyList()): LocalContent {
        val items = itemsOf(parts)
        val stored = items.filterIsInstance<SyncItem.Rubric>().map { storedRubricOf(it) } + damaged
        return LocalContent(items.toImmutableList(), stored.toImmutableList())
    }

    fun itemsOf(parts: Array<out Any>): List<SyncItem> = parts.flatMap { itemsIn(it) }

    private fun itemsIn(part: Any?): List<SyncItem> = when (part) {
        is SyncItem -> listOf(part)
        is List<*> -> part.flatMap { itemsIn(it) }
        else -> error("Not a row: $part")
    }

    /** New ids `new-1`, `new-2`, ... which no side has. */
    fun newIds(): () -> String {
        var last = 0
        return { "new-${++last}" }
    }
}

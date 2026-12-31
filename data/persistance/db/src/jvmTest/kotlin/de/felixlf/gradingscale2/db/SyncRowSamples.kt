package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * One teacher's rows as they come from the server, parents first. Ada (whose id has a `/`) and Ben are in class k1, Ada in k2 too.
 * Class k1 has e1 (rubric r1) and e2 (r2), k2 has e3 (r1).
 * Every roster fits its class, or each pull would repair it. Rubric r1 has its own levels, r2 needs the grades of scale g1.
 */
internal object SyncRowSamples {
    const val ADA = "m4/ada~1"

    val rubric1 = Rubric(
        id = "r1",
        name = "Essay",
        subject = "Spanish",
        gradeScaleId = "g1",
        levelMode = LevelMode.Custom(persistentListOf(CustomLevel("l1", "Good", 0.5), CustomLevel("l2", "Basic", 0.0))),
        criteria = persistentListOf(
            Criterion("c1", "Content", 0.6, persistentListOf(Criterion("c1a", "Facts", 0.5), Criterion("c1b", "Order", 0.5))),
            Criterion("c2", "Style", 0.4),
        ),
        descriptors = persistentListOf(Descriptor("r1", "c1a", "l1", "All facts"), Descriptor("r1", "c2", "l2", "Plain")),
    )
    val rubric2 = Rubric(
        id = "r2",
        name = "Talk",
        gradeScaleId = "g1",
        levelMode = LevelMode.OnePerGrade,
        criteria = persistentListOf(Criterion("d1", "Voice", 1.0)),
        descriptors = persistentListOf(Descriptor("r2", "d1", "g1a", "Clear")),
    )

    val scale = SyncItem.GradeScale("g1", "Scale", 12.5, sortKey = 7, sourceShareId = "share-1")
    val grade = SyncItem.Grade("g1a", "1+", 0.8099999999999999, scaleId = "g1", sortKey = 8)
    val rubric = SyncItem.Rubric(rubric1, sortKey = 5, sourceShareId = "share-2")

    /** Not in [all]: no evaluation has it, so its tombstone takes it away. */
    val unusedRubric = SyncItem.Rubric(
        rubric1.copy(
            id = "r9",
            name = "Debate",
            criteria = persistentListOf(Criterion("n1", "New", 1.0)),
            descriptors = persistentListOf(),
        ),
        sortKey = 60,
    )

    /** Not in [all] either: a rubric with everything that can get lost on the way back. */
    val debate = SyncItem.Rubric(
        rubric1.copy(
            id = "r9",
            name = "Debate",
            levelMode = LevelMode.Custom(persistentListOf(CustomLevel("m1", "Strong", 0.6), CustomLevel("m2", "Weak", 0.0))),
            criteria = persistentListOf(
                Criterion("n1", "Content", 0.7, persistentListOf(Criterion("n1a", "Facts", 0.4), Criterion("n1b", "Logic", 0.6))),
                Criterion("n2", "Voice", 0.3),
            ),
            descriptors = persistentListOf(Descriptor("r9", "n1a", "m1", "Many"), Descriptor("r9", "n2", "m2", "Low")),
        ),
        sortKey = 60,
    )
    val schoolClass = SyncItem.SchoolClass("k1", "9b", archived = false, sortKey = 9)
    val student = SyncItem.Student(ADA, "Ada", sortKey = 10)
    val member = SyncItem.ClassMember("k1", ADA, position = 3)
    val evaluation = SyncItem.Evaluation("e1", "r1", "Exam", "k1", sortKey = 11)
    val rosterRow = SyncItem.RosterRow("e1", ADA, position = 4, leftClass = false)
    val ungradedRosterRow = SyncItem.RosterRow("e2", "ben", position = 1, leftClass = false)

    /** Ben left class k2, and his grade was cleared: on this roster he is neither added nor removed by a repair. */
    val leaversRow = SyncItem.RosterRow("e3", "ben", position = 1, leftClass = true)
    val criterionGrade = SyncItem.CriterionGrade("e1", ADA, "c1a", "l1", exactPercent = 0.75)

    val all: List<SyncItem> = listOf(
        SyncItem.GradeScale("g0", "Other", 15.0, sortKey = 1),
        scale,
        SyncItem.Grade("g0a", "A", 0.5, scaleId = "g0", sortKey = 1),
        grade,
        SyncItem.Grade("g1b", "2", 0.4, scaleId = "g1", sortKey = 9),
        SyncItem.Rubric(rubric2, sortKey = 1),
        rubric,
        SyncItem.SchoolClass("k0", "Club", archived = false, sortKey = 1),
        schoolClass,
        SyncItem.SchoolClass("k2", "9c", archived = true, sortKey = 12),
        SyncItem.Student("ben", "Ben", sortKey = 1),
        student,
        SyncItem.ClassMember("k0", "ben", position = 0),
        SyncItem.ClassMember("k1", "ben", position = 2),
        member,
        SyncItem.ClassMember("k2", ADA, position = 0),
        SyncItem.Evaluation("e2", "r2", "Talk", "k1", sortKey = 1),
        evaluation,
        SyncItem.Evaluation("e3", "r1", "Term 2", "k2", sortKey = 13),
        SyncItem.RosterRow("e1", "ben", position = 1, leftClass = false),
        rosterRow,
        SyncItem.RosterRow("e2", ADA, position = 0, leftClass = false),
        ungradedRosterRow,
        SyncItem.RosterRow("e3", ADA, position = 0, leftClass = false),
        leaversRow,
        SyncItem.CriterionGrade("e1", "ben", "c1a", "l2", exactPercent = 0.1),
        SyncItem.CriterionGrade("e1", ADA, "c2", "l2"),
        criterionGrade,
        SyncItem.CriterionGrade("e2", ADA, "d1", "g1a"),
        SyncItem.CriterionGrade("e3", ADA, "c1b", "l1", exactPercent = 0.9),
    )

    fun key(collection: SyncCollectionType, vararg ids: String) = RowKey(collection, ids.toList().toImmutableList())

    /** As the engine does it: capture off, and back in the same transaction. */
    suspend fun SyncWorld.takeOver(items: List<SyncItem> = all) = inStore {
        state.setCapture(false)
        items.forEach { check(rowWriter.write(it)) { "${it.key} was not written" } }
        state.setCapture(true)
    }
}

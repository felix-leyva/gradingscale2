package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/**
 * What the teacher did in one run, kept beside the databases: the only witness when all devices agree on something wrong. The
 * check asks it why something is gone.
 */
internal class TeacherLedger {
    val steps = mutableListOf<String>()

    /** Everything that was ever stored through a change of the teacher. */
    val known = mutableSetOf<RowKey>()

    /** Deleted by a teacher somewhere. For good, also if it was brought back: a tombstone can still be on its way (known limit). */
    val deleted = mutableSetOf<RowKey>()

    /** Cells that a rubric change took, on any device. For good too. */
    val takenByRubric = mutableSetOf<RowKey>()

    /** Cells that sync set aside on any device. For good too. It explains nothing: see [LossCheck]. */
    val setAside = mutableSetOf<RowKey>()

    /** Cells of a restored pupil: there an old value is right. */
    val restored = mutableSetOf<RowKey>()

    /** Values that the teacher had before them when choosing another one. */
    val superseded = mutableMapOf<RowKey, MutableSet<String>>()

    /** Every rubric that an evaluation had on any device. */
    val rubricsOf = mutableMapOf<String, MutableSet<String>>()

    val rubrics = RubricHistory()

    /** Also of rubrics that came back and were deleted again. */
    val rubricDeletions = mutableListOf<RubricDeletion>()
    private val evaluationsDeletedOn = mutableMapOf<String, MutableSet<String>>()

    /**
     * Whether a device was taken for an old copy although it is none (#117). What was deleted there before is then deleted
     * everywhere, also under an evaluation: that is how an old copy is meant to end.
     */
    var hasFalseOldCopy = false
        private set

    /** By the id of the grade. */
    val scaleOfGrade = mutableMapOf<String, String>()

    /** Cleared cells and pupils taken out of a class, with the devices. Ends when the same device enters it again. */
    private val takenOut = mutableMapOf<RowKey, MutableSet<String>>()

    fun isTakenOut(key: RowKey): Boolean = takenOut[key].orEmpty().isNotEmpty()

    /** One change on [device], and what it did to the tables. */
    fun record(device: String, before: StoredTables, after: StoredTables, reason: LossReason) {
        known += before.keys + after.keys
        scaleOfGrade += after.scaleOfGrade
        // Not only in look(): the next round can take a new evaluation away again, if its rubric is deleted elsewhere.
        after.rubricOfEvaluation.forEach { (id, rubricId) -> noteRubric(id, rubricId) }
        val gone = before.keys - after.keys
        deleted += gone.filter { it.collection in ownThings }
        rubrics.record(device, before, after)
        noteDeletions(device, before, gone)
        when (reason) {
            LossReason.NONE -> Unit
            LossReason.GRADE_CLEARED -> gone.of(SyncCollectionType.CriterionGrades).forEach { cell ->
                takeOut(cell, device)
                supersede(cell, before)
            }
            LossReason.RUBRIC_CHANGED -> takenByRubric += gone.of(SyncCollectionType.CriterionGrades)
            LossReason.PUPIL_TAKEN_OUT -> gone.of(SyncCollectionType.ClassMembers).forEach { takeOut(it, device) }
        }
        val written = after.gradeValues.filter { (cell, value) -> before.gradeValues[cell] != value }.keys
        written.forEach { supersede(it, before) }
        val entered = written + (after.keys - before.keys).of(SyncCollectionType.ClassMembers)
        entered.forEach { takenOut[it]?.remove(device) }
    }

    /** Call it before [world] is taken for an old copy. */
    suspend fun noteFalseOldCopy(world: SyncWorld) {
        hasFalseOldCopy = true
        rubrics.noteOldCopy(world)
    }

    private fun noteDeletions(device: String, before: StoredTables, gone: Set<RowKey>) {
        val evaluationsDeletedHere = evaluationsDeletedOn.getOrPut(device) { mutableSetOf() }
        evaluationsDeletedHere += gone.of(SyncCollectionType.Evaluations).map { it.components.single() }
        rubricDeletions += gone.of(SyncCollectionType.Rubrics)
            .map { RubricDeletion(it.components.single(), before.rubricOfEvaluation.keys + evaluationsDeletedHere) }
    }

    /** What sync did to a device since the last look. */
    suspend fun look(world: SyncWorld) {
        rubrics.look(world)
        world.inStore { setAsideGrades.all() }.forEach { setAside += it.grade.key }
        world.driver.rows("SELECT id, rubric_id FROM evaluation").forEach { noteRubric(it["id"]!!, it["rubric_id"]!!) }
    }

    private fun noteRubric(evaluationId: String, rubricId: String) {
        rubricsOf.getOrPut(evaluationId) { mutableSetOf() } += rubricId
    }

    private fun Set<RowKey>.of(collection: SyncCollectionType): List<RowKey> = filter { it.collection == collection }

    private fun takeOut(key: RowKey, device: String) {
        takenOut.getOrPut(key) { mutableSetOf() } += device
    }

    private fun supersede(cell: RowKey, before: StoredTables) {
        before.gradeValues[cell]?.let { superseded.getOrPut(cell) { mutableSetOf() } += it }
    }

    companion object {
        /** What a teacher deletes by itself, and not along with something. */
        val ownThings = setOf(
            SyncCollectionType.GradeScales,
            SyncCollectionType.Rubrics,
            SyncCollectionType.Classes,
            SyncCollectionType.Students,
            SyncCollectionType.Evaluations,
        )
    }
}

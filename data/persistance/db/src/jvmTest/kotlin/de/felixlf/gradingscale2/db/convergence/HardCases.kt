package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.CaptureWorld
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncedTable
import de.felixlf.gradingscale2.db.convergence.RubricEdits.editRubric
import de.felixlf.gradingscale2.db.convergence.ScaleActions.deleteScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.RubricScaleRule
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * The conflicts named in #118, those of a deleted rubric (#407), of a rubric that changes its scale (#426) and of an
 * evaluation that changes its rubric (#427), on [StartData].
 */
internal object HardCases {
    private val weightsOfDevice = mapOf("d1" to listOf(0.7, 0.3), "d2" to listOf(0.2, 0.8))

    val weightsEditedTwice = HardCase(
        name = "the weights of one rubric are edited on two devices",
        edits = { first, second -> listOf(first, second).forEach { it.setWeights(weightsOfDevice.getValue(it.world.deviceId)) } },
        wrongAt = { end ->
            val weights = end.tables().of(SyncedTable.CRITERION).filter { it["id"] in setOf("c1", "c2") }
                .sortedBy { it["id"] }.map { it["weight"]!!.toDouble() }
            "weights $weights".takeIf { weights != weightsOfDevice[end.later] }
        },
    )

    val classDeletedWhileUsed = HardCase(
        name = "a class is deleted while an evaluation is made for it",
        edits = { first, second ->
            first.save { daos.classDao.deleteClass("k0") }
            second.save { daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r1", "New", "k0")) }
        },
        wrongAt = { end -> end.missing(member("k0", "cem"), member("k0", "dana"), onRoster("e9", "cem"), onRoster("e9", "dana")) },
    )

    val criterionSplitWhileGraded = HardCase(
        name = "a criterion is split while it is graded",
        edits = { first, second ->
            first.editRubric("r1") { rubric ->
                val halves = persistentListOf(Criterion("c2a", "Words", 0.5), Criterion("c2b", "Grammar", 0.5))
                rubric.copy(criteria = rubric.criteria.map { if (it.id == "c2") it.copy(subCriteria = halves) else it }.toPersistentList())
            }
            second.grade("e1", "cem", "c2", "l1")
            // A grade that both already had. The random runs accept any loss of a cell that a split took, so only this
            // script sees the newer value of the other device being dropped without a word.
            second.grade("e1", "ana", "c2", "l2")
        },
        wrongAt = { end -> listOf("cem", "ana").firstNotNullOfOrNull { pupil -> end.notSetAside(graded("e1", pupil, "c2")) } },
    )

    val scaleDeletedWhileGraded = HardCase(
        name = "a scale is deleted while a rubric on it is graded",
        prepare = {
            save { daos.rubricDao.upsertRubric(rubricOnScale) }
            save { daos.evaluationDao.upsertEvaluation(Evaluation("e9", rubricOnScale.id, "New", "k1")) }
        },
        edits = { first, second ->
            first.deleteScale("scale-a")
            second.grade("e9", "cem", "n1", "a2")
        },
        wrongAt = { end ->
            end.missing(graded("e9", "cem", "n1")) ?: end.wrongLevels(setOf("a1", "a2", "a3"))
        },
    )

    val pupilAddedWhileUsed = HardCase(
        name = "a pupil is added while an evaluation is made for the class",
        edits = { first, second ->
            first.save { daos.classDao.addMembers("k1", listOf("gil"), listOf(Student("gil", "Gil"))) }
            second.save { daos.evaluationDao.upsertEvaluation(Evaluation("e9", "r1", "New", "k1")) }
        },
        wrongAt = { end -> end.missing(member("k1", "gil"), onRoster("e9", "gil"), onRoster("e1", "gil"), onRoster("e9", "ana")) },
    )

    val rubricDeletedWhileUsed = HardCase(
        name = "a rubric is deleted while an evaluation is made with it and graded",
        prepare = { save { daos.rubricDao.upsertRubric(rubricOnScale.copy(levelMode = ownLevels, descriptors = textsOnOwnLevels)) } },
        edits = { first, second ->
            first.deleteRubric()
            second.makeExam(level = "o1", "n1")
        },
        wrongAt = { end -> end.wrongWithExam(levels = setOf("o1", "o2"), "n1") },
    )

    val rubricAndScaleDeletedWhileUsed = HardCase(
        name = "a rubric and its scale are deleted while an evaluation is made with it and graded",
        prepare = { save { daos.rubricDao.upsertRubric(rubricOnScale) } },
        edits = { first, second ->
            first.deleteRubric()
            first.deleteScale("scale-a")
            second.makeExam(level = "a2", "n1")
        },
        wrongAt = { end -> end.wrongWithExam(levels = setOf("a1", "a2", "a3"), "n1") },
    )

    /** Neither the pull of the deleting device nor the rules of the server see the evaluation. */
    val rubricDeletedInARace = HardCase(
        name = "a rubric is deleted while its evaluation is on the way, and the third device has an older version of it",
        prepare = { save { daos.rubricDao.upsertRubric(rubricOnScale.copy(levelMode = ownLevels, descriptors = textsOnOwnLevels)) } },
        unknownToThird = {
            editRubric(rubricOnScale.id) { rubric ->
                val halves = persistentListOf(Criterion("n1", "New", 0.5), Criterion("n2", "Newer", 0.5))
                val texts = textsOnOwnLevels + Descriptor(rubricOnScale.id, "n2", "o2", "Newer text")
                rubric.copy(criteria = halves, descriptors = texts.toPersistentList())
            }
        },
        isRace = true,
        edits = { first, second ->
            first.deleteRubric()
            second.makeExam(level = "o1", "n1", "n2")
        },
        wrongAt = { end -> end.wrongWithExam(levels = setOf("o1", "o2"), "n1", "n2") },
    )

    /** The device that merges has the text of the old levels and no longer the scale that wins. */
    val scaleDeletedWhileARubricMovesToIt = HardCase(
        name = "a scale is deleted while a rubric moves to it and is split",
        prepare = { save { daos.rubricDao.upsertRubric(rubricOnScale.copy(descriptors = textOnA1)) } },
        edits = { first, second ->
            first.moveToScaleB()
            second.splitWithTextOnA1()
            second.deleteScale("scale-b")
        },
        wrongAt = { end -> end.wrongLevels(setOf("b1")) ?: end.textOnOldLevels() },
    )

    /** The device that merges has the scale that wins, and no longer the one whose levels the text is on. */
    val rubricLeavesADeletedScale = HardCase(
        name = "a rubric leaves a deleted scale while it is split",
        prepare = { save { daos.rubricDao.upsertRubric(rubricOnScale.copy(descriptors = textOnA1)) } },
        edits = { first, second ->
            first.deleteScale("scale-a")
            first.moveToScaleB()
            second.splitWithTextOnA1()
        },
        wrongAt = { end -> end.wrongLevels(emptySet()) ?: end.textOnOldLevels() ?: end.scaleTakenForAnother() },
    )

    /** The old rubric goes with the change, so nobody would find the grade on it later. */
    val rubricChangedWhileGraded = HardCase(
        name = "an evaluation gets another rubric while it is graded",
        edits = { first, second ->
            first.save(LossReason.RUBRIC_CHANGED) { daos.evaluationDao.upsertEvaluation(Evaluation("e1", "r2", "Moved", "k1")) }
            first.save { daos.evaluationDao.deleteEvaluation("e2") }
            first.save { daos.rubricDao.deleteRubric("r1").getOrNone() }
            second.grade("e1", "cem", "c2", "l1")
        },
        wrongAt = { end -> end.notSetAside(graded("e1", "cem", "c2")) },
    )

    /** The place in the list names the account: add at the end. */
    val all = listOf(
        weightsEditedTwice,
        classDeletedWhileUsed,
        criterionSplitWhileGraded,
        scaleDeletedWhileGraded,
        pupilAddedWhileUsed,
        rubricDeletedWhileUsed,
        rubricAndScaleDeletedWhileUsed,
        rubricDeletedInARace,
        scaleDeletedWhileARubricMovesToIt,
        rubricLeavesADeletedScale,
        rubricChangedWhileGraded,
    )

    val rubricOnScale = CaptureWorld.rubric2.copy(
        id = "r9",
        gradeScaleId = "scale-a",
        levelMode = LevelMode.OnePerGrade,
        criteria = persistentListOf(Criterion("n1", "New", 1.0)),
        descriptors = persistentListOf(),
    )

    private val ownLevels = LevelMode.Custom(persistentListOf(CustomLevel("o1", "Good", 0.5), CustomLevel("o2", "Basic", 0.0)))

    private val textsOnOwnLevels = persistentListOf(Descriptor(rubricOnScale.id, "n1", "o1", "Text"))

    val textOnA1 = persistentListOf(Descriptor(rubricOnScale.id, "n1", "a1", "Text"))

    /** As the editor does it: the text goes along, and a copy of the old levels goes away. */
    suspend fun TeacherAtDevice.moveToScaleB() = editRubric(rubricOnScale.id) { rubric ->
        val moved = rubric.descriptors.map { it.copy(levelKey = "b1") }.toPersistentList()
        rubric.copy(gradeScaleId = "scale-b", deletedScaleLevels = persistentListOf(), descriptors = moved)
    }

    suspend fun TeacherAtDevice.splitWithTextOnA1() = editRubric(rubricOnScale.id) { rubric ->
        val halves = persistentListOf(Criterion("n1a", "Words", 0.5), Criterion("n1b", "Grammar", 0.5))
        rubric.copy(
            criteria = rubric.criteria.map { it.copy(subCriteria = halves) }.toPersistentList(),
            descriptors = persistentListOf(Descriptor(rubric.id, "n1a", "a1", "Newer text")),
        )
    }

    private suspend fun HardCaseEnd.wrongLevels(expected: Set<String>): String? =
        copiedLevels().let { stored -> "levels $stored".takeIf { stored != expected } }

    private suspend fun HardCaseEnd.copiedLevels(): Set<String?> =
        tables().of(SyncedTable.CUSTOM_LEVEL).filter { it["rubric_id"] == rubricOnScale.id }.map { it["id"] }.toSet()

    private suspend fun HardCaseEnd.textOnOldLevels(): String? =
        tables().rubrics.getValue(rubricOnScale.id).pieces.texts.filter { it.levelKey == "a1" }
            .takeIf { it.isNotEmpty() }?.let { "texts $it" }

    private suspend fun HardCaseEnd.scaleTakenForAnother(): String? = world.inStore {
        val row = localRows.read(key(SyncCollectionType.Rubrics, rubricOnScale.id)) as LocalRow.Present
        val scale = localRows.gradeScale("scale-b").getOrNull()
        "scale-b is taken for another scale".takeUnless {
            scale != null && RubricScaleRule.belongsTo((row.item as SyncItem.Rubric).rubric, scale)
        }
    }

    private suspend fun TeacherAtDevice.deleteRubric() = save { daos.rubricDao.deleteRubric(rubricOnScale.id).getOrNone() }

    private suspend fun TeacherAtDevice.makeExam(level: String, vararg criteria: String) {
        save { daos.evaluationDao.upsertEvaluation(Evaluation("e9", rubricOnScale.id, "New", "k1")) }
        criteria.forEach { grade("e9", "cem", it, level) }
    }

    /** The rest of the rubric is compared by [Check.RETURNED_WHOLE]. */
    private suspend fun HardCaseEnd.wrongWithExam(levels: Set<String>, vararg criteria: String): String? =
        missing(onRoster("e9", "cem"), *criteria.map { graded("e9", "cem", it) }.toTypedArray())
            ?: wrongLevels(levels)
            ?: "set aside ${ledger.setAside}".takeIf { ledger.setAside.isNotEmpty() }

    private suspend fun TeacherAtDevice.setWeights(weights: List<Double>) = editRubric("r1") { rubric ->
        rubric.copy(criteria = rubric.criteria.zip(weights) { criterion, weight -> criterion.copy(weight = weight) }.toPersistentList())
    }

    private suspend fun TeacherAtDevice.grade(evaluation: String, pupil: String, criterion: String, level: String) =
        save { daos.gradeDao.upsertCriterionGrade(CriterionGrade(evaluation, pupil, criterion, level, choices.newPercent())) }

    private suspend fun HardCaseEnd.notSetAside(cell: RowKey): String? =
        "$cell still graded".takeIf { cell in tables().keys } ?: "$cell not set aside".takeIf { cell !in ledger.setAside }

    private suspend fun HardCaseEnd.missing(vararg keys: RowKey): String? =
        (keys.toSet() - tables().keys).takeIf { it.isNotEmpty() }?.let { "missing $it" }

    private fun member(schoolClass: String, pupil: String) = key(SyncCollectionType.ClassMembers, schoolClass, pupil)

    private fun onRoster(evaluation: String, pupil: String) = key(SyncCollectionType.RosterRows, evaluation, pupil)

    private fun graded(evaluation: String, pupil: String, criterion: String) =
        key(SyncCollectionType.CriterionGrades, evaluation, pupil, criterion)
}

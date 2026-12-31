package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.ServerAccount
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.NoticeBody
import de.felixlf.gradingscale2.entities.sync.store.NoticeBodyJson

/** Which pieces of the rubrics there were on the server, and who took one away. Everything holds for good. */
internal class RubricHistory {
    private val onServer = mutableMapOf<String, RubricPieces>()
    private val readBodies = mutableSetOf<String>()
    private val removed = mutableMapOf<String, RubricPieces>()
    private val devicesThatChanged = mutableMapOf<ChangedPart, MutableSet<String>>()
    private val overruled = mutableSetOf<ChangedPart>()

    private data class ChangedPart(val rubricId: String, val part: RubricPart)

    /** One change of a teacher on [device]. A rubric that is deleted as a whole loses no piece. */
    fun record(device: String, before: StoredTables, after: StoredTables) = before.rubrics.forEach { (id, old) ->
        val new = after.rubrics[id] ?: return@forEach
        removed[id] = removed[id].orNone() + (old.pieces - new.pieces)
        old.parts.filter { (part, content) -> new.parts[part] != content }.keys
            .forEach { devicesThatChanged.getOrPut(ChangedPart(id, it)) { mutableSetOf() } += device }
    }

    /**
     * The data of [world] is about to count as an old copy (#117), and what an old copy has not sent counts for nothing, by
     * design: the server's version of a rubric then takes the pieces away that only this device has.
     */
    suspend fun noteOldCopy(world: SyncWorld) = StoredTables.of(world).rubrics.forEach { (id, rubric) ->
        removed[id] = removed[id].orNone() + (rubric.pieces - onServer[id].orNone())
    }

    /** What the server had, as [world] knows it, and what merges there have dropped. */
    suspend fun look(world: SyncWorld) {
        world.driver.rows("SELECT k1, body FROM sync_row WHERE collection = 'rubrics' AND body IS NOT NULL")
            .filter { readBodies.add(it["body"]!!) }
            .forEach { row ->
                val id = row["k1"]!!
                onServer[id] = onServer[id].orNone() + piecesOf(key(SyncCollectionType.Rubrics, id), row["body"]!!)
            }
        world.driver.rows("SELECT subject, body FROM sync_notice WHERE kind = 'RUBRIC_COMBINED'").forEach { row ->
            val notice = NoticeBodyJson.read(row["body"]!!) as NoticeBody.RubricCombined
            overruled += notice.overruled.map { ChangedPart(rubricIdOf(row["subject"]!!), it) }
        }
    }

    fun isLeafRemoved(rubricId: String, criterionId: String): Boolean = criterionId in removed[rubricId].orNone().leaves

    /**
     * Whether a merge dropped [part] of one device for that of another. Teachers must have changed it on two: a merge that does
     * not know the common version calls every difference overruled, and a lost version would explain itself.
     */
    fun isOverruled(rubricId: String, part: RubricPart): Boolean =
        ChangedPart(rubricId, part).let { it in overruled && devicesThatChanged[it].orEmpty().size > 1 }

    /** The pieces that the server once had and that [end] lacks without a reason. */
    fun lostPieces(rubricId: String, end: StoredTables): RubricPieces {
        val now = end.rubrics.getValue(rubricId).pieces
        val taken = removed[rubricId].orNone()
        val missing = onServer[rubricId].orNone() - now - taken
        val levelKeys = end.levelKeysOf(rubricId)
        val namedLevelKeys = levelKeys + end.rubrics.getValue(rubricId).storedLevels
        val isCriteriaOverruled = isOverruled(rubricId, RubricPart.Criteria)
        val isLevelsOverruled = isOverruled(rubricId, RubricPart.Levels)
        fun isExplained(text: TextPlace) = text.criterionId in taken.leaves || text.levelKey in taken.levels ||
            isOnLeftLevel(rubricId, text, namedLevelKeys) ||
            isOverruled(rubricId, RubricPart.Descriptors) ||
            (isCriteriaOverruled && text.criterionId !in now.leaves) || (isLevelsOverruled && text.levelKey !in levelKeys)
        return RubricPieces(
            criteria = missing.criteria.takeUnless { isCriteriaOverruled }.orEmpty(),
            levels = missing.levels.takeUnless { isLevelsOverruled }.orEmpty(),
            texts = missing.texts.filterNot(::isExplained).toSet(),
        )
    }

    /**
     * A teacher gave the rubric other levels, and [text] was written meanwhile on one of the old ones: no notice tells that. A text
     * on a level that the rubric still has, also in the copy of a deleted scale, has no such reason.
     */
    private fun isOnLeftLevel(rubricId: String, text: TextPlace, namedLevelKeys: Set<String>): Boolean =
        devicesThatChanged[ChangedPart(rubricId, RubricPart.Levels)].orEmpty().isNotEmpty() && text.levelKey !in namedLevelKeys

    private fun piecesOf(rubricKey: RowKey, body: String): RubricPieces =
        (SyncBase.read(rubricKey, body).getOrNull() as? SyncItem.Rubric)?.let { RubricPieces.of(it.rubric) }.orNone()

    private fun rubricIdOf(subject: String): String =
        (onServer.keys + removed.keys).first { ServerAccount.encoded(key(SyncCollectionType.Rubrics, it)) == subject }

    private fun RubricPieces?.orNone() = this ?: RubricPieces()
}

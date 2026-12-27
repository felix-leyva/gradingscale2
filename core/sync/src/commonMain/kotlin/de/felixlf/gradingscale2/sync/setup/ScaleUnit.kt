package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentList

/** A scale with its grades, in the order of creation. */
internal class ScaleUnit(val scale: SyncItem.GradeScale, val grades: ImmutableList<SyncItem.Grade>) {
    val id: String = scale.id

    val items: ImmutableList<SyncItem> = (listOf<SyncItem>(scale) + grades).toImmutableList()

    val keys: ImmutableList<RowKey> = items.map { it.key }.toImmutableList()

    /** [ignoring]: grades which the other side has but this app cannot read. They say nothing about a difference. */
    fun content(ignoring: Set<RowKey> = emptySet()): ScaleContent = ScaleContent(
        name = scale.name,
        totalPoints = scale.totalPoints,
        sourceShareId = scale.sourceShareId,
        grades = grades.filterNot { it.key in ignoring }.map { GradeContent(it.id, it.name, it.percentage) }.toImmutableSet(),
    )

    /** Null for stored values that no model takes. */
    fun model(): GradeScale? {
        val isUsable = scale.totalPoints.isFinite() && scale.totalPoints > 0.0 && grades.all { it.percentage in 0.0..1.0 }
        if (!isUsable) return null
        val models = grades.map { Grade(it.name, it.percentage, id, scale.name, it.id) }.toPersistentList()
        return GradeScale(id, scale.name, scale.totalPoints, models)
    }

    companion object {
        /** The scales among [rows]. A grade whose scale is not among them belongs to no unit. */
        fun of(rows: List<SyncItem>): ImmutableList<ScaleUnit> {
            val grades = rows.filterIsInstance<SyncItem.Grade>()
                .sortedWith(compareBy({ it.sortKey }, { it.id }))
                .groupBy { it.scaleId }
            return rows.filterIsInstance<SyncItem.GradeScale>()
                .sortedWith(compareBy({ it.sortKey }, { it.id }))
                .map { ScaleUnit(it, grades[it.id].orEmpty().toImmutableList()) }
                .toImmutableList()
        }
    }
}

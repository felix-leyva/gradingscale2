package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncItem

internal data class GradeContent(val id: String, val name: String, val percentage: Double) {
    companion object {
        fun of(grade: SyncItem.Grade) = GradeContent(grade.id, grade.name, grade.percentage)
    }
}

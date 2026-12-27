package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.sync.SyncItem

/** One row of each collection, and other content for it. */
internal object SyncRowVariants {
    /** Parents first. All of them can be deleted: nothing needs scale g0, and class k0 has no evaluation. */
    val deletable: List<SyncItem> = with(SyncRowSamples) {
        listOf(
            all.first { it is SyncItem.GradeScale && it.id == "g0" },
            all.first { it is SyncItem.Grade && it.id == "g1b" },
            rubric,
            all.first { it is SyncItem.SchoolClass && it.id == "k0" },
            student,
            member,
            evaluation,
            rosterRow,
            criterionGrade,
        )
    }

    /** Each [version] differs from the others and from the sample. */
    fun version(item: SyncItem, version: Int): SyncItem = when (item) {
        is SyncItem.GradeScale -> item.copy(name = "Version $version")
        is SyncItem.Grade -> item.copy(name = "Version $version")
        is SyncItem.Rubric -> item.copy(rubric = item.rubric.copy(name = "Version $version"))
        is SyncItem.SchoolClass -> item.copy(name = "Version $version")
        is SyncItem.Student -> item.copy(name = "Version $version")
        is SyncItem.ClassMember -> item.copy(position = 100 + version)
        is SyncItem.Evaluation -> item.copy(name = "Version $version")
        is SyncItem.RosterRow -> item.copy(position = 100 + version)
        is SyncItem.CriterionGrade -> item.copy(exactPercent = version / 100.0)
    }
}

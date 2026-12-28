package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup

/** The part of the progress screen under which the rows of this collection count. */
internal val SyncCollectionType.group: SyncGroup
    get() = when (this) {
        SyncCollectionType.GradeScales, SyncCollectionType.Grades -> SyncGroup.Scales
        SyncCollectionType.Rubrics -> SyncGroup.Rubrics
        SyncCollectionType.Classes, SyncCollectionType.Students, SyncCollectionType.ClassMembers -> SyncGroup.ClassesAndPupils
        SyncCollectionType.Evaluations, SyncCollectionType.RosterRows, SyncCollectionType.CriterionGrades ->
            SyncGroup.EvaluationsAndGrades
    }

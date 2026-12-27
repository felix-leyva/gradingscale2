package de.felixlf.gradingscale2.entities.daos.localdata

import de.felixlf.gradingscale2.LocalDataQueries

/** The statements of the two ways to leave an account, in their order. Call them inside a transaction. */
internal class LocalDataSql(
    private val queries: LocalDataQueries,
) {
    /**
     * Also turns capture off, which [deleteTeacherData] relies on. Grades that were set aside stay with their notices, and
     * without the device: nobody else has them.
     */
    suspend fun forgetAccount() {
        queries.resetSyncState()
        queries.deleteSyncables()
        queries.deleteSyncBatches()
        queries.deleteSyncRows()
        queries.deleteParkedServerRows()
        queries.deleteNoticesOfAccount()
        queries.forgetDeviceOfNotices()
        queries.deleteSyncDevices()
    }

    /** Only after [forgetAccount]. */
    suspend fun deleteTeacherData() {
        deleteAllButCalculator()
        queries.deleteWeightedGrades()
    }

    /** Only after [forgetAccount], too. The weighted grades are not synced, so no account can give them back. */
    suspend fun deleteAllButCalculator() {
        deleteSetAsideGrades()
        deleteClassesAndEvaluations()
        deleteRubrics()
        deleteGradeScales()
        queries.deleteShareOrigins()
    }

    private suspend fun deleteSetAsideGrades() {
        queries.deleteSyncParked()
        queries.deleteSyncNotices()
    }

    private suspend fun deleteClassesAndEvaluations() {
        queries.deleteCriterionGrades()
        queries.deleteEvaluationStudents()
        queries.deleteEvaluations()
        queries.deleteClassStudents()
        queries.deleteStudents()
        queries.deleteSchoolClasses()
    }

    private suspend fun deleteRubrics() {
        queries.deleteDescriptors()
        queries.deleteCustomLevels()
        queries.deleteCriteria()
        queries.deleteRubrics()
    }

    private suspend fun deleteGradeScales() {
        queries.deleteGrades()
        queries.deleteGradeScales()
        queries.deleteBuiltInScalesCreated()
    }
}

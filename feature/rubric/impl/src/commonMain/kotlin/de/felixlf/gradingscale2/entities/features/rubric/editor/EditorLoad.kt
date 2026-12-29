package de.felixlf.gradingscale2.entities.features.rubric.editor

/** Load lifecycle of the edited rubric, replacing a nullable session plus an isMissing flag. */
internal sealed interface EditorLoad {
    data object Loading : EditorLoad

    data class Missing(val rubricId: String) : EditorLoad

    /** The working copy lives here once seeded; later database emissions never replace it, only [OtherDeviceIntake] merges into it. */
    data class Loaded(val rubricId: String, val session: EditRubricSession) : EditorLoad
}

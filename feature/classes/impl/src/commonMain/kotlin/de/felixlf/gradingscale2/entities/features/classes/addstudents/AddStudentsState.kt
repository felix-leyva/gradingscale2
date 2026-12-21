package de.felixlf.gradingscale2.entities.features.classes.addstudents

/** Null-free, window-ready state of an open Add students window; a blank [className] is shown as "Name missing". */
internal data class AddStudentsState(
    val tab: AddStudentsTab,
    val className: String,
    val memberCount: Int,
    val paste: PastePreview,
    val otherClasses: OtherClassesPicker,
    val isAdding: Boolean = false,
    /** The last add failed: an inline error above the button, input kept (OQ-6 A). */
    val hasFailed: Boolean = false,
) {
    /** "Add N students" counts the visible tab only (canvas addCount). */
    val addCount: Int = when (tab) {
        AddStudentsTab.TypeOrPaste -> paste.addCount
        AddStudentsTab.OtherClasses -> otherClasses.selectedCount
    }

    /** Spec §5.6: nothing blocks except Add with 0; isAdding stops a double tap creating new students twice. */
    val canAdd: Boolean = addCount > 0 && !isAdding
}

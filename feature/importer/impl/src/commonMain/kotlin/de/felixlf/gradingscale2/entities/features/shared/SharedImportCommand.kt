package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode

internal sealed interface SharedImportCommand {
    /** What the screen shows now. Without a change it does nothing, so the screen may send it at any time. */
    data class Show(val type: SharedType, val country: String?) : SharedImportCommand

    data class Search(val query: String) : SharedImportCommand

    data object RetryList : SharedImportCommand

    data class Open(val id: ShareId) : SharedImportCommand

    /** The sharing rules were accepted: the item which waited for that opens. */
    data object RulesAccepted : SharedImportCommand

    /** Left the sharing rules without accepting: nothing opens. */
    data object RulesDismissed : SharedImportCommand

    data object RetryPreview : SharedImportCommand

    /** Copies the previewed item; [countryName] tells a new scale apart from one which has its name. */
    data class Import(val countryName: String) : SharedImportCommand

    /** Takes the previewed item out of search on this device. */
    data object Hide : SharedImportCommand

    /** Takes everything of whoever shared the previewed item out of search on this device. */
    data object Block : SharedImportCommand

    /** The list of what is hidden and blocked was opened. */
    data object HiddenAndBlockedOpened : SharedImportCommand

    data class ShowAgain(val id: ShareId) : SharedImportCommand

    data class Unblock(val code: SharerCode) : SharedImportCommand

    data object OpenDescriptors : SharedImportCommand

    /** One step back: from the descriptors to the preview, from the preview to the list. */
    data object Close : SharedImportCommand
}

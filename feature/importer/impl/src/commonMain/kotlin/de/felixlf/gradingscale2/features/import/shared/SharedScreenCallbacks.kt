package de.felixlf.gradingscale2.features.import.shared

import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.entities.features.shared.OfficialScale
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.feature.importer.api.ImportPart

internal data class SharedScreenCallbacks(
    val onCommand: (SharedImportCommand) -> Unit = {},
    val onSelectPart: (ImportPart) -> Unit = {},
    val onSelectCountry: (String) -> Unit = {},
    val onOpenOfficial: (OfficialScale) -> Unit = {},
    val onRetryOfficial: () -> Unit = {},
    val onExampleCommand: (ExampleRubricsCommand) -> Unit = {},
    val onOpenMine: (itemId: String) -> Unit = {},
    /** Null offers no "Report or block". */
    val moderationMenu: SharedModerationMenu? = null,
    /** Null offers no "Hidden and blocked" link. */
    val onHiddenAndBlocked: (() -> Unit)? = null,
    /** Null offers no "Sharing rules" link. */
    val onSharingRules: (() -> Unit)? = null,
)

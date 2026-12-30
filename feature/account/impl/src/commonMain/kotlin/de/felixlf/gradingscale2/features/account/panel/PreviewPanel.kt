package de.felixlf.gradingscale2.features.account.panel

import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIState
import de.felixlf.gradingscale2.entities.features.account.panel.PanelAccount
import de.felixlf.gradingscale2.entities.features.account.panel.PanelDevice
import de.felixlf.gradingscale2.entities.features.account.panel.PanelLookCard
import de.felixlf.gradingscale2.entities.features.account.panel.PanelStateCard
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlinx.collections.immutable.persistentListOf
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

internal fun previewPanelAccount(isExpired: Boolean = false, forgetsSignIn: Boolean = false) =
    PanelAccount("F", "felix@example.com", AccountProvider.Google, isExpired, forgetsSignIn)

internal fun previewPanelDevices() = persistentListOf(
    PanelDevice(isOwn = true, kind = DeviceKind.Phone, name = "Pixel 8", seenAgo = null),
    PanelDevice(isOwn = false, kind = DeviceKind.Computer, name = "Felix's laptop · Windows", seenAgo = 2.hours),
    PanelDevice(isOwn = false, kind = DeviceKind.Browser, name = "Firefox", seenAgo = 1.days),
)

internal fun previewPanel(card: PanelStateCard = PanelStateCard.Synced(lastSyncedAgo = 1.minutes)) = AccountPanelUIState(
    account = previewPanelAccount(),
    card = card,
    devices = previewPanelDevices(),
    sharedCount = 2,
    signInMethods = persistentListOf(AccountProvider.Google),
    canDeleteAccount = true,
)

internal fun previewPanelToLookAt() = previewPanel().copy(
    card = null,
    look = PanelLookCard(count = 4, saysSynced = true, isAboutOtherDevice = true),
)

internal fun previewPanelExpired() = AccountPanelUIState(
    account = previewPanelAccount(isExpired = true, forgetsSignIn = true),
    card = PanelStateCard.Expired(waitingChanges = 3),
    devices = previewPanelDevices(),
    hasSeenChangesOnly = true,
)

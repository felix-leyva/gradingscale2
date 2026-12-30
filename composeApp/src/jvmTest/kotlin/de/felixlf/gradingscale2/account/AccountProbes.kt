package de.felixlf.gradingscale2.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import de.felixlf.gradingscale2.entities.usecases.account.WatchAccountDeletedElsewhereUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverSharesUseCase
import de.felixlf.gradingscale2.feature.account.api.AccountButtonEntry
import de.felixlf.gradingscale2.feature.account.api.AccountPanelEntry
import de.felixlf.gradingscale2.feature.account.api.AccountRailItemEntry
import de.felixlf.gradingscale2.feature.account.api.DeleteAccountWindowEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInAnnouncementEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInMethodsWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SyncChangesWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.MySharedItemsWindowEntry
import kotlinx.coroutines.flow.MutableSharedFlow
import org.koin.dsl.module

/** The account entries as tagged boxes, in a build with the release switch on. */
internal class AccountProbes {
    var isExpired by mutableStateOf(false)

    var isDeletionOpen by mutableStateOf(false)

    var isUpdateNeeded by mutableStateOf(false)

    /** Taps on the button of the update notice which reached the app. */
    var updates = 0
        private set

    /** How often the start began to watch for a sign-in to announce. */
    var startedAnnouncements = 0
        private set

    /** How often the start asked for an unfinished deletion. */
    var resumedDeletions = 0
        private set

    /** How often the start began to watch for shares to hand over. */
    var startedHandOvers = 0
        private set

    /** Of the sign-in window that is open. */
    lateinit var askForDeletion: () -> Unit
        private set

    /** Of the delete window that is open. */
    lateinit var askForSignIn: () -> Unit
        private set
    lateinit var leaveScreens: suspend () -> Unit
        private set

    /** Each one stands for a stored question about a deleted account. */
    val questions = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** What this device has stored about a deletion. */
    var unfinishedDeletion: UnfinishedDeletion? = null

    var isFirstSyncShowing by mutableStateOf(false)

    /** What the window of the first sync was given to run before the data changes. */
    lateinit var leaveScreensOfFirstSync: suspend () -> Unit
        private set

    /** Whether the window of the first sync may show itself. */
    var isFirstSyncAllowed: Boolean? = null
        private set

    /** Of the panel that is open. */
    lateinit var panel: PanelCallbacks
        private set

    /** The rail that the panel was told of; null in a window without one. */
    var railWidthOfPanel: Dp? = null
        private set

    /** Of the sign-in window that is open. */
    lateinit var openSettingsFromSignIn: () -> Unit
        private set

    /** Of the sign-in window that is open; null without sharing. */
    var showSharedFromSignIn: (() -> Unit)? = null
        private set

    var isSharingAvailable = false

    /** Of the list "What sync changed" that is open. */
    lateinit var openRubric: (String) -> Unit
        private set
    lateinit var openClass: (String) -> Unit
        private set

    /** The rail that the list was told of; null in a window without one. */
    var railWidthOfList: Dp? = null
        private set

    /** How often a window was created, not drawn again. */
    var createdWindows = 0
        private set

    /** Of the window that is open. */
    lateinit var dismissWindow: () -> Unit
        private set

    val entries = module {
        single { AccountButtonEntry { modifier, onClick -> Box(modifier.size(48.dp).testTag(BUTTON).clickable(onClick = onClick)) } }
        single {
            AccountRailItemEntry { modifier, showLabel, onClick ->
                Box(modifier.fillMaxWidth().height(48.dp).testTag(RAIL_ITEM).clickable(onClick = onClick)) {
                    if (showLabel) Text(LABEL)
                }
            }
        }
        single {
            SignInExpiredNoticeEntry { modifier, onSignInAgain, onFinishDeletion, onUpdate ->
                if (isUpdateNeeded && onUpdate != null) {
                    Box(
                        modifier.fillMaxWidth().height(48.dp).testTag(UPDATE_NOTICE).clickable {
                            updates++
                            onUpdate()
                        },
                    )
                }
                if (isExpired) Box(modifier.fillMaxWidth().height(48.dp).testTag(NOTICE).clickable(onClick = onSignInAgain))
                if (isDeletionOpen) {
                    Box(modifier.fillMaxWidth().height(48.dp).testTag(DELETION_NOTICE).clickable(onClick = onFinishDeletion))
                }
            }
        }
        single {
            SignInWindowEntry { onDismiss, onDeleteAccount, onSettings, onMySharedItems ->
                dismissWindow = onDismiss
                askForDeletion = onDeleteAccount
                openSettingsFromSignIn = onSettings
                showSharedFromSignIn = onMySharedItems
                DisposableEffect(Unit) {
                    createdWindows++
                    onDispose {}
                }
                Box(Modifier.testTag(WINDOW))
            }
        }
        single {
            DeleteAccountWindowEntry { onDismiss, onSignIn, leaveScreens ->
                dismissWindow = onDismiss
                askForSignIn = onSignIn
                this@AccountProbes.leaveScreens = leaveScreens
                Box(Modifier.testTag(DELETE_WINDOW))
            }
        }
        single {
            AccountPanelEntry { railWidth, onDismiss, onSignInAgain, onDeleteAccount, onShowSyncChanges, onSignInMethods,
                                onSettings, onMySharedItems, onUpdate, leaveScreens,
                ->
                dismissWindow = onDismiss
                railWidthOfPanel = railWidth
                this@AccountProbes.leaveScreens = leaveScreens
                panel = PanelCallbacks(
                    onSignInAgain, onDeleteAccount, onShowSyncChanges, onSignInMethods, onSettings, onMySharedItems, onUpdate,
                )
                DisposableEffect(Unit) {
                    createdWindows++
                    onDispose {}
                }
                Box(Modifier.testTag(PANEL))
            }
        }
        single {
            SignInMethodsWindowEntry { onDismiss ->
                dismissWindow = onDismiss
                Box(Modifier.testTag(METHODS))
            }
        }
        single {
            MySharedItemsWindowEntry { onDismiss ->
                dismissWindow = onDismiss
                Box(Modifier.testTag(SHARED))
            }
        }
        factory { SharingAvailability(isSharingAvailable) }
        single {
            FirstSyncWindowEntry { isAllowed, leaveScreens, onShowingChange ->
                isFirstSyncAllowed = isAllowed
                leaveScreensOfFirstSync = leaveScreens
                LaunchedEffect(isFirstSyncShowing) { onShowingChange(isFirstSyncShowing) }
            }
        }
        single { FirstSyncNoticeEntry { _, _, _, _, content -> content() } }
        single {
            SyncChangesWindowEntry { railWidth, onDismiss, onOpenRubric, onOpenClass ->
                dismissWindow = onDismiss
                openRubric = onOpenRubric
                openClass = onOpenClass
                railWidthOfList = railWidth
                Box(Modifier.testTag(SYNC_CHANGES))
            }
        }
        single { SignInAnnouncementEntry { startedAnnouncements++ } }
        single { ResumeDeletionUseCase { resumedDeletions++ } }
        single { GetUnfinishedDeletionUseCase { unfinishedDeletion } }
        single { WatchAccountDeletedElsewhereUseCase { questions } }
        single { HandOverSharesUseCase { startedHandOvers++ } }
    }

    val switchedOn = module { single { AccountFeatures(isEnabled = true) } }

    companion object {
        const val BUTTON = "account button"
        const val RAIL_ITEM = "account rail item"
        const val NOTICE = "expired notice"
        const val DELETION_NOTICE = "deletion notice"
        const val UPDATE_NOTICE = "update notice"
        const val WINDOW = "sign-in window"
        const val DELETE_WINDOW = "delete window"
        const val SYNC_CHANGES = "what sync changed"
        const val PANEL = "account panel"
        const val METHODS = "ways to sign in"
        const val SHARED = "my shared items"
        val WINDOWS = listOf(WINDOW, PANEL, METHODS, SHARED, DELETE_WINDOW, SYNC_CHANGES)
        const val LABEL = "Probe account"
    }
}

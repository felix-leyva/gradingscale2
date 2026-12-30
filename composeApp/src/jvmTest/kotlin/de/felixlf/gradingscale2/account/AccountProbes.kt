package de.felixlf.gradingscale2.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverSharesUseCase
import de.felixlf.gradingscale2.feature.account.api.AccountButtonEntry
import de.felixlf.gradingscale2.feature.account.api.AccountRailItemEntry
import de.felixlf.gradingscale2.feature.account.api.DeleteAccountWindowEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInAnnouncementEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SyncChangesWindowEntry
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

    /** What the window of the first sync was given to run before the data changes. */
    lateinit var leaveScreensOfFirstSync: suspend () -> Unit
        private set

    /** Whether the window of the first sync may show itself. */
    var isFirstSyncAllowed: Boolean? = null
        private set

    /** Of the sign-in window that is open. */
    lateinit var askForSyncChanges: () -> Unit
        private set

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
            SignInWindowEntry { onDismiss, onDeleteAccount, onShowSyncChanges ->
                dismissWindow = onDismiss
                askForDeletion = onDeleteAccount
                askForSyncChanges = onShowSyncChanges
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
            FirstSyncWindowEntry { isAllowed, leaveScreens ->
                isFirstSyncAllowed = isAllowed
                leaveScreensOfFirstSync = leaveScreens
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
        const val LABEL = "Probe account"
    }
}

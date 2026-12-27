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
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.feature.account.api.AccountButtonEntry
import de.felixlf.gradingscale2.feature.account.api.AccountRailItemEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.uicomponents.export.LocalExportDataAction
import org.koin.dsl.module

/** The account entries as tagged boxes, in a build with the release switch on. */
internal class AccountProbes {
    var isExpired by mutableStateOf(false)

    /** How often a window was created, not drawn again. */
    var createdWindows = 0
        private set

    /** Of the window that is open. */
    lateinit var dismissWindow: () -> Unit
        private set

    /** What the window that is open would call for "Export my data". */
    var openExport: (() -> Unit)? = null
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
            SignInExpiredNoticeEntry { modifier, onSignInAgain ->
                if (isExpired) Box(modifier.fillMaxWidth().height(48.dp).testTag(NOTICE).clickable(onClick = onSignInAgain))
            }
        }
        single {
            SignInWindowEntry { onDismiss ->
                dismissWindow = onDismiss
                openExport = LocalExportDataAction.current
                DisposableEffect(Unit) {
                    createdWindows++
                    onDispose {}
                }
                Box(Modifier.testTag(WINDOW))
            }
        }
    }

    val switchedOn = module { single { AccountFeatures(isEnabled = true) } }

    companion object {
        const val BUTTON = "account button"
        const val RAIL_ITEM = "account rail item"
        const val NOTICE = "expired notice"
        const val WINDOW = "sign-in window"
        const val LABEL = "Probe account"
    }
}

package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_method_add
import de.felixlf.gradingscale2.core.ui.resources.account_method_add_description
import de.felixlf.gradingscale2.core.ui.resources.account_method_added
import de.felixlf.gradingscale2.core.ui.resources.account_method_google_elsewhere
import de.felixlf.gradingscale2.core.ui.resources.account_method_not_added
import de.felixlf.gradingscale2.core.ui.resources.account_method_remove
import de.felixlf.gradingscale2.core.ui.resources.account_method_remove_description
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodRow
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.features.account.signin.LinkButton
import de.felixlf.gradingscale2.features.account.signin.WorkingIndicator
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The actions move below the name when large text leaves no room beside it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MethodCard(row: SignInMethodRow, isBusy: Boolean, onCommand: (SignInMethodsCommand) -> Unit = {}) {
    OutlinedCard(modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            MethodName(row)
            MethodActions(row, isBusy, onCommand)
        }
    }
}

/** Read as one: the provider and how it stands. */
@Composable
private fun MethodName(row: SignInMethodRow) {
    Column(modifier = Modifier.padding(vertical = 4.dp).semantics(mergeDescendants = true) {}) {
        Text(text = row.provider.label(), style = MaterialTheme.typography.titleMedium)
        Text(
            text = row.status(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SignInMethodRow.status(): String = when {
    isAdded -> email ?: stringResource(Res.string.account_method_added)
    !canAdd && provider == AccountProvider.Google -> stringResource(Res.string.account_method_google_elsewhere)
    else -> stringResource(Res.string.account_method_not_added)
}

/** Google's own page is the only call that starts here, so only its row shows progress. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MethodActions(row: SignInMethodRow, isBusy: Boolean, onCommand: (SignInMethodsCommand) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (row.isAdded) InUseChip()
        if (row.canRemove) {
            val description = stringResource(Res.string.account_method_remove_description, row.provider.label())
            LinkButton(
                text = stringResource(Res.string.account_method_remove),
                enabled = !isBusy,
                onClick = { onCommand(SignInMethodsCommand.AskRemoval(row.provider)) },
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
        if (row.canAdd) AddButton(row.provider, isBusy, onCommand)
    }
}

@Composable
private fun AddButton(provider: AccountProvider, isBusy: Boolean, onCommand: (SignInMethodsCommand) -> Unit) {
    if (isBusy && provider == AccountProvider.Google) return WorkingIndicator()
    val description = stringResource(Res.string.account_method_add_description, provider.label())
    val command = if (provider == AccountProvider.Google) {
        SignInMethodsCommand.AddGoogle
    } else {
        SignInMethodsCommand.ShowAddPassword
    }
    LinkButton(
        text = stringResource(Res.string.account_method_add),
        enabled = !isBusy,
        onClick = { onCommand(command) },
        modifier = Modifier.semantics { contentDescription = description },
    )
}

@Preview(widthDp = 390)
@Composable
private fun MethodCardPreview() = AppTheme(darkTheme = false) {
    Surface { MethodCard(previewBothMethods.rows.first(), isBusy = false) }
}

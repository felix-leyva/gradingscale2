package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.first_sync_getting_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_getting_items
import de.felixlf.gradingscale2.core.ui.resources.first_sync_getting_title
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncNotice
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The data is on its way (v2 12). */
@Composable
internal fun GettingDataCard(getting: FirstSyncNotice.Getting) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.widthIn(max = CARD_MAX_WIDTH).fillMaxWidth().padding(16.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.first_sync_getting_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                val done = getting.done
                val total = getting.total
                if (done == null || total == null || total == 0) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(progress = { done.toFloat() / total }, modifier = Modifier.fillMaxWidth())
                }
                val body = stringResource(Res.string.first_sync_getting_body)
                Text(
                    text = if (done == null || total == null) {
                        body
                    } else {
                        stringResource(Res.string.first_sync_getting_items, done, total, body)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun GettingDataCardPreview() = AppTheme(darkTheme = false) {
    Surface { GettingDataCard(FirstSyncNotice.Getting(done = 180, total = 312, isDownload = true)) }
}

package com.eplico.openfit.ui.settings

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** "Check for updates": finds the newest GitHub release and installs it over this app. */
@Composable
fun UpdatesSection(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val launch = viewModel.launch
    LaunchedEffect(launch) {
        if (launch != null) {
            try {
                context.startActivity(launch)
            } catch (e: ActivityNotFoundException) {
                // Nothing on this device handles it; the section still says what to do.
            }
            viewModel.launchHandled()
        }
    }

    val state = viewModel.update
    ListItem(
        headlineContent = { Text("OpenFit ${viewModel.currentVersion}") },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                when (state) {
                    UpdateState.Idle -> Text("Updates come from OpenFit's releases on GitHub and keep all your data.")
                    UpdateState.Checking -> Text("Checking for updates\u2026")
                    UpdateState.UpToDate -> Text("You have the latest version.")
                    UpdateState.NoReleases -> Text("No releases have been published yet.")
                    is UpdateState.Available -> {
                        Text("Version ${state.release.version} is available.", color = MaterialTheme.colorScheme.primary)
                        if (state.release.notes.isNotBlank()) {
                            Text(
                                state.release.notes,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (state.needsPermission) {
                            Text(
                                "Turn on \u201cAllow from this source\u201d for OpenFit on the page that opened, then come back and tap Download and install again.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Button(onClick = viewModel::installUpdate) { Text("Download and install") }
                    }
                    is UpdateState.Downloading -> {
                        Text("Downloading ${state.release.version}\u2026 ${state.percent}%")
                        LinearProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateState.Failed -> {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        if (state.release != null) {
                            Button(onClick = viewModel::installUpdate) { Text("Try again") }
                        }
                    }
                }
                val busy = state == UpdateState.Checking || state is UpdateState.Downloading
                if (state !is UpdateState.Available && !busy) {
                    OutlinedButton(onClick = viewModel::checkForUpdates) { Text("Check for updates") }
                }
            }
        },
    )
}

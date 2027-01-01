package app.tela.sms.ui.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.updates.UpdatePromptPolicy
import app.tela.sms.updates.UpdateRelease
import app.tela.sms.updates.UpdateState
import java.util.Locale

/**
 * New-release popup shown on launch when a compatible update is available,
 * downloading, paused or ready to install. It stays source-agnostic: the text
 * only talks about Tela's signed update channel and always notes that Android
 * confirms every install.
 */
@Composable
fun UpdatePromptDialog(
    state: UpdateState,
    release: UpdateRelease,
    waitingForWifi: Boolean,
    onUpdate: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onSkip: () -> Unit,
    onRemindLater: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val downloading = state as? UpdateState.Downloading
    val paused = state as? UpdateState.Paused
    val ready = state as? UpdateState.ReadyToInstall
    val version = release.tagName.removePrefix("v").removePrefix("V")

    val title = when {
        ready != null -> "Update ready to install"
        downloading != null -> "Downloading Tela $version"
        paused != null -> "Download paused"
        else -> "Tela $version is available"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = scheme.primary,
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                val sizeLabel = if (release.apkSize > 0L) " · ${formatBytes(release.apkSize)}" else ""
                Text(
                    text = if (release.name.isNotBlank() && release.name != release.tagName) {
                        "${release.name}$sizeLabel"
                    } else {
                        "Version ${release.tagName}$sizeLabel"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )

                val summary = UpdatePromptPolicy.summarizeNotes(release.notes)
                if (summary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = scheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "What's new",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when {
                    downloading != null -> {
                        val progress = downloading.progress
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (downloading.totalBytes > 0L) {
                                "${formatBytes(downloading.downloadedBytes)} of ${formatBytes(downloading.totalBytes)} downloaded"
                            } else {
                                "${formatBytes(downloading.downloadedBytes)} downloaded"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Closing this popup keeps the download going in the background. " +
                                "Android will ask before installing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                        )
                    }

                    paused != null -> {
                        val progress = paused.progress
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (paused.totalBytes > 0L) {
                                "Paused at ${formatBytes(paused.downloadedBytes)} of ${formatBytes(paused.totalBytes)}."
                            } else {
                                "Paused at ${formatBytes(paused.downloadedBytes)}."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Resume continues from where it stopped. Cancel download removes the partial file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                        )
                    }

                    ready != null -> {
                        Text(
                            text = if (ready.needsInstallPermission) {
                                "Downloaded and ready. Android will ask you to allow installs from Tela once, " +
                                    "then the install finishes with one tap."
                            } else {
                                "Downloaded and ready. Android will show its own install screen to confirm — " +
                                    "Tela cannot install silently."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                        )
                    }

                    else -> {
                        if (waitingForWifi) {
                            Text(
                                text = "Automatic downloads are set to Wi-Fi only and you are on mobile data. " +
                                    "Connect to Wi-Fi, or tap Update to download now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.tertiary,
                                lineHeight = 18.sp,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = "Downloaded over HTTPS from Tela's signed update channel. " +
                                "Android will ask before installing. You can skip this version or be reminded later.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                downloading != null -> Button(onClick = onPause) {
                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pause")
                }

                paused != null -> Button(onClick = onResume) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Resume download")
                }

                ready != null -> Button(onClick = onInstall) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Install update")
                }

                else -> Button(onClick = onUpdate) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Update")
                }
            }
        },
        dismissButton = {
            if (downloading != null || paused != null) {
                TextButton(onClick = onCancelDownload) {
                    Text("Cancel download")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    TextButton(onClick = onSkip) {
                        Text("Skip version")
                    }
                    TextButton(onClick = onRemindLater) {
                        Text("Remind me later")
                    }
                }
            }
        },
    )
}

/**
 * Bundled "What's new" shown after an update and from Settings. Works offline
 * because the notes ship inside the APK.
 */
@Composable
fun WhatsNewDialog(
    version: String,
    notes: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "What's new in Tela $version",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 21.sp,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) {
        String.format(Locale.US, "%.1f MB", kb / 1024.0)
    } else {
        String.format(Locale.US, "%.0f KB", kb)
    }
}

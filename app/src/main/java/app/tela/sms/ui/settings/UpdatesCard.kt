package app.tela.sms.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.BuildConfig
import app.tela.sms.ui.TelaViewModel
import app.tela.sms.updates.UpdateChannel
import app.tela.sms.updates.UpdateManager
import app.tela.sms.updates.UpdateRelease
import app.tela.sms.updates.UpdateState
import app.tela.sms.updates.WhatsNew
import java.util.Locale

/**
 * Signed update channel card for Settings.
 *
 * The card only reflects [TelaViewModel.updateState]; all network, download and
 * install work happens in the ViewModel/UpdateManager. Android's package installer
 * is always the final confirmation step.
 */
@Composable
internal fun UpdatesCard(viewModel: TelaViewModel) {
    val context = LocalContext.current
    val state = viewModel.updateState
    val scheme = MaterialTheme.colorScheme

    val pillText: String
    val pillContainer: Color
    val pillContent: Color
    when (state) {
        UpdateState.Idle -> {
            pillText = "Ready"
            pillContainer = scheme.surfaceContainerHigh
            pillContent = scheme.onSurfaceVariant
        }
        UpdateState.Checking -> {
            pillText = "Checking…"
            pillContainer = scheme.secondaryContainer
            pillContent = scheme.onSecondaryContainer
        }
        is UpdateState.UpToDate -> {
            pillText = if (state.latestTag == null) "No releases yet" else "Up to date"
            pillContainer = scheme.secondaryContainer
            pillContent = scheme.onSecondaryContainer
        }
        is UpdateState.Available -> {
            pillText = if (state.installable) "Update available" else "Release found"
            pillContainer = scheme.tertiaryContainer
            pillContent = scheme.onTertiaryContainer
        }
        is UpdateState.Downloading -> {
            pillText = "Downloading"
            pillContainer = scheme.primaryContainer
            pillContent = scheme.onPrimaryContainer
        }
        is UpdateState.Paused -> {
            pillText = "Paused"
            pillContainer = scheme.tertiaryContainer
            pillContent = scheme.onTertiaryContainer
        }
        is UpdateState.ReadyToInstall -> {
            pillText = "Ready to install"
            pillContainer = scheme.secondaryContainer
            pillContent = scheme.onSecondaryContainer
        }
        is UpdateState.Failed -> {
            pillText = if (state.release != null) "Download failed" else "Check failed"
            pillContainer = scheme.errorContainer
            pillContent = scheme.onErrorContainer
        }
    }

    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowIcon(icon = Icons.Rounded.SystemUpdate)
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tela updates",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Installed build ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(text = pillText, container = pillContainer, content = pillContent)
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (state) {
            UpdateState.Idle -> {
                Text(
                    text = "Tela checks its signed update channel for newer builds over HTTPS. " +
                        "A new-release popup shows what changed, and Android always asks you to " +
                        "confirm the install. Updates never block the app from opening.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                val skipped = viewModel.skippedUpdateTag
                if (skipped != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    NoteBox(
                        text = "You skipped $skipped. A newer build will be offered automatically, " +
                            "or tap Check for updates to install it now.",
                        icon = Icons.Rounded.SystemUpdate,
                        tint = scheme.secondary,
                        container = scheme.surfaceContainerHigh,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = viewModel::clearSkippedUpdate,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Offer the skipped version again")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = viewModel::checkForUpdates,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Check for updates")
                }
            }

            UpdateState.Checking -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "Checking for updates…",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            is UpdateState.UpToDate -> {
                NoteBox(
                    text = state.message,
                    icon = Icons.Rounded.CheckCircle,
                    tint = scheme.secondary,
                    container = scheme.secondaryContainer.copy(alpha = 0.55f),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = viewModel::checkForUpdates,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Check again")
                }
            }

            is UpdateState.Available -> {
                ReleaseSummary(state.release)
                ReleaseNotes(state.release)
                if (state.note != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    NoteBox(
                        text = state.note,
                        icon = Icons.Rounded.Warning,
                        tint = scheme.tertiary,
                        container = scheme.tertiaryContainer.copy(alpha = 0.5f),
                    )
                }
                if (viewModel.updateWaitingForWifi) {
                    Spacer(modifier = Modifier.height(10.dp))
                    NoteBox(
                        text = "Automatic downloads are set to Wi-Fi only. Waiting for Wi-Fi; " +
                            "tap Download update to use mobile data now.",
                        icon = Icons.Rounded.Wifi,
                        tint = scheme.tertiary,
                        container = scheme.tertiaryContainer.copy(alpha = 0.5f),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (state.installable) {
                    Button(
                        onClick = viewModel::downloadUpdate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(15.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Download update", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        TextButton(onClick = { openUrl(context, state.release.htmlUrl) }) {
                            Text("View release page")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        TextButton(onClick = { viewModel.skipUpdate(state.release.tagName) }) {
                            Text("Skip this version")
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { openUrl(context, state.release.htmlUrl) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("View release page")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = viewModel::checkForUpdates,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Check again")
                    }
                }
            }

            is UpdateState.Downloading -> {
                ReleaseSummary(state.release)
                Spacer(modifier = Modifier.height(12.dp))
                val progress = state.progress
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
                    text = when {
                        state.totalBytes > 0L ->
                            "${formatBytes(state.downloadedBytes)} of ${formatBytes(state.totalBytes)} downloaded"
                        else -> "${formatBytes(state.downloadedBytes)} downloaded"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Downloading over HTTPS into Tela's private app storage. " +
                        "Android will ask before installing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                if (state.release.apkDigest != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "SHA-256 digest will be verified before install.",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.secondary,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = viewModel::pauseUpdateDownload,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pause")
                    }
                    OutlinedButton(
                        onClick = viewModel::cancelUpdateDownload,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Cancel")
                    }
                }
            }

            is UpdateState.Paused -> {
                ReleaseSummary(state.release)
                Spacer(modifier = Modifier.height(12.dp))
                val progress = state.progress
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
                    text = if (state.totalBytes > 0L) {
                        "Paused at ${formatBytes(state.downloadedBytes)} of ${formatBytes(state.totalBytes)}."
                    } else {
                        "Paused at ${formatBytes(state.downloadedBytes)}."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Resume continues from the saved part. Cancel removes the partial file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = viewModel::resumeUpdateDownload,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(15.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Resume")
                    }
                    OutlinedButton(
                        onClick = viewModel::cancelUpdateDownload,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(15.dp),
                    ) {
                        Text("Cancel")
                    }
                }
            }

            is UpdateState.ReadyToInstall -> {
                ReleaseSummary(state.release)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Downloaded and ready. Android will show its own install screen — " +
                        "Tela cannot install an update silently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                if (state.needsInstallPermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    NoteBox(
                        text = "Allow Tela to install unknown apps, then come back and tap Install update again.",
                        icon = Icons.Rounded.Warning,
                        tint = scheme.tertiary,
                        container = scheme.tertiaryContainer.copy(alpha = 0.5f),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = viewModel::installUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(15.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Install update", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (state.needsInstallPermission) {
                        TextButton(onClick = viewModel::openInstallPermissionSettings) {
                            Text("Allow installs")
                        }
                    }
                    TextButton(onClick = { openUrl(context, state.release.htmlUrl) }) {
                        Text("Release notes")
                    }
                }
                TextButton(
                    onClick = { viewModel.skipUpdate(state.release.tagName) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Skip this version")
                }
            }

            is UpdateState.Failed -> {
                NoteBox(
                    text = state.message,
                    icon = Icons.Rounded.Warning,
                    tint = scheme.error,
                    container = scheme.errorContainer.copy(alpha = 0.5f),
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = viewModel::retryUpdateDownload,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Try again")
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = viewModel::dismissUpdateFailure,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Dismiss")
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        SettingDivider()
        ToggleRow(
            icon = Icons.Rounded.CloudDownload,
            title = "Check for updates automatically",
            subtitle = "Checks Tela's signed update channel at most every 6 hours and shows a calm " +
                "popup when a newer build is available.",
            checked = viewModel.autoCheckUpdates,
            onCheckedChange = viewModel::updateAutoCheckSetting,
        )
        SettingDivider()
        ToggleRow(
            icon = Icons.Rounded.SystemUpdate,
            title = "Download updates automatically",
            subtitle = "Opt-in: fetches newer builds in the background so you can install with one " +
                "tap. Android still asks before installing.",
            checked = viewModel.autoDownloadUpdates,
            onCheckedChange = viewModel::updateAutoDownloadSetting,
        )
        if (viewModel.autoDownloadUpdates) {
            Spacer(modifier = Modifier.height(8.dp))
            ToggleRow(
                icon = Icons.Rounded.Wifi,
                title = "Wi-Fi only",
                subtitle = "Wait for Wi-Fi before downloading automatically. Tapping Download update " +
                    "yourself still works on mobile data.",
                checked = viewModel.updateWifiOnly,
                onCheckedChange = viewModel::updateWifiOnlySetting,
            )
        }
        SettingDivider()
        Text(
            text = "Update channel",
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Stable offers final releases only. Early access also offers alpha and beta builds.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UpdateChannel.entries.forEach { channel ->
                val selected = viewModel.updateChannel == channel
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectUpdateChannel(channel) },
                    label = { Text(channel.label) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = scheme.surfaceContainerLow,
                        labelColor = scheme.onSurfaceVariant,
                        selectedContainerColor = scheme.primary,
                        selectedLabelColor = scheme.onPrimary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = scheme.outlineVariant,
                        selectedBorderColor = scheme.primary,
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${viewModel.updateChannel.description} You are on ${viewModel.updateChannel.label}.",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
        SettingDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIcon(icon = Icons.Rounded.Info)
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "What's new",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Changes in Tela ${WhatsNew.baseVersion(BuildConfig.VERSION_NAME)}, " +
                        "bundled so it works offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = viewModel::showWhatsNewFromSettings) {
                Text("View")
            }
        }
        if (BuildConfig.DEBUG) {
            Spacer(modifier = Modifier.height(8.dp))
            NoteBox(
                text = "Debug test build: this APK has package ${BuildConfig.APPLICATION_ID} and is " +
                    "labeled \"Tela debug\" on your home screen. It installs alongside the " +
                    "release app and cannot be updated by a release APK. Use the release-channel " +
                    "APK for in-place updates.",
                icon = Icons.Rounded.Warning,
                tint = scheme.tertiary,
                container = scheme.tertiaryContainer.copy(alpha = 0.5f),
            )
        }
        SettingDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowIcon(icon = Icons.Rounded.Code)
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tela open source",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Source code • GPL-3.0 planned from v1.1",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { openUrl(context, UpdateManager.REPO_URL) }) {
                Text("Open")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Release builds are produced by the project's automated release workflow.",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { openUrl(context, UpdateManager.RELEASE_WORKFLOW_URL) },
                colors = ButtonDefaults.textButtonColors(contentColor = scheme.secondary),
            ) {
                Text("Release workflow")
            }
        }
    }
}

@Composable
private fun ReleaseSummary(release: UpdateRelease) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = release.tagName,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            if (release.name.isNotBlank() && release.name != release.tagName) {
                Text(
                    text = release.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val published = release.publishedAt?.take(10)
            if (published != null) {
                Text(
                    text = "Published $published",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        if (release.apkSize > 0L) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = scheme.surfaceContainerLow,
                contentColor = scheme.onSurfaceVariant,
            ) {
                Text(
                    text = formatBytes(release.apkSize),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ReleaseNotes(release: UpdateRelease) {
    if (release.notes.isBlank()) return
    val scheme = MaterialTheme.colorScheme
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
                text = release.notes,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun NoteBox(
    text: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp,
            )
        }
    }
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

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

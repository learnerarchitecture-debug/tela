package app.tela.sms.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.BuildConfig
import app.tela.sms.R
import app.tela.sms.data.CleanSlateScope
import app.tela.sms.data.ThemeMode
import app.tela.sms.ui.SmsSetupActions
import app.tela.sms.ui.SmsSetupCard
import app.tela.sms.ui.TelaViewModel
import app.tela.sms.ui.components.TelaIconTile
import app.tela.sms.ui.theme.TelaSaffron
import app.tela.sms.ui.theme.TelaSignal
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: TelaViewModel,
    smsActions: SmsSetupActions,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var cleanSlateDialogScope by remember { mutableStateOf<CleanSlateScope?>(null) }

    val conversationCount = viewModel.storedConversationCount()
    val messageCount = viewModel.storedMessageCount()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TelaIconTile(
                        modifier = Modifier.size(44.dp),
                        cornerRadius = 14.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${BuildConfig.VERSION_NAME}  •  " +
                                if (viewModel.smsReady) "Real SMS active" else "SMS setup needed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "app") {
                AppCard(smsReady = viewModel.smsReady)
            }

            if (!viewModel.smsReady) {
                item(key = "sms-setup") {
                    SmsSetupCard(viewModel = viewModel, actions = smsActions)
                }
            }

            item(key = "appearance") {
                Column {
                    SettingsSectionTitle("Appearance")
                    SettingsCard {
                        Text(
                            text = "Theme",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Follow your phone or pick a look for Tela.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = viewModel.themeMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.themeMode = mode },
                                    label = { Text(mode.label) },
                                    shape = RoundedCornerShape(50),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                                        selectedBorderColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "shield") {
                Column {
                    SettingsSectionTitle("Tela Shield")
                    SettingsCard {
                        ToggleRow(
                            icon = Icons.Rounded.Shield,
                            title = "Shield scanning",
                            subtitle = "Classify every incoming message on-device",
                            checked = viewModel.shieldEnabled,
                            onCheckedChange = viewModel::updateShieldEnabled,
                        )
                        SettingDivider()
                        ToggleRow(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Hide OTPs on lock screen",
                            subtitle = "Mask verification codes in lock-screen notifications",
                            checked = viewModel.hideOtpOnLockScreen,
                            onCheckedChange = viewModel::updateHideOtpOnLockScreen,
                        )
                        SettingDivider()
                        ToggleRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Hide message previews",
                            subtitle = "Show only the sender name in notifications",
                            checked = viewModel.hideNotificationContent,
                            onCheckedChange = viewModel::updateHideNotificationContent,
                        )
                    }
                }
            }

            item(key = "messaging") {
                Column {
                    SettingsSectionTitle("Messaging")
                    SettingsCard {
                        InfoRow(
                            icon = Icons.Rounded.Sms,
                            title = "Default SMS app",
                            subtitle = if (viewModel.isDefaultSmsApp) {
                                "Tela is the default SMS app on this phone."
                            } else {
                                "Required to read, send, receive and delete real SMS on your SIMs."
                            },
                            pillText = if (viewModel.isDefaultSmsApp) "Active" else "Not set",
                        )
                        SettingDivider()
                        InfoRow(
                            icon = Icons.Rounded.Wifi,
                            title = "SMS permissions",
                            subtitle = if (viewModel.hasSmsPermissions) {
                                "Read, receive and send SMS are allowed. Contacts and notifications are optional."
                            } else {
                                "Allow SMS permissions so Tela can load your real inbox and send messages."
                            },
                            pillText = if (viewModel.hasSmsPermissions) "Allowed" else "Needed",
                        )
                        SettingDivider()
                        InfoRow(
                            icon = Icons.Rounded.Wifi,
                            title = "MMS (picture messages)",
                            subtitle = "Not supported yet. An incoming MMS shows a notification only; downloading, viewing and sending MMS are planned.",
                            pillText = "Planned",
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CardNote(
                            if (viewModel.smsReady) {
                                "Tela reads and sends real SMS through Android's Telephony provider. Message text stays on this phone. Clean Slate deletes SMS and MMS from the system store."
                            } else {
                                "Android only lets the default SMS app read, send and delete real SMS. Complete SMS setup above to load your inbox."
                            },
                        )
                    }
                }
            }

            item(key = "security") {
                Column {
                    SettingsSectionTitle("Security & privacy")
                    SettingsCard {
                        InfoRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = "App lock",
                            subtitle = "Require biometric or PIN to open Tela. Not enforced yet; planned with Tela Vault.",
                            pillText = "Planned",
                        )
                        SettingDivider()
                        InfoRow(
                            icon = Icons.Rounded.Security,
                            title = "Tela Vault encryption",
                            subtitle = "Encrypted app data and encrypted backups are not implemented yet; planned for the security milestone.",
                            pillText = "Planned",
                        )
                        SettingDivider()
                        CardNote(
                            "Blocked senders: ${viewModel.blockedSenderCount}  •  Trusted senders: ${viewModel.trustedSenderCount}. Stored only in Tela's app-private preferences.",
                        )
                    }
                }
            }

            item(key = "updates") {
                Column {
                    SettingsSectionTitle("Updates & source")
                    UpdatesCard(viewModel = viewModel)
                }
            }

            item(key = "clean-slate") {
                CleanSlateCard(
                    conversationCount = conversationCount,
                    messageCount = messageCount,
                    lastBackupLabel = viewModel.lastBackupLabel,
                    onDeleteAll = { cleanSlateDialogScope = CleanSlateScope.ALL_CONVERSATIONS },
                    onResetApp = { cleanSlateDialogScope = CleanSlateScope.RESET_APP },
                )
            }

            item(key = "about") {
                Column {
                    SettingsSectionTitle("About")
                    SettingsCard {
                        AboutRow(
                            icon = Icons.Rounded.Person,
                            title = stringResource(R.string.developer_credit),
                            subtitle = "Made in India for English-language SMS users.",
                        )
                        SettingDivider()
                        AboutRow(
                            icon = Icons.Rounded.Lock,
                            title = "Tela ${BuildConfig.VERSION_NAME}",
                            subtitle = "Private texting, made for India. Open source; GPL-3.0 planned from v1.1.",
                        )
                        SettingDivider()
                        AboutRow(
                            icon = Icons.Rounded.CheckCircle,
                            title = "No ads. No trackers. No cloud inbox.",
                            subtitle = "Real SMS is read and sent on your phone. Nothing is uploaded by Tela.",
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }

    val dialogScope = cleanSlateDialogScope
    if (dialogScope != null) {
        CleanSlateDialog(
            initialScope = dialogScope,
            conversationCount = conversationCount,
            messageCount = messageCount,
            onDismiss = { cleanSlateDialogScope = null },
            onConfirm = { chosenScope, backupFirst ->
                cleanSlateDialogScope = null
                viewModel.cleanSlate(chosenScope, backupFirst) { result ->
                    if (!result.success) {
                        scope.launch {
                            snackbarHostState.showSnackbar(result.error ?: "Clean Slate could not be completed.")
                        }
                    } else if (chosenScope == CleanSlateScope.ALL_CONVERSATIONS) {
                        val backupNote = if (result.backupSaved) {
                            " Backup saved as ${result.backupFileName} (app storage)."
                        } else {
                            ""
                        }
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Deleted ${result.conversationsDeleted} conversations and " +
                                    "${result.messagesDeleted} messages permanently.$backupNote",
                                duration = androidx.compose.material3.SnackbarDuration.Long,
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun AppCard(smsReady: Boolean) {
    val scheme = MaterialTheme.colorScheme
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TelaIconTile(
                modifier = Modifier.size(58.dp),
                cornerRadius = 17.dp,
            )
            Spacer(modifier = Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tela",
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = "Private texting, made for India.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(7.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = TelaSaffron.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(TelaSaffron),
                        )
                        Text(
                            text = if (smsReady) "Real SMS active • MMS & Vault planned" else "SMS setup needed",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(9.dp))
            Column {
                Text(
                    text = stringResource(R.string.developer_credit),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                Text(
                    text = "Tela is an India-first SMS app. Open source; GPL-3.0 planned for v1.1.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 7.dp),
    )
}

@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
internal fun SettingDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 10.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}

@Composable
internal fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon = icon)
        Spacer(modifier = Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    pillText: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        RowIcon(icon = icon)
        Spacer(modifier = Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    text = pillText,
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AboutRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        RowIcon(icon = icon)
        Spacer(modifier = Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun RowIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
internal fun StatusPill(
    text: String,
    container: Color,
    content: Color,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
internal fun CardNote(text: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        )
    }
}

@Composable
private fun CleanSlateCard(
    conversationCount: Int,
    messageCount: Int,
    lastBackupLabel: String?,
    onDeleteAll: () -> Unit,
    onResetApp: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.errorContainer.copy(alpha = 0.45f),
        contentColor = scheme.onErrorContainer,
        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.25f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.error.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        tint = scheme.error,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(modifier = Modifier.width(11.dp))
                Column {
                    Text(
                        text = "Clean Slate",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Permanent delete — no undo",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.error,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Permanently deletes every SMS and MMS from Android's Telephony store, or resets the whole app. " +
                    "Clean Slate keeps no recycle bin and no hidden copy. You can save a plain JSON backup first.",
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 18.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (conversationCount == 0) {
                    "Inbox is empty right now."
                } else {
                    "Inbox right now: $conversationCount conversations • $messageCount messages"
                },
                style = MaterialTheme.typography.labelMedium,
            )
            if (lastBackupLabel != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Backup,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Last backup: $lastBackupLabel (app storage)",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onDeleteAll,
                enabled = conversationCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.error,
                    contentColor = scheme.onError,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Delete all conversations", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onResetApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(15.dp),
                border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reset app", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CleanSlateDialog(
    initialScope: CleanSlateScope,
    conversationCount: Int,
    messageCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (CleanSlateScope, Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var scopeChoice by remember(initialScope) { mutableStateOf(initialScope) }
    var backupFirst by remember { mutableStateOf(true) }
    var confirmText by remember { mutableStateOf("") }
    val confirmed = confirmText == "DELETE"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(28.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = scheme.error,
                modifier = Modifier.size(30.dp),
            )
        },
        title = {
            Text(
                text = "Clean Slate",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "This is permanent. There is no undo and no recycle bin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )

                CleanSlateScope.entries.forEach { option ->
                    val selected = scopeChoice == option
                    val detail = when (option) {
                        CleanSlateScope.ALL_CONVERSATIONS ->
                            "$conversationCount conversations • $messageCount messages will be erased."
                        CleanSlateScope.RESET_APP ->
                            "Erases the inbox, resets settings to defaults and shows onboarding again."
                    }
                    Surface(
                        onClick = { scopeChoice = option },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerLow,
                        contentColor = scheme.onSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) scheme.primary.copy(alpha = 0.55f) else scheme.outlineVariant.copy(alpha = 0.7f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.padding(top = 4.dp)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.primary,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { backupFirst = !backupFirst }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = backupFirst,
                        onCheckedChange = null,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "Save a backup first (recommended)",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "Writes a plain JSON snapshot to Tela's app storage before deleting. It is not encrypted yet. If the backup fails, nothing is deleted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = "Type DELETE to confirm",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(top = 2.dp),
                )
                OutlinedTextField(
                    value = confirmText,
                    onValueChange = { confirmText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("DELETE") },
                    singleLine = true,
                    isError = confirmText.isNotEmpty() && !confirmed,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = scheme.error,
                        cursorColor = scheme.error,
                    ),
                )
                if (confirmText.isNotEmpty() && !confirmed) {
                    Text(
                        text = "Type DELETE in capital letters exactly.",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(scopeChoice, backupFirst) },
                enabled = confirmed,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = scheme.error,
                    disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.5f),
                ),
            ) {
                Text(
                    text = if (backupFirst) "Back up & delete" else "Delete permanently",
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

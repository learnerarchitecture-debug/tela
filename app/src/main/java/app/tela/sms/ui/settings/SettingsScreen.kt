package app.tela.sms.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Upload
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.BuildConfig
import app.tela.sms.R
import app.tela.sms.data.CleanSlateScope
import app.tela.sms.data.TelaCategory
import app.tela.sms.data.ThemeMode
import app.tela.sms.security.PreviewMode
import app.tela.sms.telephony.QuickReplyStore
import app.tela.sms.telephony.QuietHours
import app.tela.sms.telephony.ScheduledBackup
import app.tela.sms.ui.SmsSetupActions
import app.tela.sms.ui.SmsSetupCard
import app.tela.sms.ui.TelaViewModel
import app.tela.sms.ui.components.TelaIconTile
import app.tela.sms.ui.security.SensitiveAuthHost
import app.tela.sms.ui.security.SensitiveAuthRequest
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
    var pinDialog by remember { mutableStateOf<PinDialog?>(null) }
    var showSenderManager by remember { mutableStateOf(false) }
    var restorePassphrasePrompt by remember { mutableStateOf(false) }
    var showExportPassphraseDialog by remember { mutableStateOf(false) }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingImportUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showImportPassphraseDialog by remember { mutableStateOf(false) }
    var sensitiveAuth by remember { mutableStateOf<SensitiveAuthRequest?>(null) }

    // Sensitive actions (backup export/import, PIN changes, key rotation) wait for
    // a PIN / fingerprint re-auth when app lock is on; otherwise they run directly.
    fun runSensitive(title: String, message: String, action: () -> Unit) {
        if (viewModel.appLockEnabled) {
            sensitiveAuth = SensitiveAuthRequest(
                title = title,
                message = message,
                onAuthenticated = action,
            )
        } else {
            action()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val passphrase = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null) {
            viewModel.exportBackup(uri, passphrase) { _, message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            showImportPassphraseDialog = true
        }
    }

    val conversationCount = viewModel.storedConversationCount()
    val messageCount = viewModel.storedMessageCount()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        SettingDivider()
                        ToggleRow(
                            icon = Icons.Rounded.Palette,
                            title = "Material You colors",
                            subtitle = "On Android 12+, follow your wallpaper palette. Older phones keep the Tela brand colors.",
                            checked = viewModel.dynamicColorEnabled,
                            onCheckedChange = { viewModel.updateDynamicColor(it) },
                        )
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
                            subtitle = "Send photos and text as MMS through your carrier. Downloading and viewing incoming MMS are not supported yet.",
                            pillText = "Send only",
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CardNote(
                            if (viewModel.smsReady) {
                                "Tela reads and sends real SMS through Android's Telephony provider. Message text stays on this phone. Clean Slate deletes SMS and MMS from the system store, and saves encrypted backups before it does."
                            } else {
                                "Android only lets the default SMS app read, send and delete real SMS. Complete SMS setup above to load your inbox."
                            },
                        )
                    }
                }
            }

            item(key = "quick-replies") {
                QuickRepliesCard(viewModel = viewModel)
            }

            // Privacy & security: app lock, health score, screenshot protection and
            // per-category locks live under one heading to keep Settings scannable.
            item(key = "privacy-security") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecuritySection(
                        viewModel = viewModel,
                        onEnablePin = { pinDialog = PinDialog.ENABLE },
                        onChangePin = {
                            runSensitive(
                                title = "Change app-lock PIN",
                                message = "Confirm it is you before changing your PIN.",
                                action = { pinDialog = PinDialog.CHANGE },
                            )
                        },
                        onDisablePin = {
                            runSensitive(
                                title = "Turn off app lock",
                                message = "Confirm it is you before turning off the lock on your messages.",
                                action = { pinDialog = PinDialog.DISABLE },
                            )
                        },
                        onManageSenders = { showSenderManager = true },
                        requestSensitive = { title, message, action ->
                            runSensitive(title, message, action)
                        },
                    )
                    SecurityHealthCard(
                        viewModel = viewModel,
                        onEnableAppLock = { pinDialog = PinDialog.ENABLE },
                        showTitle = false,
                    )
                    ScreenshotProtectionCard(viewModel = viewModel, showTitle = false)
                    PrivacyLocksSection(viewModel = viewModel, showTitle = false)
                }
            }

            item(key = "backup") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BackupCard(
                        onExport = {
                            runSensitive(
                                title = "Export encrypted backup",
                                message = "Confirm it is you before exporting your conversations to a file.",
                                action = { showExportPassphraseDialog = true },
                            )
                        },
                        onImport = {
                            runSensitive(
                                title = "Import backup",
                                message = "Confirm it is you before restoring messages into Tela.",
                                action = { importLauncher.launch(arrayOf("*/*")) },
                            )
                        },
                    )
                    ScheduledBackupCard(viewModel = viewModel, showTitle = false)
                }
            }

            item(key = "flow") {
                FlowSection(viewModel = viewModel)
            }

            item(key = "automation") {
                AutomationSection(viewModel = viewModel)
            }

            item(key = "updates") {
                Column {
                    SettingsSectionTitle("Updates & source")
                    UpdatesCard(viewModel = viewModel)
                }
            }

            item(key = "trash") {
                Column {
                    SettingsSectionTitle("Trash")
                    SettingsCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.openTrash() }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = viewModel.trashEntries.size.let {
                                        if (it == 0) "Trash is empty" else "Trash ($it)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Deleted messages wait here before permanent removal. Restore them, or delete forever to remove the real SMS/MMS rows.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "clean-slate") {
                CleanSlateCard(
                    conversationCount = conversationCount,
                    messageCount = messageCount,
                    lastBackupLabel = viewModel.lastBackupLabel,
                    onDeleteAll = { cleanSlateDialogScope = CleanSlateScope.ALL_CONVERSATIONS },
                    onResetApp = { cleanSlateDialogScope = CleanSlateScope.RESET_APP },
                    onRestoreBackup = {
                        if (viewModel.latestBackupNeedsPassphrase()) {
                            restorePassphrasePrompt = true
                        } else {
                            viewModel.restoreLatestBackup { _, message ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = message,
                                        duration = androidx.compose.material3.SnackbarDuration.Long,
                                    )
                                }
                            }
                        }
                    },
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
            onConfirm = { chosenScope, backupFirst, passphrase ->
                cleanSlateDialogScope = null
                viewModel.cleanSlate(chosenScope, backupFirst, passphrase) { result ->
                    if (!result.success) {
                        scope.launch {
                            snackbarHostState.showSnackbar(result.error ?: "Clean Slate could not be completed.")
                        }
                    } else {
                        val backupNote = if (result.backupSaved) {
                            " Encrypted backup saved as ${result.backupFileName}."
                        } else {
                            ""
                        }
                        val message = when (chosenScope) {
                            CleanSlateScope.ALL_CONVERSATIONS ->
                                "Deleted ${result.conversationsDeleted} conversations and " +
                                    "${result.messagesDeleted} messages permanently.$backupNote"
                            CleanSlateScope.OTP_MESSAGES ->
                                "Deleted ${result.messagesDeleted} OTP messages across " +
                                    "${result.conversationsDeleted} conversations.$backupNote"
                            CleanSlateScope.SPAM_AND_OFFERS ->
                                "Deleted ${result.messagesDeleted} spam, fraud and promotional messages.$backupNote"
                            CleanSlateScope.RESET_APP -> ""
                        }
                        if (message.isNotEmpty()) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    message = message,
                                    duration = androidx.compose.material3.SnackbarDuration.Long,
                                )
                            }
                        }
                    }
                }
            },
        )
    }

    val activePinDialog = pinDialog
    if (activePinDialog != null) {
        PinSetupDialog(
            mode = activePinDialog,
            viewModel = viewModel,
            onDismiss = { pinDialog = null },
        )
    }
    sensitiveAuth?.let { request ->
        SensitiveAuthHost(
            viewModel = viewModel,
            request = request,
            onDismiss = { sensitiveAuth = null },
        )
    }
    if (showSenderManager) {
        SenderManagerDialog(
            viewModel = viewModel,
            onDismiss = { showSenderManager = false },
        )
    }
    if (restorePassphrasePrompt) {
        RestorePassphraseDialog(
            onDismiss = { restorePassphrasePrompt = false },
            onConfirm = { passphrase ->
                restorePassphrasePrompt = false
                viewModel.restoreLatestBackup(passphrase) { _, message ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = message,
                            duration = androidx.compose.material3.SnackbarDuration.Long,
                        )
                    }
                }
            },
        )
    }
    if (showExportPassphraseDialog) {
        ExportBackupDialog(
            onDismiss = { showExportPassphraseDialog = false },
            onConfirm = { passphrase ->
                showExportPassphraseDialog = false
                pendingExportPassphrase = passphrase
                exportLauncher.launch("tela-backup.tela")
            },
        )
    }
    if (showImportPassphraseDialog) {
        ImportBackupDialog(
            onDismiss = {
                showImportPassphraseDialog = false
                pendingImportUri = null
            },
            onConfirm = { passphrase ->
                showImportPassphraseDialog = false
                val uri = pendingImportUri
                pendingImportUri = null
                if (uri != null) {
                    viewModel.importBackup(uri, passphrase) { _, message ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                message = message,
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
                            text = if (smsReady) "Real SMS active • MMS sending • Vault encrypted" else "SMS setup needed",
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
                    text = "India-first SMS app with encrypted local data and app lock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun SettingsSectionTitle(text: String) {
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

private enum class PinDialog { ENABLE, CHANGE, DISABLE }

@Composable
private fun PrivacyLocksSection(
    viewModel: TelaViewModel,
    showTitle: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    var showSignatureDialog by remember { mutableStateOf(false) }
    var vaultEnabled by remember { mutableStateOf(viewModel.clipboardVaultEnabled()) }
    var vaultTick by remember { mutableStateOf(0) }
    val vaultEntries = remember(vaultTick) { viewModel.clipboardVaultEntries() }
    Column {
        if (showTitle) SettingsSectionTitle("Privacy locks & silence")
        SettingsCard {
            Text(
                text = "Lock categories",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Require your app lock before opening threads in a category. Needs app lock on.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            app.tela.sms.data.TelaCategory.entries.forEach { category ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = category in viewModel.lockedCategories,
                        onCheckedChange = { viewModel.setCategoryLocked(category, it) },
                        enabled = viewModel.appLockEnabled,
                    )
                }
            }
            if (!viewModel.appLockEnabled) {
                Text(
                    text = "Turn on app lock above to use category locks.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            SettingDivider()
            Text(
                text = "Silence categories",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Mute notifications for whole categories. Trusted senders still alert.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            app.tela.sms.data.TelaCategory.entries.forEach { category ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = category in viewModel.mutedCategories,
                        onCheckedChange = { viewModel.setCategoryMuted(category, it) },
                    )
                }
            }

            SettingDivider()
            Text(
                text = "Notification previews",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Choose how much each category's notifications may reveal. Individual conversations can override this from their menu.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            app.tela.sms.data.TelaCategory.entries.forEach { category ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PreviewMode.entries.forEach { mode ->
                            SettingChip(
                                label = when (mode) {
                                    PreviewMode.DEFAULT -> "Default"
                                    PreviewMode.SENDER_ONLY -> "Sender"
                                    PreviewMode.HIDDEN -> "Hidden"
                                },
                                selected = viewModel.categoryPreviewMode(category) == mode,
                                onClick = { viewModel.setCategoryPreviewMode(category, mode) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            SettingDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lock Ledger",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Ask for your app-lock PIN or fingerprint before opening the Ledger tab. Needs app lock on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = viewModel.ledgerLockEnabled,
                    onCheckedChange = { viewModel.updateLedgerLock(it) },
                    enabled = viewModel.appLockEnabled,
                )
            }
            if (!viewModel.appLockEnabled) {
                Text(
                    text = "Turn on app lock above to use the Ledger lock.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            SettingDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Show hidden conversations",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Reveal threads you hid from the conversation menu. Resets when Tela restarts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = viewModel.showHiddenThreads,
                    onCheckedChange = viewModel::updateShowHiddenThreads,
                )
            }

            SettingDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Clipboard vault",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Keep copied OTPs encrypted on this phone for a short time, not in system clipboard history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = vaultEnabled,
                    onCheckedChange = {
                        vaultEnabled = it
                        viewModel.setClipboardVaultEnabled(it)
                        vaultTick++
                    },
                )
            }
            if (vaultEnabled && vaultEntries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                vaultEntries.take(5).forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            Text(
                                text = entry.value,
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                            )
                        }
                        TextButton(onClick = {
                            viewModel.removeClipboardVaultEntry(entry.id)
                            vaultTick++
                        }) { Text("Remove") }
                    }
                }
                TextButton(onClick = {
                    viewModel.clearClipboardVault()
                    vaultTick++
                }) { Text("Clear vault") }
            }

            SettingDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SMS signature",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = if (viewModel.smsSignatureEnabled && viewModel.smsSignature.isNotBlank())
                            viewModel.smsSignature
                        else
                            "Append a name/number to outgoing SMS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = { showSignatureDialog = true }) {
                    Text("Edit")
                }
            }
        }
    }

    if (showSignatureDialog) {
        var signature by remember { mutableStateOf(viewModel.smsSignature) }
        var enabled by remember { mutableStateOf(viewModel.smsSignatureEnabled) }
        AlertDialog(
            onDismissRequest = { showSignatureDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("SMS signature") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Add signature to outgoing SMS", modifier = Modifier.weight(1f))
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    OutlinedTextField(
                        value = signature,
                        onValueChange = { signature = it },
                        label = { Text("Signature text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Stored encrypted on this phone. Applied only to messages Tela sends.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateSmsSignature(enabled, signature)
                    showSignatureDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSignatureDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SecuritySection(
    viewModel: TelaViewModel,
    onEnablePin: () -> Unit,
    onChangePin: () -> Unit,
    onDisablePin: () -> Unit,
    onManageSenders: () -> Unit,
    requestSensitive: (String, String, () -> Unit) -> Unit = { _, _, action -> action() },
) {
    val scheme = MaterialTheme.colorScheme
    val lockOn = viewModel.appLockEnabled
    var showRotateKeysDialog by remember { mutableStateOf(false) }
    var rotatingKeys by remember { mutableStateOf(false) }
    Column {
        SettingsSectionTitle("Privacy & security")
        SettingsCard {
            InfoRow(
                icon = Icons.Rounded.Fingerprint,
                title = "App lock",
                subtitle = if (lockOn) {
                    "Tela asks for your PIN or your phone's screen lock before showing messages. Screenshots and recents previews are blocked while lock is on."
                } else {
                    "Protect Tela with a 4–6 digit PIN, with an optional unlock through your phone's own screen lock."
                },
                pillText = if (lockOn) "On" else "Off",
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (lockOn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(onClick = { viewModel.lockNow() }) {
                        Text("Lock now")
                    }
                    TextButton(onClick = onChangePin) {
                        Text("Change PIN")
                    }
                    TextButton(onClick = onDisablePin) {
                        Text("Turn off")
                    }
                }
            } else {
                Button(
                    onClick = onEnablePin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Set up PIN lock", style = MaterialTheme.typography.labelLarge)
                }
            }
            SettingDivider()
            Text(
                text = "Auto-lock after leaving Tela",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (lockOn) {
                    "Lock when Tela goes to the background after this delay."
                } else {
                    "Available once app lock is on."
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Instant", 1 to "1 min", 5 to "5 min", 15 to "15 min").forEach { (minutes, label) ->
                    SettingChip(
                        label = label,
                        selected = viewModel.autoLockMinutes == minutes,
                        enabled = lockOn,
                        onClick = { viewModel.updateAutoLockMinutes(minutes) },
                    )
                }
            }
            if (lockOn) {
                SettingDivider()
                ToggleRow(
                    icon = Icons.Rounded.Lock,
                    title = "Lock on minimize",
                    subtitle = "Lock Tela the moment you leave it, instead of waiting for the delay above.",
                    checked = viewModel.lockOnMinimize,
                    onCheckedChange = viewModel::updateLockOnMinimize,
                )
                SettingDivider()
                ToggleRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Lock when a notification opens Tela",
                    subtitle = "Ask for your PIN when you tap a message notification from outside Tela.",
                    checked = viewModel.lockOnNotificationOpen,
                    onCheckedChange = viewModel::updateLockOnNotificationOpen,
                )
            }
            SettingDivider()
            if (lockOn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = { viewModel.emergencyLock() },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(Icons.Rounded.Power, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Emergency lock", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Immediately locks Tela, closes the open conversation, and clears the clipboard as a best-effort privacy measure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                SettingDivider()
            }
            ToggleRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Clipboard OTP guard",
                subtitle = "Clear copied one-time codes from the clipboard after a short delay.",
                checked = viewModel.clipboardGuardEnabled,
                onCheckedChange = viewModel::updateClipboardGuardEnabled,
            )
            if (viewModel.clipboardGuardEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15 to "15s", 30 to "30s", 60 to "1 min", 120 to "2 min").forEach { (seconds, label) ->
                        SettingChip(
                            label = label,
                            selected = viewModel.clipboardGuardSeconds == seconds,
                            onClick = { viewModel.updateClipboardGuardSeconds(seconds) },
                        )
                    }
                }
            }
            SettingDivider()
            ToggleRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Clear copied message text",
                subtitle = "Clear message text you copy from a conversation after the same delay.",
                checked = viewModel.clearMessageClipboard,
                onCheckedChange = viewModel::updateClearMessageClipboard,
            )
            SettingDivider()
            ToggleRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Clear clipboard when leaving Tela",
                subtitle = "Best-effort: empties the system clipboard each time you background or close Tela.",
                checked = viewModel.clearClipboardOnExit,
                onCheckedChange = viewModel::updateClearClipboardOnExit,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { viewModel.clearClipboardNow() }) {
                    Text("Clear clipboard now")
                }
            }
            SettingDivider()
            InfoRow(
                icon = Icons.Rounded.Security,
                title = "Tela Vault encryption",
                subtitle = "Blocked and trusted senders, drafts, thread preferences, Shield learning, your PIN hash and Clean Slate backups are encrypted at rest with Android Keystore AES-256-GCM. Your SMS history stays in Android's system Telephony store, which Tela does not encrypt.",
                pillText = "Active",
            )
            SettingDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Vault key rotation",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = if (viewModel.lastKeyRotationMs > 0L) {
                            "Re-encrypt every stored value and device-bound backup under a fresh Keystore key. " +
                                "Last rotated: ${formatRotationTime(viewModel.lastKeyRotationMs)}."
                        } else {
                            "Re-encrypt every stored value and device-bound backup under a fresh Keystore key."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = {
                        requestSensitive(
                            "Rotate vault keys",
                            "Confirm it is you before rotating Tela's encryption keys.",
                        ) { showRotateKeysDialog = true }
                    },
                ) {
                    Text("Rotate")
                }
            }
            SettingDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Failed unlock attempts",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = if (viewModel.failedUnlockLog.total == 0) {
                            "No failed unlock attempts are recorded on this phone."
                        } else {
                            "${viewModel.failedUnlockLog.total} failed attempt${if (viewModel.failedUnlockLog.total == 1) "" else "s"} recorded locally. Only counts and times are kept, never what was typed."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (viewModel.failedUnlockLog.total > 0) {
                    TextButton(onClick = { viewModel.clearFailedUnlockLog() }) {
                        Text("Clear")
                    }
                }
            }
            SettingDivider()
            CardNote(
                "Blocked senders: ${viewModel.blockedSenderCount}  •  Trusted senders: ${viewModel.trustedSenderCount}.\n" +
                    "Blocked senders are dropped on arrival and hidden from the inbox. Trusted senders are never flagged as spam or fraud.",
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onManageSenders,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Manage blocked & trusted senders", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showRotateKeysDialog) {
        AlertDialog(
            onDismissRequest = { if (!rotatingKeys) showRotateKeysDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Rotate vault keys?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tela will re-encrypt every value in its encrypted store, and every " +
                            "device-bound backup saved inside the app, under a fresh Android Keystore key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Backups you exported outside the app without a passphrase will stop " +
                            "opening after rotation. Passphrase-protected backups are unaffected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "If anything cannot be read, nothing is changed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !rotatingKeys,
                    onClick = {
                        rotatingKeys = true
                        viewModel.rotateVaultKeys { ok, message ->
                            rotatingKeys = false
                            showRotateKeysDialog = false
                            viewModel.showNotice(message)
                        }
                    },
                ) {
                    Text(if (rotatingKeys) "Rotating..." else "Rotate keys")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !rotatingKeys,
                    onClick = { showRotateKeysDialog = false },
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

private fun formatRotationTime(epochMs: Long): String = runCatching {
    java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault())
        .format(java.util.Date(epochMs))
}.getOrDefault("recently")

@Composable
private fun FlowSection(viewModel: TelaViewModel) {
    val scheme = MaterialTheme.colorScheme
    Column {
        SettingsSectionTitle("Tela Flow")
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(icon = Icons.Rounded.Schedule)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-delete OTP messages",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Delete verification codes from the inbox after a delay, so old OTPs do not pile up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Off", 5 to "5 min", 15 to "15 min").forEach { (minutes, label) ->
                    SettingChip(
                        label = label,
                        selected = viewModel.autoDeleteOtpMinutes == minutes,
                        onClick = { viewModel.updateAutoDeleteOtpMinutes(minutes) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(30 to "30 min", 60 to "60 min").forEach { (minutes, label) ->
                    SettingChip(
                        label = label,
                        selected = viewModel.autoDeleteOtpMinutes == minutes,
                        onClick = { viewModel.updateAutoDeleteOtpMinutes(minutes) },
                    )
                }
            }
            SettingDivider()
            ToggleRow(
                icon = Icons.Rounded.Notifications,
                title = "Quiet hours",
                subtitle = "Silence message notifications during the hours you choose. Messages are still saved, and trusted senders still alert.",
                checked = viewModel.quietHoursEnabled,
                onCheckedChange = viewModel::updateQuietHoursEnabled,
            )
            if (viewModel.quietHoursEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                HourStepperRow(
                    label = "Starts",
                    hour = viewModel.quietStartHour,
                    onDecrease = { viewModel.updateQuietStartHour(viewModel.quietStartHour - 1) },
                    onIncrease = { viewModel.updateQuietStartHour(viewModel.quietStartHour + 1) },
                )
                Spacer(modifier = Modifier.height(8.dp))
                HourStepperRow(
                    label = "Ends",
                    hour = viewModel.quietEndHour,
                    onDecrease = { viewModel.updateQuietEndHour(viewModel.quietEndHour - 1) },
                    onIncrease = { viewModel.updateQuietEndHour(viewModel.quietEndHour + 1) },
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            ToggleRow(
                icon = Icons.Rounded.NotificationsOff,
                title = "National holiday mode",
                subtitle = "Silence all message notifications on India's national holidays: Republic Day (26 Jan), " +
                    "Independence Day (15 Aug) and Gandhi Jayanti (2 Oct). Trusted senders still alert and SMS are " +
                    "still saved. Off by default; only fixed-date national holidays are used, never guessed festivals.",
                checked = viewModel.quietHolidaysEnabled,
                onCheckedChange = viewModel::updateQuietHolidaysEnabled,
            )
            Spacer(modifier = Modifier.height(10.dp))
            CardNote(
                "Tela Flow runs on this phone only. OTP cleanup uses Android alarms, which can be delayed by Doze " +
                    "or reset after a reboot; deleting an OTP never affects the message already received by other apps. " +
                    "Notification actions (Mark read, Delete, Not spam) let you triage from the shade.",
            )
        }
    }
}

@Composable
internal fun HourStepperRow(
    label: String,
    hour: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = QuietHours.formatHour(hour),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        TextButton(onClick = onDecrease) { Text("−1h") }
        TextButton(onClick = onIncrease) { Text("+1h") }
    }
}

@Composable
internal fun SettingChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@Composable
private fun PinSetupDialog(
    mode: PinDialog,
    viewModel: TelaViewModel,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val result = when (mode) {
            PinDialog.ENABLE -> viewModel.enableAppLock(newPin, confirmPin)
            PinDialog.CHANGE -> viewModel.changeAppLockPin(currentPin, newPin, confirmPin)
            PinDialog.DISABLE -> viewModel.disableAppLock(currentPin)
        }
        if (result == null) onDismiss() else error = result
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = when (mode) {
                    PinDialog.ENABLE -> "Set up app lock"
                    PinDialog.CHANGE -> "Change PIN"
                    PinDialog.DISABLE -> "Turn off app lock"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = when (mode) {
                        PinDialog.ENABLE -> "Choose a 4–6 digit PIN. It is stored only as a salted PBKDF2 hash inside Tela's encrypted vault."
                        PinDialog.CHANGE -> "Confirm your current PIN, then choose a new 4–6 digit PIN."
                        PinDialog.DISABLE -> "Enter your current PIN to remove the lock. Encrypted local data stays encrypted."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                if (mode != PinDialog.ENABLE) {
                    PinField(value = currentPin, onValueChange = { currentPin = it }, label = "Current PIN")
                }
                if (mode != PinDialog.DISABLE) {
                    PinField(value = newPin, onValueChange = { newPin = it }, label = "New PIN")
                    PinField(value = confirmPin, onValueChange = { confirmPin = it }, label = "Confirm new PIN")
                }
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }) {
                Text(
                    text = when (mode) {
                        PinDialog.ENABLE -> "Enable lock"
                        PinDialog.CHANGE -> "Save PIN"
                        PinDialog.DISABLE -> "Turn off"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (mode == PinDialog.DISABLE) scheme.error else scheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter(Char::isDigit).take(6)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        shape = RoundedCornerShape(14.dp),
    )
}

@Composable
private fun SenderManagerDialog(
    viewModel: TelaViewModel,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val blockedCount = viewModel.blockedSenderCount
    val trustedCount = viewModel.trustedSenderCount
    val blocked = remember(blockedCount) { viewModel.blockedSenders() }
    val trusted = remember(trustedCount) { viewModel.trustedSenders() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Blocked & trusted senders",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Blocked senders (${blocked.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                if (blocked.isEmpty()) {
                    Text(
                        text = "No blocked senders. Block a sender from a conversation to drop their SMS on arrival.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    blocked.forEach { address ->
                        SenderRow(address = address, actionLabel = "Unblock") {
                            viewModel.removeBlockedSender(address)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Trusted senders (${trusted.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                if (trusted.isEmpty()) {
                    Text(
                        text = "No trusted senders. Messages Shield flags can be marked \"Not spam\" from the conversation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    trusted.forEach { address ->
                        SenderRow(address = address, actionLabel = "Remove") {
                            viewModel.removeTrustedSender(address)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                CardNote("Both lists are encrypted on this device with Android Keystore AES-256-GCM.")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

@Composable
private fun SenderRow(
    address: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = address,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(6.dp))
        TextButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun CleanSlateCard(
    conversationCount: Int,
    messageCount: Int,
    lastBackupLabel: String?,
    onDeleteAll: () -> Unit,
    onResetApp: () -> Unit,
    onRestoreBackup: () -> Unit,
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
                text = "Clean Slate permanently deletes every SMS and MMS from Android's Telephony store, or resets the whole app. " +
                    "It skips the Trash above and cannot be undone. You can save an AES-256-GCM encrypted backup first.",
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
                        text = "Last encrypted backup: $lastBackupLabel (app storage)",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            if (lastBackupLabel != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRestoreBackup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restore latest backup", style = MaterialTheme.typography.labelLarge)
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
    onConfirm: (CleanSlateScope, Boolean, String?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var scopeChoice by remember(initialScope) { mutableStateOf(initialScope) }
    var backupFirst by remember { mutableStateOf(true) }
    var protectBackup by remember { mutableStateOf(false) }
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var confirmText by remember { mutableStateOf("") }
    val confirmed = confirmText == "DELETE"
    val passphraseReady = !backupFirst || !protectBackup ||
        (passphrase.length >= 6 && passphrase == confirmPassphrase)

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
                        CleanSlateScope.OTP_MESSAGES ->
                            "Verification-code messages will be erased. Other messages stay."
                        CleanSlateScope.SPAM_AND_OFFERS ->
                            "Spam, fraud and promotional messages will be erased. Personal, OTP and transaction messages stay."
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
                            text = "Writes an AES-256-GCM encrypted snapshot to Tela's app storage before deleting. Restorable only from this phone's Keystore. If the backup fails, nothing is deleted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                if (backupFirst) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { protectBackup = !protectBackup }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = protectBackup,
                            onCheckedChange = null,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "Protect backup with a passphrase (optional)",
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "Uses PBKDF2 + AES-256-GCM instead of this phone's Keystore key. You will need the passphrase to restore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (protectBackup) {
                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Backup passphrase") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        OutlinedTextField(
                            value = confirmPassphrase,
                            onValueChange = { confirmPassphrase = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Confirm passphrase") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        if (passphrase.isNotEmpty() && passphrase.length < 6) {
                            Text(
                                text = "Use at least 6 characters for the backup passphrase.",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.error,
                            )
                        } else if (confirmPassphrase.isNotEmpty() && passphrase != confirmPassphrase) {
                            Text(
                                text = "Passphrases do not match.",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.error,
                            )
                        }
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
                onClick = {
                    onConfirm(
                        scopeChoice,
                        backupFirst,
                        if (backupFirst && protectBackup) passphrase else null,
                    )
                },
                enabled = confirmed && passphraseReady,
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

@Composable
private fun QuickRepliesCard(viewModel: TelaViewModel) {
    val scheme = MaterialTheme.colorScheme
    val replies = viewModel.quickReplies
    var draftText by remember { mutableStateOf("") }
    Column {
        SettingsSectionTitle("Quick replies")
        SettingsCard {
            Text(
                text = "Your own one-tap phrases for the conversation composer. Stored encrypted on this " +
                    "phone. Up to ${QuickReplyStore.MAX_REPLIES} replies of ${QuickReplyStore.MAX_TEXT_LENGTH} characters.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                lineHeight = 18.sp,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { if (it.length <= QuickReplyStore.MAX_TEXT_LENGTH) draftText = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Add a quick reply") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (viewModel.addQuickReply(draftText)) draftText = ""
                    },
                    enabled = draftText.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Add")
                }
            }
            if (replies.isEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "No quick replies yet. Add one above, then tap Quick replies in any conversation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                replies.forEach { reply ->
                    SettingDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = reply.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = { viewModel.removeQuickReply(reply.id) }) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenshotProtectionCard(
    viewModel: TelaViewModel,
    showTitle: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val securedCount = viewModel.securedThreadIdSet().size
    Column {
        if (showTitle) SettingsSectionTitle("Screenshot protection")
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(icon = Icons.Rounded.Lock)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (securedCount == 0) {
                            "No conversations protected"
                        } else {
                            "$securedCount conversation${if (securedCount == 1) "" else "s"} protected"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Blocks screenshots and screen recording while a protected conversation is open. " +
                            "On Android 12+ it also hides the conversation in the recent-apps preview.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { viewModel.applyScreenshotProtection(setOf(TelaCategory.OTP), true) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Text("OTP", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.applyScreenshotProtection(setOf(TelaCategory.TRANSACTIONS), true) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Text("Transactions", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        viewModel.applyScreenshotProtection(setOf(TelaCategory.SPAM, TelaCategory.FRAUD), true)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Text("Spam & fraud", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.applyScreenshotProtection(null, true) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Text("All chats", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Protection is per conversation; each chat can also be toggled from its menu.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (securedCount > 0) {
                    TextButton(onClick = { viewModel.applyScreenshotProtection(null, false) }) {
                        Text("Turn off all")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduledBackupCard(
    viewModel: TelaViewModel,
    showTitle: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val days = viewModel.scheduledBackupDays
    val backupCount = viewModel.backupFileCount()
    val lastRun = viewModel.scheduledBackupLastRunLabel()
    var runMessage by remember { mutableStateOf<String?>(null) }
    val intervals = listOf(
        0 to "Off",
        ScheduledBackup.INTERVAL_7_DAYS to "7 days",
        ScheduledBackup.INTERVAL_14_DAYS to "14 days",
        ScheduledBackup.INTERVAL_30_DAYS to "30 days",
    )
    Column {
        if (showTitle) SettingsSectionTitle("Scheduled backups")
        SettingsCard {
            Text(
                text = "On a schedule, Tela saves a device-key encrypted backup of your conversations to this " +
                    "phone's app storage and keeps the newest ${ScheduledBackup.KEEP_COUNT}. Timing is inexact " +
                    "and catches up when you open Tela. Nothing leaves the phone.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                lineHeight = 18.sp,
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(intervals.size) { index ->
                    val (value, label) = intervals[index]
                    val selected = days == value
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.updateScheduledBackupDays(value) },
                        label = { Text(label, maxLines = 1) },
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
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = buildString {
                    append("$backupCount encrypted backup${if (backupCount == 1) "" else "s"} on this phone")
                    if (lastRun != null) append("  •  Last run $lastRun")
                },
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            val message = runMessage
            if (message != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    viewModel.runBackupNow { _, resultMessage -> runMessage = resultMessage }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Back up now", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(modifier = Modifier.height(10.dp))
            CardNote(
                "Scheduled backups are encrypted with this phone's key (no passphrase). To move a backup to a " +
                    "new phone, use Export above with a passphrase. Automatic copies beyond " +
                    "${ScheduledBackup.KEEP_COUNT} are deleted.",
            )
        }
    }
}

@Composable
private fun SecurityHealthCard(
    viewModel: TelaViewModel,
    onEnableAppLock: () -> Unit,
    showTitle: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val checks = viewModel.securityChecks()
    val okCount = checks.count { it.ok }
    val score = if (checks.isEmpty()) 0 else (okCount * 100) / checks.size
    Column {
        if (showTitle) SettingsSectionTitle("Security health")
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(icon = Icons.Rounded.Security)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$okCount of ${checks.size} protections on",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "A snapshot of your privacy posture. Everything here stays on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    text = "$score%",
                    container = if (score >= 80) scheme.tertiaryContainer else scheme.errorContainer,
                    content = if (score >= 80) scheme.onTertiaryContainer else scheme.onErrorContainer,
                )
            }
            SettingDivider()
            checks.forEach { check ->
                SecurityCheckRow(
                    check = check,
                    onFix = {
                        when (check.title) {
                            "App lock" -> onEnableAppLock()
                            "Lock on minimize" -> viewModel.updateLockOnMinimize(true)
                            "Hide notification content" -> viewModel.updateHideNotificationContent(true)
                            "Hide OTP on lock screen" -> viewModel.updateHideOtpOnLockScreen(true)
                            "Notification previews" -> viewModel.updateHideNotificationContent(true)
                            "Clipboard OTP guard" -> viewModel.updateClipboardGuardEnabled(true)
                            "Clear clipboard on leave" -> viewModel.updateClearClipboardOnExit(true)
                            "Tela Shield" -> viewModel.updateShieldEnabled(true)
                            "Screenshot protection" ->
                                viewModel.applyScreenshotProtection(
                                    setOf(TelaCategory.OTP, TelaCategory.TRANSACTIONS),
                                    true,
                                )
                        }
                    },
                )
                SettingDivider()
            }
        }
    }
}

@Composable
private fun SecurityCheckRow(
    check: TelaViewModel.SecurityCheck,
    onFix: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (check.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            contentDescription = null,
            tint = if (check.ok) scheme.tertiary else scheme.error,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = check.title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Text(
                text = check.detail,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        if (!check.ok && check.fixLabel != null) {
            TextButton(onClick = onFix) { Text(check.fixLabel) }
        }
    }
}

@Composable
private fun BackupCard(
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column {
        SettingsSectionTitle("Backup & restore")
        SettingsCard {
            Text(
                text = "Save an encrypted copy of your conversations to a file you control, or restore from one. Backups use AES-256-GCM.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                lineHeight = 18.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onExport,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onImport,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            CardNote("Exporting without a passphrase creates a backup bound to this phone. Add a passphrase to make it portable to another device — you will need it to import.")
        }
    }
}

@Composable
private fun ExportBackupDialog(
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var usePassphrase by remember { mutableStateOf(false) }
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    val tooShort = usePassphrase && passphrase.isNotEmpty() && passphrase.length < 6
    val mismatch = usePassphrase && passphrase.isNotEmpty() && passphrase != confirmPassphrase
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Export encrypted backup",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose where to save an AES-256-GCM encrypted copy of your conversations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { usePassphrase = !usePassphrase }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = usePassphrase, onCheckedChange = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "Protect with a passphrase",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "Makes the backup portable to another device. Leave off to bind it to this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                if (usePassphrase) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirm passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    if (tooShort) {
                        Text(
                            text = "Use at least 6 characters.",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.error,
                        )
                    } else if (mismatch) {
                        Text(
                            text = "Passphrases do not match.",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(if (usePassphrase && passphrase.length >= 6) passphrase else null) },
                enabled = !usePassphrase || (passphrase.length >= 6 && passphrase == confirmPassphrase),
            ) {
                Text("Choose file", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ImportBackupDialog(
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Import backup",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Restore messages from the selected encrypted file. If it was exported with a passphrase, enter it here. Leave blank for a backup made on this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Passphrase (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(passphrase.ifBlank { null }) }) {
                Text("Import", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun RestorePassphraseDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Restore encrypted backup",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This backup is protected with your passphrase. Enter it to decrypt and restore messages into the inbox.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Backup passphrase") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(passphrase) },
                enabled = passphrase.isNotEmpty(),
            ) {
                Text("Restore", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

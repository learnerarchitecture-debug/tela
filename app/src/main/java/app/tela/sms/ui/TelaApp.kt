package app.tela.sms.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import app.tela.sms.data.Conversation
import app.tela.sms.data.TelaTab
import app.tela.sms.security.PreviewMode
import app.tela.sms.ui.chat.ConversationScreen
import app.tela.sms.ui.inbox.InboxScreen
import app.tela.sms.ui.trash.TrashScreen
import app.tela.sms.ui.launch.TelaLaunchScreen
import app.tela.sms.ui.ledger.LedgerScreen
import app.tela.sms.ui.onboarding.OnboardingScreen
import app.tela.sms.ui.security.AppLockScreen
import app.tela.sms.ui.security.findFragmentActivity
import app.tela.sms.ui.settings.SettingsScreen
import app.tela.sms.ui.shield.ShieldScreen
import app.tela.sms.telephony.TelephonyRepository
import app.tela.sms.ui.theme.LocalTelaDarkTheme
import app.tela.sms.ui.theme.TelaTheme
import app.tela.sms.ui.updates.UpdatePromptDialog
import app.tela.sms.ui.updates.WhatsNewDialog
import app.tela.sms.updates.UpdateState

@Composable
fun TelaRoot(viewModel: TelaViewModel = viewModel()) {
    var showLaunch by rememberSaveable { mutableStateOf(true) }

    val launchOverlayVisible = showLaunch

    // Respect the system "Remove animations" accessibility setting: the launch
    // fade and screen transitions become instant when it is on.
    val launchContext = LocalContext.current
    val reducedMotion = remember(launchContext) { TelaMotion.animationsDisabled(launchContext) }

    LaunchedEffect(viewModel.hasOnboarded) {
        if (viewModel.hasOnboarded) {
            runCatching { viewModel.checkWhatsNew() }
            runCatching { viewModel.autoCheckForUpdates() }
        }
    }

    // Belt-and-braces: even if the launch animation is interrupted or skipped,
    // the overlay can never stay on top and block taps on the setup buttons.
    LaunchedEffect(launchOverlayVisible) {
        if (launchOverlayVisible) {
            delay(4500)
            showLaunch = false
        }
    }

    LifecycleResumeEffect(viewModel) {
        runCatching { viewModel.onAppResume() }
        onPauseOrDispose { }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) runCatching { viewModel.onAppBackground() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    TelaTheme(themeMode = viewModel.themeMode, dynamicColor = viewModel.dynamicColorEnabled) {
        val darkTheme = LocalTelaDarkTheme.current
        val view = LocalView.current
        val activeSecured = viewModel.conversations
            .firstOrNull { it.id == viewModel.activeConversationId }
            ?.let { viewModel.isConversationSecured(it) } ?: false
        // Conversations whose notification preview is set to "hidden" also block
        // recents/screenshot previews while they are open.
        val activePreviewHidden = viewModel.conversations
            .firstOrNull { it.id == viewModel.activeConversationId }
            ?.threadId
            ?.let { viewModel.threadPreviewMode(it) == PreviewMode.HIDDEN } ?: false

        // Light icons on the dark launch screen; theme-aware icons everywhere else.
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val lightIcons = showLaunch || darkTheme
            controller.isAppearanceLightStatusBars = !lightIcons
            controller.isAppearanceLightNavigationBars = !lightIcons
        }

        // App lock: block screenshots/recents previews and obscured-window taps while locked.
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            if (viewModel.appLockEnabled || activeSecured || activePreviewHidden) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            window.decorView.filterTouchesWhenObscured = viewModel.appLockEnabled || viewModel.isLocked
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            when {
                !viewModel.hasOnboarded -> OnboardingScreen(onFinish = viewModel::completeOnboarding)
                viewModel.isLocked -> AppLockScreen(viewModel)
                else -> TelaMain(viewModel)
            }

            // Launch overlay fades out to reveal onboarding or the inbox.
            AnimatedVisibility(
                visible = showLaunch,
                enter = EnterTransition.None,
                exit = if (reducedMotion) {
                    ExitTransition.None
                } else {
                    fadeOut(animationSpec = tween(420))
                },
            ) {
                TelaLaunchScreen(onFinished = { showLaunch = false })
            }

            // Update dialogs wait for the launch overlay and the app lock, so they
            // never cover onboarding or expose update details on a locked screen.
            if (!showLaunch && viewModel.hasOnboarded && !viewModel.isLocked) {
                val whatsNewVersion = viewModel.whatsNewVersion
                val whatsNewNotes = viewModel.whatsNewNotes
                if (whatsNewVersion != null && whatsNewNotes != null) {
                    WhatsNewDialog(
                        version = whatsNewVersion,
                        notes = whatsNewNotes,
                        onDismiss = viewModel::dismissWhatsNew,
                    )
                } else {
                    val promptRelease = viewModel.updatePromptRelease()
                    if (promptRelease != null) {
                        val state = viewModel.updateState
                        UpdatePromptDialog(
                            state = state,
                            release = promptRelease,
                            waitingForWifi = viewModel.updateWaitingForWifi,
                            onUpdate = viewModel::downloadUpdate,
                            onPause = viewModel::pauseUpdateDownload,
                            onResume = viewModel::resumeUpdateDownload,
                            onCancelDownload = viewModel::cancelUpdateDownload,
                            onInstall = viewModel::installUpdate,
                            onSkip = { viewModel.skipUpdate(promptRelease.tagName) },
                            onRemindLater = { viewModel.remindUpdateLater(promptRelease.tagName) },
                            onDismiss = {
                                if (state is UpdateState.Downloading || state is UpdateState.Paused) {
                                    viewModel.hideUpdatePromptForNow()
                                } else {
                                    viewModel.remindUpdateLater(promptRelease.tagName)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private const val TRASH_SCREEN_KEY = "__tela_trash__"

@Composable
private fun TelaMain(viewModel: TelaViewModel) {
    val smsActions = rememberSmsSetupActions(viewModel)
    val activeScreen = viewModel.activeConversationId
        ?: if (viewModel.showTrashScreen) TRASH_SCREEN_KEY else null
    // With "Remove animations" on, opening or closing a conversation is instant.
    val mainContext = LocalContext.current
    val reducedMotion = remember(mainContext) { TelaMotion.animationsDisabled(mainContext) }
    AnimatedContent(
        targetState = activeScreen,
        transitionSpec = {
            when {
                reducedMotion -> EnterTransition.None togetherWith ExitTransition.None
                targetState != null ->
                    (slideInHorizontally(animationSpec = tween(300)) { it / 3 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(300)) { -it / 8 } + fadeOut(tween(220)))
                else ->
                    (slideInHorizontally(animationSpec = tween(300)) { -it / 4 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(300)) { it / 3 } + fadeOut(tween(220)))
            }
        },
        label = "tela_main_navigation",
    ) { activeId ->
        if (activeId == TRASH_SCREEN_KEY) {
            TrashScreen(viewModel = viewModel, onBack = viewModel::closeTrash)
        } else if (activeId != null) {
            val conversation = viewModel.conversations.firstOrNull { it.id == activeId }
            if (conversation == null) {
                LaunchedEffect(activeId) { viewModel.closeConversation() }
            } else if (viewModel.isCategoryLocked(conversation.category)) {
                CategoryLockGate(
                    conversation = conversation,
                    viewModel = viewModel,
                    onBack = viewModel::closeConversation,
                )
            } else {
                ConversationScreen(
                    conversation = conversation,
                    onBack = viewModel::closeConversation,
                    onSend = { text, attachments -> viewModel.sendMessage(text, attachments) },
                    onTrustSender = { viewModel.trustSender(conversation.id) },
                    onBlockSender = { viewModel.blockSender(conversation.id) },
                    draftPrefill = viewModel.pendingDraft,
                    onDraftPrefillConsumed = viewModel::consumePendingDraft,
                    notice = viewModel.actionNotice,
                    onNoticeShown = viewModel::clearActionNotice,
                    initialDraft = viewModel.savedDraft(conversation.address),
                    onDraftChanged = { draft -> viewModel.saveDraft(conversation.address, draft) },
                    onRetryMessage = viewModel::retryMessage,
                    onTogglePin = { viewModel.togglePinConversation(conversation.id) },
                    onToggleMute = { viewModel.toggleMuteConversation(conversation.id) },
                    isMuted = viewModel.isConversationMuted(conversation),
                    isSecured = viewModel.isConversationSecured(conversation),
                    onToggleSecure = { viewModel.toggleSecureConversation(conversation.id) },
                    isHidden = viewModel.isThreadHidden(conversation.threadId),
                    onToggleHidden = conversation.threadId?.let { threadId ->
                        { viewModel.toggleHiddenThread(threadId) }
                    },
                    onOtpCopied = { code -> viewModel.onOtpCopied(code) },
                    onMessageTextCopied = { viewModel.onMessageTextCopied() },
                    notificationPreviewMode = viewModel.threadPreviewMode(conversation.threadId),
                    onNotificationPreviewModeChange = { mode ->
                        viewModel.setThreadPreviewMode(conversation.threadId, mode)
                    },
                    isArchived = viewModel.isConversationArchived(conversation),
                    onToggleArchive = { viewModel.toggleArchiveConversation(conversation.id) },
                    contactDnd = viewModel.contactDnd(conversation.address),
                    onSaveContactDnd = { dnd -> viewModel.setContactDnd(conversation.address, dnd) },
                    templates = viewModel.templates,
                    scheduledCount = viewModel.pendingScheduledCountFor(conversation.address),
                    onSchedule = { body, atEpochMs, repeat ->
                        viewModel.scheduleMessage(
                            address = conversation.address,
                            body = body,
                            atEpochMs = atEpochMs,
                            subscriptionId = conversation.subscriptionId,
                            repeat = repeat,
                        )
                    },
                    activeSims = runCatching {
                        TelephonyRepository.activeSims(viewModel.getApplication<android.app.Application>())
                    }.getOrDefault(emptyList()),
                    contactSim = viewModel.contactSim(conversation.address),
                    isTrustedSender = viewModel.isSenderTrusted(conversation.address),
                    senderReputation = viewModel.senderReputation(conversation.address),
                    onSetContactSim = { subId -> viewModel.setContactSim(conversation.address, subId) },
                    onClearContactSim = { viewModel.clearContactSim(conversation.address) },
                    fraudReport = viewModel.fraudReport(conversation.id),
                    reminders = viewModel.remindersForThread(conversation.threadId),
                    onAddReminder = { label, remindAtEpochMs ->
                        viewModel.addReminder(
                            threadId = conversation.threadId ?: 0L,
                            label = label,
                            remindAtEpochMs = remindAtEpochMs,
                        )
                    },
                    onDeleteReminder = { id -> viewModel.deleteReminder(id) },
                    starredMessageIds = viewModel.starredMessageIds,
                    onSetMessagesStarred = { ids, starred -> viewModel.setMessagesStarred(ids, starred) },
                    onForwardMessage = { body -> viewModel.forwardMessage(body) },
                    onDeleteMessages = { ids -> viewModel.deleteMessages(ids) },
                    canUndoTrash = viewModel.canUndoTrash,
                    onUndoTrash = viewModel::undoLastTrash,
                    quickReplies = viewModel.quickReplies,
                    exportThreadFileName = { json -> viewModel.exportThreadFileName(conversation.id, json) },
                    onExportThread = { uri, json, redactOtp, onResult ->
                        viewModel.exportThread(uri, conversation.id, json, redactOtp, onResult)
                    },
                    fraudEvidenceFileName = { viewModel.fraudEvidenceFileName(conversation.id) },
                    fraudEvidenceText = { viewModel.fraudEvidenceText(conversation.id) },
                    onExportFraudEvidence = { uri, onResult ->
                        viewModel.exportFraudEvidence(uri, conversation.id, onResult)
                    },
                )
            }
        } else {
            MainTabs(viewModel = viewModel, smsActions = smsActions)
        }
    }
}

/**
 * Per-category lock gate: asks for the app-lock PIN before showing a conversation
 * whose category is locked in Settings. Unlocking lasts for this app session only.
 */
@Composable
private fun CategoryLockGate(
    conversation: Conversation,
    viewModel: TelaViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val scheme = MaterialTheme.colorScheme
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "${conversation.category.label} conversations are locked",
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Enter your Tela app-lock PIN to open this conversation. The unlock lasts until Tela locks again.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { value ->
                    pin = value.filter(Char::isDigit).take(8)
                    error = null
                },
                label = { Text("App-lock PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                )
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    if (viewModel.unlockCategory(conversation.category, pin)) {
                        pin = ""
                        error = null
                    } else {
                        error = "Incorrect PIN."
                        pin = ""
                    }
                },
                enabled = pin.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Unlock conversation")
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onBack) {
                Text("Back to messages")
            }
        }
    }
}

/**
 * Ledger privacy gate: asks for the app-lock PIN (or fingerprint/face when the
 * phone supports it) before showing Ledger transactions. The unlock lasts until
 * Tela locks again.
 */
@Composable
private fun LedgerLockGate(viewModel: TelaViewModel) {
    val scheme = MaterialTheme.colorScheme
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val canUseBiometric = remember(context) {
        BiometricManager.from(context)
            .canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK,
            ) == BiometricManager.BIOMETRIC_SUCCESS
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Ledger is locked",
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Enter your Tela app-lock PIN to see your transactions. The unlock lasts until Tela locks again.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { value ->
                    pin = value.filter(Char::isDigit).take(8)
                    error = null
                },
                label = { Text("App-lock PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                )
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    if (viewModel.unlockLedger(pin)) {
                        pin = ""
                        error = null
                    } else {
                        error = "Incorrect PIN."
                        pin = ""
                    }
                },
                enabled = pin.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Unlock Ledger")
            }
            if (canUseBiometric && activity != null) {
                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = {
                        val prompt = BiometricPrompt(
                            activity,
                            ContextCompat.getMainExecutor(activity),
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(
                                    result: BiometricPrompt.AuthenticationResult,
                                ) {
                                    viewModel.unlockLedgerWithCredential()
                                }

                                override fun onAuthenticationError(
                                    errorCode: Int,
                                    errString: CharSequence,
                                ) {
                                    error = errString.toString()
                                }

                                override fun onAuthenticationFailed() {
                                    viewModel.reportBiometricFailure()
                                    error = "Fingerprint or face not recognised."
                                }
                            },
                        )
                        prompt.authenticate(
                            BiometricPrompt.PromptInfo.Builder()
                                .setTitle("Unlock Ledger")
                                .setSubtitle("Use your fingerprint or face to open the Ledger")
                                .setNegativeButtonText("Use PIN")
                                .setAllowedAuthenticators(
                                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                        BiometricManager.Authenticators.BIOMETRIC_WEAK,
                                )
                                .build(),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Use fingerprint / face")
                }
            }
        }
    }
}

@Composable
private fun MainTabs(
    viewModel: TelaViewModel,
    smsActions: SmsSetupActions,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val notice = viewModel.actionNotice
    LaunchedEffect(notice) {
        if (notice != null) {
            val undoAvailable = viewModel.canUndoTrash
            viewModel.clearActionNotice()
            val result = snackbarHostState.showSnackbar(
                message = notice,
                actionLabel = if (undoAvailable) "Undo" else null,
                duration = if (undoAvailable) {
                    androidx.compose.material3.SnackbarDuration.Long
                } else {
                    androidx.compose.material3.SnackbarDuration.Short
                },
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                viewModel.undoLastTrash()
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            TelaNavigationBar(
                selected = viewModel.selectedTab,
                unreadMessages = viewModel.conversations.sumOf { it.unreadCount },
                onSelect = { viewModel.selectedTab = it },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (viewModel.selectedTab) {
                TelaTab.MESSAGES -> InboxScreen(viewModel = viewModel, smsActions = smsActions)
                TelaTab.SHIELD -> ShieldScreen(
                    viewModel = viewModel,
                    onOpenConversation = { id ->
                        viewModel.selectedTab = TelaTab.MESSAGES
                        viewModel.openConversation(id)
                    },
                )
                TelaTab.LEDGER -> if (viewModel.isLedgerLocked()) {
                    LedgerLockGate(viewModel = viewModel)
                } else {
                    LedgerScreen(viewModel = viewModel)
                }
                TelaTab.SETTINGS -> SettingsScreen(viewModel = viewModel, smsActions = smsActions)
            }
        }
    }
}

private data class TabSpec(val tab: TelaTab, val icon: ImageVector)

@Composable
private fun TelaNavigationBar(
    selected: TelaTab,
    unreadMessages: Int,
    onSelect: (TelaTab) -> Unit,
) {
    val tabs = listOf(
        TabSpec(TelaTab.MESSAGES, Icons.Rounded.Sms),
        TabSpec(TelaTab.SHIELD, Icons.Rounded.Shield),
        TabSpec(TelaTab.LEDGER, Icons.Rounded.AccountBalanceWallet),
        TabSpec(TelaTab.SETTINGS, Icons.Rounded.Settings),
    )
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            tabs.forEach { spec ->
                NavigationBarItem(
                    selected = selected == spec.tab,
                    onClick = { onSelect(spec.tab) },
                    icon = {
                        if (spec.tab == TelaTab.MESSAGES && unreadMessages > 0) {
                            BadgedBox(
                                badge = {
                                    Badge {
                                        Text(if (unreadMessages > 99) "99+" else unreadMessages.toString())
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = spec.tab.label,
                                )
                            }
                        } else {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.tab.label,
                            )
                        }
                    },
                    label = { Text(text = spec.tab.label) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

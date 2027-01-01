package app.tela.sms.ui.chat

import android.content.Intent
import android.graphics.Bitmap
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Quickreply
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.data.Conversation
import app.tela.sms.data.DeliveryState
import app.tela.sms.data.DetectedLink
import app.tela.sms.data.FraudReportBuilder
import app.tela.sms.data.LinkDetector
import app.tela.sms.data.LinkSafetyReport
import app.tela.sms.data.LinkShield
import app.tela.sms.data.LinkVerdict
import app.tela.sms.data.Message
import app.tela.sms.data.MessageAttachment
import app.tela.sms.data.MessageSelection
import app.tela.sms.data.OtpExtractor
import app.tela.sms.data.SelectionType
import app.tela.sms.data.SelectionDateRange
import app.tela.sms.data.permanentDeleteNote
import app.tela.sms.data.summarizeSelection
import app.tela.sms.data.SmsEncoder
import app.tela.sms.data.TelaCategory
import app.tela.sms.data.UpiPaymentGuard
import app.tela.sms.data.UpiPaymentWarning
import app.tela.sms.security.PreviewMode
import app.tela.sms.telephony.ConversationDateGroups
import app.tela.sms.telephony.MessageReminder
import app.tela.sms.telephony.MmsAttachmentPrep
import app.tela.sms.telephony.MmsParts
import app.tela.sms.telephony.QuickReply
import app.tela.sms.telephony.QuietHours
import app.tela.sms.telephony.ReminderPreset
import app.tela.sms.telephony.ReminderScheduler
import app.tela.sms.telephony.SenderOverrides
import app.tela.sms.telephony.SimInfo
import app.tela.sms.telephony.TelephonyFormatting
import app.tela.sms.telephony.automation.ContactDnd
import app.tela.sms.telephony.automation.MessageTemplate
import app.tela.sms.telephony.automation.ScheduledRepeat
import app.tela.sms.ui.components.CategoryBadge
import app.tela.sms.ui.components.FraudReportDialog
import app.tela.sms.ui.components.TelaAvatar
import app.tela.sms.ui.contact.ContactCardDialog
import app.tela.sms.ui.theme.CategoryTone
import app.tela.sms.ui.theme.LocalTelaDarkTheme
import app.tela.sms.ui.theme.categoryTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(
    conversation: Conversation,
    onBack: () -> Unit,
    onSend: (String, List<MmsAttachmentPrep.Pick>) -> Boolean,
    onTrustSender: () -> Unit,
    onBlockSender: () -> Unit,
    draftPrefill: String? = null,
    onDraftPrefillConsumed: () -> Unit = {},
    notice: String? = null,
    onNoticeShown: () -> Unit = {},
    initialDraft: String = "",
    onDraftChanged: (String) -> Unit = {},
    onRetryMessage: (String) -> Unit = {},
    onTogglePin: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    isMuted: Boolean = false,
    isSecured: Boolean = false,
    onToggleSecure: () -> Unit = {},
    isHidden: Boolean = false,
    onToggleHidden: (() -> Unit)? = null,
    onOtpCopied: (String) -> Unit = {},
    onMessageTextCopied: () -> Unit = {},
    notificationPreviewMode: PreviewMode = PreviewMode.DEFAULT,
    onNotificationPreviewModeChange: (PreviewMode) -> Unit = {},
    isArchived: Boolean = false,
    onToggleArchive: () -> Unit = {},
    contactDnd: ContactDnd? = null,
    onSaveContactDnd: (ContactDnd?) -> Unit = {},
    templates: List<MessageTemplate> = emptyList(),
    scheduledCount: Int = 0,
    onSchedule: (String, Long, ScheduledRepeat) -> Boolean = { _, _, _ -> false },
    activeSims: List<SimInfo> = emptyList(),
    contactSim: Int? = null,
    isTrustedSender: Boolean = false,
    senderReputation: app.tela.sms.telephony.SenderReputation? = null,
    onSetContactSim: (Int) -> Unit = {},
    onClearContactSim: () -> Unit = {},
    fraudReport: FraudReportBuilder.Report? = null,
    reminders: List<MessageReminder> = emptyList(),
    onAddReminder: (String, Long) -> Boolean = { _, _ -> false },
    onDeleteReminder: (String) -> Unit = {},
    starredMessageIds: Set<String> = emptySet(),
    onSetMessagesStarred: (List<String>, Boolean) -> Unit = { _, _ -> },
    onForwardMessage: (String) -> Unit = {},
    onDeleteMessages: (List<String>) -> Int = { 0 },
    canUndoTrash: Boolean = false,
    onUndoTrash: () -> Boolean = { false },
    quickReplies: List<QuickReply> = emptyList(),
    exportThreadFileName: (Boolean) -> String = { if (it) "tela-thread.json" else "tela-thread.txt" },
    onExportThread: (android.net.Uri, Boolean, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    fraudEvidenceFileName: () -> String = { "tela-evidence.txt" },
    fraudEvidenceText: () -> String? = { null },
    onExportFraudEvidence: (android.net.Uri, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
) {
    var showTemplates by remember { mutableStateOf(false) }
    var showSchedule by remember { mutableStateOf(false) }
    var showDnd by remember { mutableStateOf(false) }
    var showContactCard by remember { mutableStateOf(false) }
    var showFraudReport by remember { mutableStateOf(false) }
    var showReminders by remember { mutableStateOf(false) }
    var pendingAttachment by remember { mutableStateOf<MessageAttachment?>(null) }
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var draft by rememberSaveable(conversation.id) { mutableStateOf(initialDraft) }
    var selectedIds by remember(conversation.id) { mutableStateOf(emptySet<String>()) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<Pair<Boolean, Boolean>?>(null) }
    var showQuickReplies by remember { mutableStateOf(false) }
    var showDetailsFor by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingOutgoingAttachments by remember { mutableStateOf<List<MmsAttachmentPrep.Pick>>(emptyList()) }
    var viewerPhoto by remember { mutableStateOf<MessageAttachment?>(null) }

    BackHandler {
        if (selectedIds.isNotEmpty()) selectedIds = emptySet() else onBack()
    }

    // Photo picker for MMS attachments: the modern multi-select photo picker when
    // the device has one, otherwise the standard image document picker (one photo
    // at a time; picks accumulate up to the MMS photo limit).
    val photoPickerAvailable = remember(context) {
        runCatching {
            ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)
        }.getOrDefault(false)
    }
    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MmsAttachmentPrep.MAX_ATTACHMENTS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingOutgoingAttachments = uris.map { attachmentPickFrom(context, it) }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            val pick = attachmentPickFrom(context, uri)
            pendingOutgoingAttachments = (pendingOutgoingAttachments + pick)
                .take(MmsAttachmentPrep.MAX_ATTACHMENTS)
        }
    }
    val openAttachmentPicker: () -> Unit = {
        if (photoPickerAvailable) {
            val started = runCatching {
                visualMediaPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            }.isSuccess
            if (!started) imagePicker.launch("image/*")
        } else {
            imagePicker.launch("image/*")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val request = pendingExport
        pendingExport = null
        if (uri != null && request != null) {
            onExportThread(uri, request.first, request.second) { _, message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }
    val evidenceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            onExportFraudEvidence(uri) { _, message ->
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }
    val shareEvidence = {
        val text = fraudEvidenceText()
        if (text.isNullOrBlank()) {
            scope.launch { snackbarHostState.showSnackbar("No evidence summary is available yet.") }
        } else {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Suspected fraud message summary")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(send, "Share evidence summary")
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }.onFailure {
                scope.launch { snackbarHostState.showSnackbar("No app available to share.") }
            }
        }
    }
    val flagged = conversation.category == TelaCategory.FRAUD || conversation.category == TelaCategory.SPAM
    val dateGroups = remember(conversation.messages) {
        ConversationDateGroups.group(conversation.messages)
    }
    val viewerPhotos = remember(conversation.messages) {
        conversation.messages.flatMap { it.attachments }.filter { it.isImage }.distinctBy { it.partId }
    }
    val selectedMessages = conversation.messages.filter { it.id in selectedIds }
    val allSelectedStarred = selectedMessages.isNotEmpty() && selectedMessages.all { it.id in starredMessageIds }

    LaunchedEffect(draft) {
        onDraftChanged(draft)
    }

    LaunchedEffect(draftPrefill) {
        if (!draftPrefill.isNullOrEmpty()) {
            draft = draftPrefill
            onDraftPrefillConsumed()
        }
    }

    LaunchedEffect(notice) {
        if (notice != null) {
            val undoAvailable = canUndoTrash
            onNoticeShown()
            val result = snackbarHostState.showSnackbar(
                message = notice,
                actionLabel = if (undoAvailable) "Undo" else null,
                duration = if (undoAvailable) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onUndoTrash()
        }
    }

    LaunchedEffect(conversation.messages.size, dateGroups.size) {
        if (conversation.messages.isNotEmpty()) {
            val totalItems = conversation.messages.size + dateGroups.size
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (selectedIds.isNotEmpty()) {
                        SelectionTopBar(
                            count = selectedMessages.size,
                            allStarred = allSelectedStarred,
                            conversation = conversation,
                            selectedMessages = selectedMessages,
                            onClose = { selectedIds = emptySet() },
                            onStar = {
                                onSetMessagesStarred(selectedMessages.map { it.id }, !allSelectedStarred)
                            },
                            onDelete = { showDeleteConfirm = true },
                            onSelect = { next -> selectedIds = next },
                        )
                    } else {
                        ConversationTopBar(
                            conversation = conversation,
                            isMuted = isMuted,
                            isSecured = isSecured,
                            isHidden = isHidden,
                            isArchived = isArchived,
                            contactDndActive = contactDnd?.enabled == true,
                            onBack = onBack,
                            onTogglePin = onTogglePin,
                            onToggleMute = onToggleMute,
                            onToggleSecure = onToggleSecure,
                            onToggleHidden = onToggleHidden,
                            onToggleArchive = onToggleArchive,
                            onOpenDnd = { showDnd = true },
                            onOpenContactCard = { showContactCard = true },
                            reminderCount = reminders.size,
                            onOpenReminders = { showReminders = true },
                            onOpenExport = { showExportDialog = true },
                            onOpenQuickReplies = { showQuickReplies = true },
                            notificationPreviewMode = notificationPreviewMode,
                            onNotificationPreviewModeChange = onNotificationPreviewModeChange,
                        )
                    }
                },
                bottomBar = {
                    if (selectedIds.isNotEmpty()) {
                        SelectionActionBar(
                            singleSelected = selectedMessages.size == 1,
                            onDetails = { selectedMessages.singleOrNull()?.let { showDetailsFor = it.id } },
                            onForward = {
                                val message = selectedMessages.singleOrNull()
                                if (message != null && message.body.isNotBlank()) {
                                    selectedIds = emptySet()
                                    onForwardMessage(message.body)
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("This message has no text to forward.")
                                    }
                                }
                            },
                            onCopy = {
                                val copied = selectedMessages.joinToString("\n") { it.body }.trim()
                                if (copied.isNotEmpty()) {
                                    clipboard.setText(AnnotatedString(copied))
                                    onMessageTextCopied()
                                    scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar("Nothing to copy") }
                                }
                            },
                        )
                    } else {
                        MessageComposer(
                            conversation = conversation,
                            draft = draft,
                            onDraftChange = { draft = it },
                            attachments = pendingOutgoingAttachments,
                            onRemoveAttachment = { index ->
                                pendingOutgoingAttachments = pendingOutgoingAttachments
                                    .toMutableList()
                                    .also { if (index in it.indices) it.removeAt(index) }
                            },
                            onSend = {
                                val trimmed = draft.trim()
                                val attachments = pendingOutgoingAttachments
                                if ((trimmed.isNotEmpty() || attachments.isNotEmpty()) &&
                                    onSend(trimmed, attachments)
                                ) {
                                    draft = ""
                                    pendingOutgoingAttachments = emptyList()
                                }
                            },
                            onAttach = openAttachmentPicker,
                            scheduledCount = scheduledCount,
                            quickReplies = quickReplies,
                            onOpenTemplates = { showTemplates = true },
                            onOpenSchedule = { showSchedule = true },
                            onOpenQuickReplies = { showQuickReplies = true },
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (flagged) {
                        SafetyBanner(
                            conversation = conversation,
                            onTrustSender = onTrustSender,
                            onBlockSender = onBlockSender,
                            onReportFraud = if (fraudReport != null) {
                                { showFraudReport = true }
                            } else {
                                null
                            },
                            onShareWithTrustedContact = { shareEvidence() },
                            onExportEvidence = { evidenceLauncher.launch(fraudEvidenceFileName()) },
                        )
                    }

                    val pendingReminders = reminders
                        .filter { it.isPending }
                        .sortedBy { it.remindAtEpochMs }
                    if (pendingReminders.isNotEmpty()) {
                        ReminderBanner(
                            reminder = pendingReminders.first(),
                            count = pendingReminders.size,
                            onClick = { showReminders = true },
                        )
                    }

                    if (conversation.messages.isEmpty()) {
                        EmptyThread(modifier = Modifier.weight(1f))
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            dateGroups.forEach { group ->
                                stickyHeader(key = "date-${group.dayKey}") {
                                    DateSeparator(group.label)
                                }
                                items(
                                    items = group.messages,
                                    key = { message -> message.id },
                                ) { message ->
                                    MessageBubble(
                                        message = message,
                                        onCopyOtp = { code ->
                                            clipboard.setText(AnnotatedString(code))
                                            onOtpCopied(code)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("OTP copied to clipboard")
                                            }
                                        },
                                        onRetry = { onRetryMessage(message.id) },
                                        onOpenAttachment = { attachment ->
                                            if (attachment.isImage) {
                                                viewerPhoto = attachment
                                            } else {
                                                pendingAttachment = attachment
                                            }
                                        },
                                        isStarred = message.id in starredMessageIds,
                                        isSelectionMode = selectedIds.isNotEmpty(),
                                        isSelected = message.id in selectedIds,
                                        onToggleSelect = {
                                            selectedIds = if (message.id in selectedIds) {
                                                selectedIds - message.id
                                            } else {
                                                selectedIds + message.id
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTemplates) {
        TemplatePickerDialog(
            templates = templates,
            onPick = { body ->
                draft = if (draft.isBlank()) body else draft.trimEnd() + " " + body
                showTemplates = false
            },
            onDismiss = { showTemplates = false },
        )
    }

    if (showSchedule) {
        ScheduleDialog(
            onDismiss = { showSchedule = false },
            onSchedule = { atEpochMs, repeat ->
                val body = draft.trim()
                showSchedule = false
                if (body.isNotEmpty() && onSchedule(body, atEpochMs, repeat)) {
                    draft = ""
                }
            },
        )
    }

    if (showReminders) {
        ReminderDialog(
            reminders = reminders,
            canSetReminder = conversation.threadId != null,
            onAdd = onAddReminder,
            onDelete = onDeleteReminder,
            onDismiss = { showReminders = false },
        )
    }

    if (showDnd) {
        ContactDndDialog(
            address = conversation.address,
            initial = contactDnd,
            onDismiss = { showDnd = false },
            onSave = { dnd ->
                showDnd = false
                onSaveContactDnd(dnd)
            },
        )
    }

    if (showContactCard) {
        ContactCardDialog(
            conversation = conversation,
            activeSims = activeSims,
            contactSim = contactSim,
            isTrusted = isTrustedSender,
            reputation = senderReputation,
            onTrustSender = onTrustSender,
            onBlockSender = onBlockSender,
            onSetSim = onSetContactSim,
            onClearSim = onClearContactSim,
            onOpenDnd = { showDnd = true },
            onDismiss = { showContactCard = false },
        )
    }

    val report = fraudReport
    if (showFraudReport && report != null) {
        FraudReportDialog(
            report = report,
            onDismiss = { showFraudReport = false },
        )
    }

    val attachment = pendingAttachment
    if (attachment != null) {
        MmsOpenDialog(
            attachment = attachment,
            onDismiss = { pendingAttachment = null },
            onOpen = { selected ->
                pendingAttachment = null
                openMmsAttachment(context, selected)
            },
        )
    }

    val photo = viewerPhoto
    if (photo != null) {
        MmsAttachmentViewerDialog(
            attachments = viewerPhotos.ifEmpty { listOf(photo) },
            initialPartId = photo.partId,
            onDismiss = { viewerPhoto = null },
        )
    }

    if (showExportDialog) {
        ExportThreadDialog(
            onDismiss = { showExportDialog = false },
            onConfirm = { json, redactOtp ->
                showExportDialog = false
                pendingExport = json to redactOtp
                runCatching { exportLauncher.launch(exportThreadFileName(json)) }
                    .onFailure {
                        pendingExport = null
                        scope.launch { snackbarHostState.showSnackbar("No file picker available.") }
                    }
            },
        )
    }

    if (showQuickReplies) {
        QuickRepliesDialog(
            quickReplies = quickReplies,
            onPick = { reply ->
                draft = if (draft.isBlank()) reply.text else draft.trimEnd() + " " + reply.text
                showQuickReplies = false
            },
            onDismiss = { showQuickReplies = false },
        )
    }

    val detailsId = showDetailsFor
    val detailMessage = detailsId?.let { id -> conversation.messages.firstOrNull { it.id == id } }
    if (detailMessage != null) {
        MessageDetailsDialog(
            conversation = conversation,
            message = detailMessage,
            onDismiss = { showDetailsFor = null },
        )
    }

    if (showDeleteConfirm) {
        val summary = summarizeSelection(selectedMessages, starredMessageIds)
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Move to Trash?") },
            text = {
                Text(
                    buildString {
                        append("Moves ${summary.smsCount} SMS and ${summary.mmsCount} MMS to Tela's local Trash. ")
                        append("Nothing is permanently deleted yet: restore them from Trash, or empty Trash later.\n\n")
                        append("Permanent delete from Trash removes those rows from Android's SMS store")
                        if (summary.attachmentCount > 0) {
                            append(", including ${summary.attachmentCount} MMS attachment part")
                            append(if (summary.attachmentCount == 1) "" else "s")
                            append(" and address rows")
                        } else if (summary.mmsCount > 0) {
                            append(", including the MMS address rows")
                        }
                        append(".")
                        if (summary.starredCount > 0) {
                            append(" ${summary.starredCount} saved star${if (summary.starredCount == 1) "" else "s"} stay until then.")
                        }
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        val ids = selectedIds.toList()
                        selectedIds = emptySet()
                        onDeleteMessages(ids)
                    },
                ) {
                    Text("Move to Trash", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }

}

@Composable
private fun SelectionTopBar(
    count: Int,
    allStarred: Boolean,
    conversation: Conversation,
    selectedMessages: List<Message>,
    onClose: () -> Unit,
    onStar: () -> Unit,
    onDelete: () -> Unit,
    onSelect: (Set<String>) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var smartMenuOpen by remember { mutableStateOf(false) }
    val messages = conversation.messages
    val selectedCategory = selectedMessages.firstOrNull()?.category ?: conversation.category
    Surface(
        color = scheme.surface,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear selection",
                    tint = scheme.onSurface,
                )
            }
            Text(
                text = "$count selected",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onStar) {
                Icon(
                    imageVector = if (allStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = if (allStarred) "Remove from Saved" else "Save messages",
                    tint = if (allStarred) scheme.tertiary else scheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { smartMenuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = "Smart select",
                        tint = scheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = smartMenuOpen,
                    onDismissRequest = { smartMenuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Select all (${messages.size})") },
                        onClick = {
                            smartMenuOpen = false
                            onSelect(MessageSelection.selectAll(messages))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Select all from this sender") },
                        onClick = {
                            smartMenuOpen = false
                            onSelect(MessageSelection.fromSender(messages))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Select all in ${selectedCategory.label}") },
                        onClick = {
                            smartMenuOpen = false
                            onSelect(MessageSelection.byCategory(messages, selectedCategory))
                        },
                    )
                    HorizontalDivider()
                    SelectionType.entries.forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type.label) },
                            onClick = {
                                smartMenuOpen = false
                                onSelect(MessageSelection.byType(messages, type))
                            },
                        )
                    }
                    HorizontalDivider()
                    SelectionDateRange.entries.forEach { range ->
                        DropdownMenuItem(
                            text = { Text(range.label) },
                            onClick = {
                                smartMenuOpen = false
                                onSelect(MessageSelection.byDateRange(messages, range))
                            },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Clear selection") },
                        onClick = {
                            smartMenuOpen = false
                            onSelect(emptySet())
                        },
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Move selected to Trash",
                    tint = scheme.error,
                )
            }
        }
    }
}

@Composable
private fun SelectionActionBar(
    singleSelected: Boolean,
    onDetails: () -> Unit,
    onForward: () -> Unit,
    onCopy: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surface,
        contentColor = scheme.onSurface,
    ) {
        Column {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.65f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDetails, enabled = singleSelected) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Details")
                }
                TextButton(onClick = onForward, enabled = singleSelected) {
                    Icon(Icons.AutoMirrored.Rounded.Forward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Forward")
                }
                TextButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy")
                }
            }
        }
    }
}

@Composable
private fun MessageDetailsDialog(
    conversation: Conversation,
    message: Message,
    onDismiss: () -> Unit,
) {
    val smsInfo = remember(message.body) { SmsEncoder.analyze(message.body) }
    val timestamp = remember(message.timestamp, message.timeLabel) {
        if (message.timestamp > 0L) {
            SimpleDateFormat("d MMM yyyy, h:mm:ss a", Locale.getDefault()).format(Date(message.timestamp))
        } else {
            message.timeLabel
        }
    }
    val statusText = when (message.status) {
        DeliveryState.SENDING -> "Sending"
        DeliveryState.SENT -> if (message.deliveryTracked) "Sent (waiting for delivery report)" else "Sent"
        DeliveryState.DELIVERED -> {
            val deliveredAt = message.deliveredAt
            if (deliveredAt != null && deliveredAt > 0L) {
                "Delivered at " + SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date(deliveredAt))
            } else {
                "Delivered"
            }
        }
        DeliveryState.NOT_DELIVERED -> "Not delivered"
        DeliveryState.FAILED -> "Not sent"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Message details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailRow("Direction", if (message.isOutgoing) "Sent" else "Received")
                DetailRow("Contact", "${conversation.name} • ${conversation.address}")
                DetailRow("SIM", conversation.simLabel)
                DetailRow("Time", timestamp)
                DetailRow("Category", message.category.label)
                DetailRow(
                    "Encoding (estimated)",
                    "${smsInfo.encoding.label} • ${smsInfo.length} character units",
                )
                DetailRow(
                    "SMS parts (estimated)",
                    "${smsInfo.parts} part${if (smsInfo.parts == 1) "" else "s"} (${smsInfo.segmentSize} per part)",
                )
                if (message.isMms || message.hasAttachments) {
                    DetailRow(
                        "MMS",
                        if (message.hasAttachments) {
                            message.attachments.joinToString(", ") { attachment ->
                                buildString {
                                    append(attachment.label)
                                    attachment.sizeBytes?.let { append(" (${it} bytes)") }
                                }
                            }
                        } else {
                            "No attachments listed"
                        },
                    )
                }
                if (message.isGroupMms) {
                    DetailRow("Type", "Group picture message")
                }
                if (message.isMms && message.participants.isNotEmpty()) {
                    DetailRow(
                        "Participants",
                        message.participants.distinct().joinToString(", "),
                    )
                }
                if (message.isMms) {
                    DetailRow(
                        "Delivery status",
                        "Carrier-dependent for MMS: shown as Sent or Failed only. " +
                            "Tela never shows Delivered or Read for picture messages.",
                    )
                }
                DetailRow("Status", statusText)
                if (!message.statusReason.isNullOrBlank()) {
                    DetailRow("Status note", message.statusReason)
                }
                if (!message.flagReason.isNullOrBlank()) {
                    DetailRow("Shield reason", message.flagReason)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ExportThreadDialog(
    onDismiss: () -> Unit,
    onConfirm: (json: Boolean, redactOtp: Boolean) -> Unit,
) {
    var json by remember { mutableStateOf(false) }
    var redactOtp by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export conversation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Saves a copy of this thread to a file you choose. Nothing is uploaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { json = false }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = !json, onClick = { json = false })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Plain text (.txt)", style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { json = true }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = json, onClick = { json = true })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("JSON (.json)", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mask OTP codes and long numbers", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Replaces verification codes with [OTP hidden] and keeps only the last 4 digits of long account or card numbers.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = redactOtp, onCheckedChange = { redactOtp = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(json, redactOtp) }) { Text("Choose file") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun QuickRepliesDialog(
    quickReplies: List<QuickReply>,
    onPick: (QuickReply) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick replies") },
        text = {
            if (quickReplies.isEmpty()) {
                Text(
                    text = "No quick replies yet. Add your own in Settings under Quick replies.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickReplies.forEach { reply ->
                        Surface(
                            onClick = { onPick(reply) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ) {
                            Text(
                                text = reply.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                    Text(
                        text = "Tap a reply to add it to the message box. Edit the list in Settings.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

private fun openMmsAttachment(context: android.content.Context, attachment: MessageAttachment) {
    val uri = MmsParts.openableUri(context, attachment) ?: return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, attachment.contentType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
}

@Composable
private fun ConversationTopBar(
    conversation: Conversation,
    isMuted: Boolean,
    isSecured: Boolean,
    isHidden: Boolean,
    isArchived: Boolean,
    contactDndActive: Boolean,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSecure: () -> Unit,
    onToggleHidden: (() -> Unit)?,
    onToggleArchive: () -> Unit,
    onOpenDnd: () -> Unit,
    onOpenContactCard: () -> Unit,
    reminderCount: Int,
    onOpenReminders: () -> Unit,
    onOpenExport: () -> Unit = {},
    onOpenQuickReplies: () -> Unit = {},
    notificationPreviewMode: PreviewMode = PreviewMode.DEFAULT,
    onNotificationPreviewModeChange: (PreviewMode) -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to messages",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Surface(
                onClick = onOpenContactCard,
                shape = CircleShape,
                color = androidx.compose.ui.graphics.Color.Transparent,
            ) {
                TelaAvatar(
                    initials = conversation.initials,
                    colorIndex = conversation.avatarColorIndex,
                    size = 40.dp,
                    photoUri = conversation.contactPhotoUri,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conversation.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${conversation.address}  •  ${conversation.simLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            CategoryBadge(
                category = conversation.category,
                showIcon = false,
            )
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Conversation options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (conversation.isPinned) "Unpin conversation" else "Pin conversation") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onTogglePin()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isMuted) "Unmute notifications" else "Mute notifications") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleMute()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isSecured) "Unsecure conversation" else "Secure conversation") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleSecure()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isArchived) "Unarchive conversation" else "Archive conversation") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Archive,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleArchive()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Contact card & SIM") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenContactCard()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (contactDndActive) "Contact DND: on…" else "Silence this contact…",
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsPaused,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenDnd()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (reminderCount > 0) {
                                    "Message reminders ($reminderCount)"
                                } else {
                                    "Message reminders"
                                },
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenReminders()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Quick replies") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Quickreply,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenQuickReplies()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Export conversation") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenExport()
                        },
                    )
                    if (onToggleHidden != null) {
                        DropdownMenuItem(
                            text = { Text(if (isHidden) "Unhide conversation" else "Hide conversation") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onToggleHidden()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                when (notificationPreviewMode) {
                                    PreviewMode.DEFAULT -> "Notification preview: default"
                                    PreviewMode.SENDER_ONLY -> "Notification preview: sender only"
                                    PreviewMode.HIDDEN -> "Notification preview: hidden"
                                },
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            showPreviewDialog = true
                        },
                    )
                }
            }
        }
    }

    if (showPreviewDialog) {
        AlertDialog(
            onDismissRequest = { showPreviewDialog = false },
            title = { Text("Notification preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Choose how much this conversation's notifications may reveal on the lock screen and in the shade.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    PreviewMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onNotificationPreviewModeChange(mode)
                                    showPreviewDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = notificationPreviewMode == mode,
                                onClick = {
                                    onNotificationPreviewModeChange(mode)
                                    showPreviewDialog = false
                                },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = when (mode) {
                                        PreviewMode.DEFAULT ->
                                            "Follow your default notification settings."
                                        PreviewMode.SENDER_ONLY ->
                                            "Show the sender's name, never the message text."
                                        PreviewMode.HIDDEN ->
                                            "Show only \"Tela\" and \"New message\"."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPreviewDialog = false }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun ReminderBanner(
    reminder: MessageReminder,
    count: Int,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        color = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
        border = BorderStroke(1.dp, scheme.secondary.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val whenText = ReminderScheduler.formatTime(reminder.remindAtEpochMs)
                Text(
                    text = if (count > 1) {
                        "Next: $whenText | $count reminders"
                    } else {
                        "Reminder: $whenText"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSecondaryContainer.copy(alpha = 0.78f),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "View",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ReminderDialog(
    reminders: List<MessageReminder>,
    canSetReminder: Boolean,
    onAdd: (String, Long) -> Boolean,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var label by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text("Message reminders")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Reminders are stored encrypted on this phone. Alarms are inexact and may be " +
                        "delayed by Doze or a reboot; Tela catches up when you next open it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = "For this conversation",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                if (reminders.isEmpty()) {
                    Text(
                        text = "No reminders for this conversation yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    reminders.forEach { reminder ->
                        ReminderRow(
                            reminder = reminder,
                            onDelete = { onDelete(reminder.id) },
                        )
                    }
                }

                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))

                if (canSetReminder) {
                    Text(
                        text = "Add a reminder",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { value ->
                            label = value.take(120)
                            error = null
                        },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("e.g. Follow up on this message") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Text(
                        text = "Choose when to be reminded",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    ReminderPreset.entries.forEach { preset ->
                        val remindAt = ReminderScheduler.timeFor(preset)
                        Surface(
                            onClick = {
                                if (onAdd(label, remindAt)) {
                                    label = ""
                                    error = null
                                    onDismiss()
                                } else {
                                    error = "Could not add this reminder. Remove one if you reached the limit."
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = scheme.surfaceContainerLow,
                            contentColor = scheme.onSurface,
                            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(9.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = ReminderScheduler.formatTime(remindAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    error?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.error,
                        )
                    }
                } else {
                    Text(
                        text = "Send or receive a message first to save this conversation, then you can set a reminder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ReminderRow(
    reminder: MessageReminder,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = if (reminder.isNotified) scheme.onSurfaceVariant else scheme.primary,
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val whenText = ReminderScheduler.formatTime(reminder.remindAtEpochMs)
                val status = when {
                    reminder.isNotified -> "Notified - tap Done on the notification when finished"
                    reminder.isSnoozed -> "Snoozed until $whenText"
                    else -> whenText
                }
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reminder.isNotified) scheme.onSurfaceVariant else scheme.primary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete reminder",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun UpiWarningCard(warning: UpiPaymentWarning) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = scheme.errorContainer,
        contentColor = scheme.onErrorContainer,
        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = warning.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onErrorContainer,
                )
            }
            warning.amountLabel?.let { amount ->
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Amount: $amount",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onErrorContainer,
                )
            }
            warning.payee?.let { payee ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Payee: $payee",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onErrorContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            warning.reasons.forEach { reason ->
                Text(
                    text = "- $reason",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onErrorContainer.copy(alpha = 0.9f),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = warning.warning,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onErrorContainer,
                lineHeight = 16.sp,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Tela never opens a UPI link, starts a payment app or approves a collect request.",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onErrorContainer.copy(alpha = 0.82f),
            )
        }
    }
}

@Composable
private fun SafetyBanner(
    conversation: Conversation,
    onTrustSender: () -> Unit,
    onBlockSender: () -> Unit,
    onReportFraud: (() -> Unit)? = null,
    onShareWithTrustedContact: (() -> Unit)? = null,
    onExportEvidence: (() -> Unit)? = null,
) {
    val dark = LocalTelaDarkTheme.current
    val tone = categoryTone(conversation.category, dark)
    val title = if (conversation.category == TelaCategory.FRAUD) {
        "Tela Shield flagged likely fraud"
    } else {
        "Tela Shield flagged this as spam"
    }
    val advice = if (conversation.category == TelaCategory.FRAUD) {
        "Do not open links or share OTPs, PINs or documents. Verify the sender through an official number."
    } else {
        "This looks like an unsolicited bulk message. You can keep it out of your main inbox."
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(20.dp),
        color = tone.container,
        contentColor = tone.content,
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = if (conversation.category == TelaCategory.FRAUD) Icons.Rounded.Warning else Icons.Rounded.Block,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp),
                )
                Spacer(modifier = Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    val reason = conversation.categoryReason
                    if (!reason.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = advice,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onTrustSender) {
                    Text(
                        text = if (conversation.category == TelaCategory.FRAUD) "Trust sender" else "Not spam",
                        color = tone.content,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                TextButton(onClick = onBlockSender) {
                    Text(
                        text = "Block",
                        color = tone.content,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                onReportFraud?.let {
                    TextButton(onClick = it) {
                        Text(
                            text = "Report fraud",
                            color = tone.content,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            if (onShareWithTrustedContact != null || onExportEvidence != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    onShareWithTrustedContact?.let { action ->
                        TextButton(onClick = action) {
                            Text(
                                text = "Share with trusted contact",
                                color = tone.content,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    onExportEvidence?.let { action ->
                        TextButton(onClick = action) {
                            Text(
                                text = "Export evidence",
                                color = tone.content,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateSeparator(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    onCopyOtp: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenAttachment: ((MessageAttachment) -> Unit)? = null,
    isStarred: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing
    val bubbleColor = if (outgoing) scheme.primary else scheme.surface
    val contentColor = if (outgoing) scheme.onPrimary else scheme.onSurface
    val bubbleShape = if (outgoing) {
        RoundedCornerShape(topStart = 21.dp, topEnd = 21.dp, bottomStart = 21.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 21.dp, topEnd = 21.dp, bottomStart = 6.dp, bottomEnd = 21.dp)
    }
    val otpCode = remember(message.id, message.body) {
        if (message.category == TelaCategory.OTP) {
            OtpExtractor.codeFrom(message.body)
        } else {
            null
        }
    }
    // Read-only UPI safety check for incoming messages. Tela never opens a
    // upi:// link, launches a payment app or approves a collect request.
    val upiWarning = remember(message.body, outgoing) {
        if (outgoing) null else UpiPaymentGuard.analyze(message.body)
    }

    // Links are detected on-device (no network fetch). Incoming links pass through
    // Tela Shield's offline link checker before opening: the user sees a phishing,
    // spam or genuine verdict with reasons and can cancel or open anyway.
    val links = remember(message.body) { LinkDetector.findAll(message.body) }
    val uriHandler = LocalUriHandler.current
    var pendingLink by remember(message.id) { mutableStateOf<DetectedLink?>(null) }
    val linkColor = if (outgoing) scheme.onPrimary else scheme.primary
    val linkStyles = remember(linkColor) {
        TextLinkStyles(
            style = SpanStyle(
                color = linkColor,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline,
            ),
        )
    }
    val linkListener = remember(links, outgoing, uriHandler) {
        LinkInteractionListener { link ->
            if (link is LinkAnnotation.Url) {
                val detected = links.firstOrNull { it.url == link.url }
                if (!outgoing && detected != null) {
                    pendingLink = detected
                } else {
                    runCatching { uriHandler.openUri(link.url) }
                }
            }
        }
    }
    val bodyText = remember(message.body, links, linkStyles, linkListener) {
        if (links.isEmpty()) {
            AnnotatedString(message.body)
        } else {
            buildAnnotatedString {
                var cursor = 0
                links.forEach { detected ->
                    if (detected.start > cursor) append(message.body.substring(cursor, detected.start))
                    val annotation = LinkAnnotation.Url(
                        url = detected.url,
                        styles = linkStyles,
                        linkInteractionListener = linkListener,
                    )
                    withLink(annotation) {
                        append(message.body.substring(detected.start, detected.end))
                    }
                    cursor = detected.end
                }
                if (cursor < message.body.length) append(message.body.substring(cursor))
            }
        }
    }
    val primaryLink = links.firstOrNull()
    val primaryReport = remember(primaryLink?.url, message.body, outgoing) {
        if (!outgoing && primaryLink != null) LinkShield.check(primaryLink.url, message.body) else null
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isSelectionMode && !outgoing) {
            SelectionIndicator(selected = isSelected)
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.widthIn(max = 312.dp),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
        ) {
            Surface(
                modifier = if (onToggleSelect != null) {
                    Modifier.combinedClickable(
                        onClick = { if (isSelectionMode) onToggleSelect() },
                        onLongClick = onToggleSelect,
                    )
                } else {
                    Modifier
                },
                shape = bubbleShape,
                color = bubbleColor,
                contentColor = contentColor,
                border = when {
                    isSelected -> BorderStroke(2.dp, if (outgoing) scheme.tertiary else scheme.primary)
                    outgoing -> null
                    else -> BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f))
                },
            ) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp)) {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                        lineHeight = 20.sp,
                    )

                    if (primaryLink != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            onClick = {
                                if (!outgoing) {
                                    pendingLink = primaryLink
                                } else {
                                    runCatching { uriHandler.openUri(primaryLink.url) }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (outgoing) {
                                scheme.onPrimary.copy(alpha = 0.14f)
                            } else {
                                scheme.surfaceVariant
                            },
                            contentColor = contentColor,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = linkColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.widthIn(max = 220.dp)) {
                                    Text(
                                        text = primaryLink.domain,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = primaryLink.display,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open in browser",
                                    tint = contentColor.copy(alpha = 0.72f),
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        if (links.size > 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${links.size} links • tap any link or this card to check and open it",
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.72f),
                            )
                        }
                        if (!outgoing && primaryReport != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val tone = linkVerdictTone(primaryReport.verdict)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = linkVerdictIcon(primaryReport.verdict),
                                    contentDescription = null,
                                    tint = tone.content,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Tela Shield: ${primaryReport.verdict.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tone.content,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    if (upiWarning != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        UpiWarningCard(warning = upiWarning)
                    }

                    if (otpCode != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            onClick = { onCopyOtp(otpCode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (outgoing) scheme.onPrimary.copy(alpha = 0.14f) else scheme.surfaceVariant,
                            contentColor = if (outgoing) scheme.onPrimary else scheme.primary,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Copy code $otpCode",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }

                    val openAttachment = onOpenAttachment
                    if (message.hasAttachments && openAttachment != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        message.attachments.forEach { attachment ->
                            MmsAttachmentView(
                                attachment = attachment,
                                outgoing = outgoing,
                                onOpen = openAttachment,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (message.isGroupMms) {
                            Text(
                                text = "Group picture message",
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.72f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (isStarred) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Saved message",
                                tint = if (outgoing) contentColor else scheme.tertiary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = message.timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.72f),
                        )
                    }
                }
            }
            if (outgoing) {
                OutgoingStatus(
                    message = message,
                    onRetry = onRetry,
                )
            }
        }
        if (isSelectionMode && outgoing) {
            Spacer(modifier = Modifier.width(8.dp))
            SelectionIndicator(selected = isSelected)
        }
    }

    val selectedLink = pendingLink
    if (!outgoing && selectedLink != null) {
        val report = remember(selectedLink.url, message.body) {
            LinkShield.check(selectedLink.url, message.body)
        }
        LinkShieldDialog(
            link = selectedLink,
            report = report,
            onDismiss = { pendingLink = null },
            onOpen = {
                pendingLink = null
                runCatching { uriHandler.openUri(selectedLink.url) }
            },
        )
    }
}

@Composable
private fun SelectionIndicator(selected: Boolean) {
    Icon(
        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
        contentDescription = if (selected) "Selected" else "Not selected",
        tint = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(22.dp),
    )
}

@Composable
private fun linkVerdictTone(verdict: LinkVerdict): CategoryTone {
    val dark = LocalTelaDarkTheme.current
    return when (verdict) {
        LinkVerdict.PHISHING -> categoryTone(TelaCategory.FRAUD, dark)
        LinkVerdict.SPAM -> categoryTone(TelaCategory.SPAM, dark)
        LinkVerdict.GENUINE -> categoryTone(TelaCategory.OTP, dark)
    }
}

private fun linkVerdictIcon(verdict: LinkVerdict): ImageVector = when (verdict) {
    LinkVerdict.PHISHING -> Icons.Rounded.ErrorOutline
    LinkVerdict.SPAM -> Icons.Rounded.Warning
    LinkVerdict.GENUINE -> Icons.Rounded.Check
}

@Composable
private fun LinkShieldDialog(
    link: DetectedLink,
    report: LinkSafetyReport,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tone = linkVerdictTone(report.verdict)
    val title = when (report.verdict) {
        LinkVerdict.PHISHING -> "Phishing warning"
        LinkVerdict.SPAM -> "Spam warning"
        LinkVerdict.GENUINE -> "Link looks genuine"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = linkVerdictIcon(report.verdict),
                    contentDescription = null,
                    tint = tone.content,
                    modifier = Modifier.size(22.dp),
                )
                Text(title)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tone.container,
                    contentColor = tone.content,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Tela Shield: ${report.verdict.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = report.warning,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Text(
                    text = "Destination",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceVariant,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = link.domain,
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = report.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (report.reasons.isNotEmpty()) {
                    Text(
                        text = "Why Tela Shield says this",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    report.reasons.forEach { reason ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                color = tone.content,
                            )
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurface,
                            )
                        }
                    }
                }
                if (report.verdict == LinkVerdict.PHISHING) {
                    Text(
                        text = "Never share OTP, PIN, CVV or UPI PIN. Real banks and companies do not ask for them over SMS or links.",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.error,
                    )
                }
                Text(
                    text = "Checked offline on your phone without opening the website. No check can guarantee a site is safe.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpen) {
                Text(
                    text = if (report.verdict == LinkVerdict.GENUINE) "Open link" else "Open anyway",
                    color = if (report.verdict == LinkVerdict.PHISHING) scheme.error else scheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (report.verdict == LinkVerdict.PHISHING) "Stay safe" else "Cancel")
            }
        },
    )
}

/**
 * Plain-language delivery status under an outgoing bubble:
 * Sending… → Sent (awaiting carrier delivery report) → Delivered or Not delivered.
 */
@Composable
private fun OutgoingStatus(
    message: Message,
    onRetry: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val (icon, label) = deliverySummary(message)
    val tint = when (message.status) {
        DeliveryState.DELIVERED -> scheme.secondary
        DeliveryState.NOT_DELIVERED, DeliveryState.FAILED -> scheme.error
        else -> scheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
            )
        }
        val failed = message.status == DeliveryState.FAILED ||
            message.status == DeliveryState.NOT_DELIVERED
        if (failed) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val reason = message.statusReason
                if (!reason.isNullOrBlank()) {
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 230.dp),
                    )
                }
                TextButton(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp),
                ) {
                    Text(
                        text = if (message.status == DeliveryState.NOT_DELIVERED) "Resend" else "Retry",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.error,
                    )
                }
            }
        }
    }
}

private fun deliverySummary(message: Message): Pair<ImageVector, String> = when (message.status) {
    DeliveryState.SENDING -> Icons.Rounded.Schedule to "Sending…"
    DeliveryState.SENT -> Icons.Rounded.Check to if (message.deliveryTracked) {
        "Sent · awaiting delivery report"
    } else {
        "Sent"
    }
    DeliveryState.DELIVERED -> Icons.Rounded.DoneAll to (
        message.deliveredAt?.takeIf { it > 0L }?.let { ts ->
            "Delivered · ${TelephonyFormatting.formatMessageTime(ts)}"
        } ?: "Delivered"
        )
    DeliveryState.NOT_DELIVERED -> Icons.Rounded.ErrorOutline to "Not delivered"
    DeliveryState.FAILED -> Icons.Rounded.ErrorOutline to "Not sent"
}

@Composable
private fun EmptyThread(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Start the conversation",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Type a message below to send a real SMS from your SIM, or attach a photo to send an MMS. Replies arrive in this thread.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private val ComposerEmojis = listOf(
    "\uD83D\uDE00",
    "\uD83D\uDE0A",
    "\uD83D\uDE02",
    "\uD83D\uDC4D",
    "\uD83D\uDE4F",
    "\u2764\uFE0F",
    "\uD83C\uDF89",
    "\uD83D\uDE05",
    "\uD83D\uDE2E",
    "\uD83D\uDE22",
)

@Composable
private fun MessageComposer(
    conversation: Conversation,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    attachments: List<MmsAttachmentPrep.Pick> = emptyList(),
    onRemoveAttachment: (Int) -> Unit = {},
    scheduledCount: Int = 0,
    quickReplies: List<QuickReply> = emptyList(),
    onOpenTemplates: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onOpenQuickReplies: () -> Unit = {},
) {
    val smsInfo = remember(draft) { SmsEncoder.analyze(draft) }
    val isMms = attachments.isNotEmpty()
    var showEmojiRow by rememberSaveable { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            if (attachments.isNotEmpty()) {
                PendingAttachmentStrip(
                    attachments = attachments,
                    onRemove = onRemoveAttachment,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            if (quickReplies.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Quick",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    quickReplies.take(8).forEach { reply ->
                        Surface(
                            onClick = {
                                onDraftChange(
                                    if (draft.isBlank()) reply.text else draft.trimEnd() + " " + reply.text,
                                )
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = reply.text,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onOpenTemplates,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.TextSnippet, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Templates", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = onOpenQuickReplies,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Icon(Icons.Rounded.Quickreply, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Quick replies", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = onOpenSchedule,
                    enabled = draft.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Send later", style = MaterialTheme.typography.labelMedium)
                }
                if (scheduledCount > 0) {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "$scheduledCount scheduled",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (showEmojiRow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ComposerEmojis.forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 24.sp,
                            modifier = Modifier
                                .clickable { onDraftChange(draft + emoji) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = onAttach) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = "Add attachment",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showEmojiRow = !showEmojiRow }) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEmotions,
                        contentDescription = if (showEmojiRow) "Hide emoji row" else "Add emoji",
                        tint = if (showEmojiRow) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = "${if (isMms) "MMS" else "SMS"} via ${conversation.simLabel.substringBefore(" •")}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    maxLines = 5,
                    shape = RoundedCornerShape(22.dp),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
                FilledIconButton(
                    onClick = onSend,
                    enabled = draft.isNotBlank() || isMms,
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.outline,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = if (isMms) "Send MMS" else "Send message",
                    )
                }
            }
            if (isMms) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "MMS with ${attachments.size} photo${if (attachments.size == 1) "" else "s"} " +
                            "• compressed on this phone to fit carrier limits",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (draft.isNotEmpty()) {
                val partLabel = if (smsInfo.parts == 1) "1 SMS part" else "${smsInfo.parts} SMS parts"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "${smsInfo.encoding.label} • ${smsInfo.length} chars • $partLabel " +
                            "(${smsInfo.segmentSize} per SMS)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (smsInfo.parts > 1) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

/**
 * Builds the attachment hand-off for the composer from a picked image URI. The
 * bytes are read later, on a background thread, when the message is sent.
 */
private fun attachmentPickFrom(
    context: android.content.Context,
    uri: android.net.Uri,
): MmsAttachmentPrep.Pick {
    val resolver = context.contentResolver
    val mimeType = runCatching { resolver.getType(uri) }.getOrNull()
    var displayName: String? = null
    var sizeBytes: Long? = null
    runCatching {
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }
    }
    return MmsAttachmentPrep.Pick(
        uri = uri,
        displayName = displayName,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
    )
}

/** Horizontally scrolling strip of the photos queued for one MMS, each removable. */
@Composable
private fun PendingAttachmentStrip(
    attachments: List<MmsAttachmentPrep.Pick>,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                attachments.forEachIndexed { index, pick ->
                    PendingAttachmentThumb(
                        pick = pick,
                        onRemove = { onRemove(index) },
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "${attachments.size} photo${if (attachments.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = "MMS attachment",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** One queued photo: a small preview with a remove badge. */
@Composable
private fun PendingAttachmentThumb(
    pick: MmsAttachmentPrep.Pick,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    var bitmap by remember(pick.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pick.uri) {
        bitmap = null
        bitmap = withContext(Dispatchers.IO) {
            MmsAttachmentPrep.loadPreview(context.applicationContext, pick)
        }
    }
    Box(
        modifier = Modifier.size(56.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp)),
            shape = RoundedCornerShape(12.dp),
            color = scheme.surfaceVariant,
            contentColor = scheme.onSurfaceVariant,
        ) {
            val image = bitmap
            if (image != null) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = "Attached photo preview",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AttachFile,
                    contentDescription = "Attached photo",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(24.dp),
                )
            }
        }
        Surface(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp),
            shape = CircleShape,
            color = scheme.scrim.copy(alpha = 0.62f),
            contentColor = scheme.surface,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove photo",
                modifier = Modifier
                    .padding(3.dp)
                    .size(13.dp),
            )
        }
    }
}

@Composable
private fun TemplatePickerDialog(
    templates: List<MessageTemplate>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Insert a template") },
        text = {
            if (templates.isEmpty()) {
                Text(
                    text = "No templates yet. Add them in Settings → Tela Flow → Templates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    templates.forEach { template ->
                        Surface(
                            onClick = { onPick(template.body) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            ) {
                                Text(template.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = template.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

private fun formatScheduleTime(epochMs: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(epochMs))

@Composable
private fun ScheduleDialog(
    onDismiss: () -> Unit,
    onSchedule: (Long, ScheduledRepeat) -> Unit,
) {
    val presets = remember {
        val now = System.currentTimeMillis()
        fun atNext(hour: Int): Long {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= now + 5 * 60_000L) cal.add(Calendar.DAY_OF_YEAR, 1)
            return cal.timeInMillis
        }
        listOf(
            "In 30 minutes" to now + 30 * 60_000L,
            "In 1 hour" to now + 60 * 60_000L,
            "In 3 hours" to now + 3 * 60 * 60_000L,
            "At 8:00 PM" to atNext(20),
            "At 9:00 AM" to atNext(9),
        )
    }
    var selectedIndex by remember { mutableStateOf(0) }
    var repeat by remember { mutableStateOf(ScheduledRepeat.NONE) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Send later") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Tela Flow sends this SMS at the chosen time. Alarms are best-effort: Doze can delay them, and Tela re-arms pending sends after a reboot and sends a missed one on next open.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                presets.forEachIndexed { index, (label, at) ->
                    val checked = index == selectedIndex
                    Surface(
                        onClick = { selectedIndex = index },
                        shape = RoundedCornerShape(12.dp),
                        color = if (checked) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = checked, onClick = { selectedIndex = index })
                            Column {
                                Text(label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = formatScheduleTime(at),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Repeat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScheduledRepeat.entries.forEach { option ->
                        val checked = option == repeat
                        Surface(
                            onClick = { repeat = option },
                            shape = RoundedCornerShape(50),
                            color = if (checked) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (checked) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                if (repeat != ScheduledRepeat.NONE) {
                    Text(
                        text = "The next send is queued at the same time each " +
                            (if (repeat == ScheduledRepeat.DAILY) "day" else "week"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "A send that fails is marked Failed and is not retried; " +
                            "repeating only continues after a successful send.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSchedule(presets[selectedIndex].second, repeat) }) {
                Text("Schedule")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ContactDndDialog(
    address: String,
    initial: ContactDnd?,
    onDismiss: () -> Unit,
    onSave: (ContactDnd?) -> Unit,
) {
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }
    var startHour by remember { mutableStateOf(initial?.startHour ?: 22) }
    var endHour by remember { mutableStateOf(initial?.endHour ?: 7) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Silence this contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Notifications from ${address.ifBlank { "this sender" }} are silenced during this window. Messages are still saved, and trusted senders still alert.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Enable contact DND",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                if (enabled) {
                    DndHourRow("Starts", startHour) { delta ->
                        startHour = ((startHour + delta) % 24 + 24) % 24
                    }
                    DndHourRow("Ends", endHour) { delta ->
                        endHour = ((endHour + delta) % 24 + 24) % 24
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        if (enabled) {
                            ContactDnd(
                                addressKey = SenderOverrides.normalizeKey(address),
                                startHour = startHour,
                                endHour = endHour,
                                enabled = true,
                            )
                        } else {
                            null
                        },
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = { onSave(null) }) { Text("Turn off") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun DndHourRow(
    label: String,
    hour: Int,
    onShift: (Int) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(QuietHours.formatHour(hour), style = MaterialTheme.typography.titleSmall)
        }
        TextButton(onClick = { onShift(-1) }) { Text("−1h") }
        TextButton(onClick = { onShift(1) }) { Text("+1h") }
    }
}

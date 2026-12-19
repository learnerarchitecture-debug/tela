package app.tela.sms.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.data.Conversation
import app.tela.sms.data.DeliveryState
import app.tela.sms.data.Message
import app.tela.sms.data.SmsEncoder
import app.tela.sms.data.TelaCategory
import app.tela.sms.telephony.TelephonyFormatting
import app.tela.sms.ui.components.CategoryBadge
import app.tela.sms.ui.components.TelaAvatar
import app.tela.sms.ui.theme.LocalTelaDarkTheme
import app.tela.sms.ui.theme.categoryTone
import kotlinx.coroutines.launch

@Composable
fun ConversationScreen(
    conversation: Conversation,
    onBack: () -> Unit,
    onSend: (String) -> Boolean,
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
    onOtpCopied: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var draft by rememberSaveable(conversation.id) { mutableStateOf(initialDraft) }
    val flagged = conversation.category == TelaCategory.FRAUD || conversation.category == TelaCategory.SPAM
    val latestTimestamp = conversation.messages.lastOrNull()?.timestamp ?: 0L
    val dateHeader = remember(latestTimestamp) { TelephonyFormatting.formatDateHeader(latestTimestamp) }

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
            onNoticeShown()
            snackbarHostState.showSnackbar(notice)
        }
    }

    LaunchedEffect(conversation.messages.size) {
        if (conversation.messages.isNotEmpty()) {
            // Item 0 is the date separator; messages begin at index 1.
            listState.animateScrollToItem(conversation.messages.lastIndex + 1)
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
                    ConversationTopBar(
                        conversation = conversation,
                        isMuted = isMuted,
                        isSecured = isSecured,
                        onBack = onBack,
                        onTogglePin = onTogglePin,
                        onToggleMute = onToggleMute,
                        onToggleSecure = onToggleSecure,
                    )
                },
                bottomBar = {
                    MessageComposer(
                        conversation = conversation,
                        draft = draft,
                        onDraftChange = { draft = it },
                        onSend = {
                            val trimmed = draft.trim()
                            if (trimmed.isNotEmpty() && onSend(trimmed)) {
                                draft = ""
                            }
                        },
                        onAttach = {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    "MMS attachments are not supported yet in this build",
                                )
                            }
                        },
                    )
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
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "date-separator") {
                                DateSeparator(dateHeader)
                            }
                            itemsIndexed(
                                items = conversation.messages,
                                key = { _, message -> message.id },
                            ) { _, message ->
                                MessageBubble(
                                    message = message,
                                    onCopyOtp = { code ->
                                        clipboard.setText(AnnotatedString(code))
                                        onOtpCopied()
                                        scope.launch {
                                            snackbarHostState.showSnackbar("OTP copied to clipboard")
                                        }
                                    },
                                    onRetry = { onRetryMessage(message.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationTopBar(
    conversation: Conversation,
    isMuted: Boolean,
    isSecured: Boolean,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSecure: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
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
            TelaAvatar(
                initials = conversation.initials,
                colorIndex = conversation.avatarColorIndex,
                size = 40.dp,
            )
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
                }
            }
        }
    }
}

@Composable
private fun SafetyBanner(
    conversation: Conversation,
    onTrustSender: () -> Unit,
    onBlockSender: () -> Unit,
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
            }
        }
    }
}

@Composable
private fun DateSeparator(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.4.sp,
        )
    }
}

@Composable
private fun MessageBubble(
    message: Message,
    onCopyOtp: (String) -> Unit,
    onRetry: () -> Unit,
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
            Regex("""\b\d{4,8}\b""").find(message.body)?.value
        } else {
            null
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 312.dp),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
        ) {
            Surface(
                shape = bubbleShape,
                color = bubbleColor,
                contentColor = contentColor,
                border = if (outgoing) null else BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
            ) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp)) {
                    Text(
                        text = message.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                        lineHeight = 20.sp,
                    )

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

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = message.timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.72f),
                        )
                        if (outgoing) {
                            val (icon, description) = deliveryIcon(message.status)
                            Icon(
                                imageVector = icon,
                                contentDescription = description,
                                tint = contentColor.copy(alpha = 0.82f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
            if (outgoing && message.status == DeliveryState.FAILED) {
                TextButton(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp),
                ) {
                    Text(
                        text = "Not sent • Retry",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.error,
                    )
                }
            }
        }
    }
}

private fun deliveryIcon(state: DeliveryState): Pair<ImageVector, String> = when (state) {
    DeliveryState.SENDING -> Icons.Rounded.Schedule to "Sending"
    DeliveryState.SENT -> Icons.Rounded.Check to "Sent"
    DeliveryState.DELIVERED -> Icons.Rounded.DoneAll to "Delivered"
    DeliveryState.FAILED -> Icons.Rounded.ErrorOutline to "Failed"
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
            text = "Type a message below to send a real SMS from your SIM. Replies arrive in this thread.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MessageComposer(
    conversation: Conversation,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
) {
    val smsInfo = remember(draft) { SmsEncoder.analyze(draft) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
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
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = "SMS via ${conversation.simLabel.substringBefore(" •")}",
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
                    enabled = draft.isNotBlank(),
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
                        contentDescription = "Send message",
                    )
                }
            }
            if (draft.isNotEmpty()) {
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

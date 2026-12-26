package app.tela.sms.ui.inbox

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tela.sms.data.Conversation
import app.tela.sms.data.InboxDateRange
import app.tela.sms.data.InboxFilter
import app.tela.sms.data.InboxSearch
import app.tela.sms.data.InboxSearchFlag
import app.tela.sms.data.TelaCategory
import app.tela.sms.ui.SmsSetupActions
import app.tela.sms.ui.SmsSetupCard
import app.tela.sms.ui.TelaViewModel
import app.tela.sms.ui.components.CategoryBadge
import app.tela.sms.ui.components.TelaAvatar
import app.tela.sms.ui.components.TelaIconTile
import app.tela.sms.ui.components.UnreadCountBadge

@Composable
fun InboxScreen(
    viewModel: TelaViewModel,
    smsActions: SmsSetupActions,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(InboxFilter.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showNewMessage by remember { mutableStateOf(false) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showSaved by rememberSaveable { mutableStateOf(false) }
    var searchFlags by remember { mutableStateOf(emptySet<InboxSearchFlag>()) }
    var searchDateRange by rememberSaveable { mutableStateOf(InboxDateRange.ANY_TIME) }
    val composeRequest = viewModel.composeRequest
    LaunchedEffect(composeRequest) {
        if (composeRequest != null) showNewMessage = true
    }

    val allConversations = viewModel.conversations
    val archivedIds = viewModel.archivedThreadIds
    val hiddenIds = viewModel.hiddenThreadIds
    val showHidden = viewModel.showHiddenThreads
    val activeConversations = remember(allConversations.toList(), archivedIds) {
        allConversations.filter { conversation ->
            conversation.threadId?.let { it !in archivedIds } ?: true
        }
    }
    // Position lookup map: sorting by indexOf on a big inbox is O(n²) per keystroke.
    val inboxPosition = remember(allConversations.toList()) {
        allConversations.withIndex().associate { it.value.id to it.index }
    }
    val starredIds = viewModel.starredMessageIds
    val filteredConversations = remember(
        allConversations.toList(),
        selectedFilter,
        searchQuery,
        showArchived,
        showSaved,
        searchFlags,
        searchDateRange,
        starredIds,
        archivedIds,
        hiddenIds,
        showHidden,
    ) {
        allConversations
            .filter { conversation ->
                val archived = conversation.threadId?.let { it in archivedIds } ?: false
                if (archived != showArchived) return@filter false
                if (showSaved && conversation.messages.none { it.id in starredIds }) return@filter false
                val hidden = conversation.threadId?.let { it in hiddenIds } ?: false
                if (hidden && !showHidden) return@filter false
                val matchesFilter = when (selectedFilter) {
                    InboxFilter.ALL -> true
                    InboxFilter.UNREAD -> conversation.unreadCount > 0
                    InboxFilter.MMS -> conversation.hasMms
                    else -> selectedFilter.categories?.contains(conversation.category) == true
                }
                matchesFilter &&
                    InboxSearch.matchesQuery(conversation, searchQuery) &&
                    searchFlags.all { flag -> InboxSearch.matchesFlag(conversation, flag) } &&
                    InboxSearch.inDateRange(conversation, searchDateRange)
            }
            .sortedWith(
                compareByDescending<Conversation> { it.isPinned }
                    .thenBy { inboxPosition[it.id] ?: Int.MAX_VALUE },
            )
    }

    val unreadTotal = activeConversations.sumOf { it.unreadCount }
    val subtitle = when {
        !viewModel.smsReady -> "SMS setup needed to read your real inbox"
        viewModel.isLoadingInbox && allConversations.isEmpty() -> "Loading messages…"
        allConversations.isEmpty() -> "No conversations yet"
        unreadTotal > 0 -> "$unreadTotal unread  •  ${activeConversations.size} conversations"
        else -> "${activeConversations.size} conversations  •  All caught up"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TelaIconTile(
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 14.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Messages",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    },
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = if (showSearch) "Close search" else "Search messages",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    placeholder = { Text("Search messages, people, OTPs") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(InboxSearchFlag.entries) { flag ->
                        val selected = flag in searchFlags
                        FilterChip(
                            selected = selected,
                            onClick = {
                                searchFlags = if (selected) searchFlags - flag else searchFlags + flag
                            },
                            label = { Text(text = flag.label) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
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
                    items(InboxDateRange.entries) { range ->
                        val selected = range == searchDateRange
                        FilterChip(
                            selected = selected,
                            onClick = { searchDateRange = range },
                            label = { Text(text = range.label) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        )
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(InboxFilter.entries) { filter ->
                    val selected = !showArchived && !showSaved && filter == selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedFilter = filter
                            showArchived = false
                            showSaved = false
                        },
                        label = { Text(text = filter.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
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
                item(key = "archived-filter") {
                    FilterChip(
                        selected = showArchived,
                        onClick = {
                            showArchived = !showArchived
                            if (showArchived) selectedFilter = InboxFilter.ALL
                        },
                        label = { Text(text = "Archived") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Archive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = showArchived,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
                item(key = "saved-filter") {
                    FilterChip(
                        selected = showSaved,
                        onClick = {
                            showSaved = !showSaved
                            if (showSaved) selectedFilter = InboxFilter.ALL
                        },
                        label = { Text(text = "Saved") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = showSaved,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }

            if (!viewModel.smsReady) {
                SmsSetupCard(
                    viewModel = viewModel,
                    actions = smsActions,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            if (viewModel.isLoadingInbox && allConversations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (filteredConversations.isEmpty()) {
                EmptyInbox(
                    hasAnyConversations = allConversations.isNotEmpty(),
                    smsReady = viewModel.smsReady,
                    showArchived = showArchived,
                    showSaved = showSaved,
                    modifier = Modifier.weight(1f),
                    onClearFilters = {
                        selectedFilter = InboxFilter.ALL
                        searchQuery = ""
                        showSearch = false
                        showArchived = false
                        showSaved = false
                        searchFlags = emptySet()
                        searchDateRange = InboxDateRange.ANY_TIME
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = filteredConversations,
                        key = { it.id },
                    ) { conversation ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                when (value) {
                                    SwipeToDismissBoxValue.StartToEnd -> viewModel.togglePinConversation(conversation.id)
                                    SwipeToDismissBoxValue.EndToStart -> viewModel.toggleArchiveConversation(conversation.id)
                                    SwipeToDismissBoxValue.Settled -> Unit
                                }
                                // Snap back: the action is applied, the row is not removed.
                                false
                            },
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                val direction = dismissState.dismissDirection
                                when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.PushPin,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (conversation.isPinned) "Unpin" else "Pin",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    SwipeToDismissBoxValue.EndToStart -> Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = Alignment.CenterEnd,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (viewModel.isConversationArchived(conversation)) "Unarchive" else "Archive",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Archive,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    SwipeToDismissBoxValue.Settled -> Unit
                                }
                            },
                        ) {
                            ConversationRow(
                                conversation = conversation,
                                isSecured = viewModel.isConversationSecured(conversation),
                                isArchived = viewModel.isConversationArchived(conversation),
                                hasSaved = viewModel.conversationHasSaved(conversation),
                                contactDndActive = viewModel.isContactDndActive(conversation.address),
                                onClick = { viewModel.openConversation(conversation.id) },
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showNewMessage = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 18.dp),
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("New message", style = MaterialTheme.typography.labelLarge)
        }
    }

    if (showNewMessage || composeRequest != null) {
        NewMessageDialog(
            initialName = composeRequest?.name.orEmpty(),
            initialAddress = composeRequest?.address.orEmpty(),
            initialMessage = composeRequest?.body.orEmpty(),
            onDismiss = {
                showNewMessage = false
                viewModel.consumeComposeRequest()
            },
            onCreate = { name, address, message ->
                showNewMessage = false
                viewModel.consumeComposeRequest()
                viewModel.startConversation(name, address, message)
            },
        )
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    isSecured: Boolean,
    isArchived: Boolean,
    hasSaved: Boolean,
    contactDndActive: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = when (conversation.category) {
        TelaCategory.FRAUD -> scheme.error.copy(alpha = 0.38f)
        TelaCategory.SPAM -> scheme.tertiary.copy(alpha = 0.30f)
        else -> scheme.outlineVariant.copy(alpha = 0.65f)
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TelaAvatar(
                initials = conversation.initials,
                colorIndex = conversation.avatarColorIndex,
                size = 50.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (hasSaved) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Has saved messages",
                            tint = scheme.tertiary,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (isArchived) {
                        Icon(
                            imageVector = Icons.Rounded.Archive,
                            contentDescription = "Archived",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (conversation.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = scheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (isSecured) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Secured",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (contactDndActive) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsPaused,
                            contentDescription = "Contact DND on",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (conversation.hasMms) {
                        Icon(
                            imageVector = Icons.Rounded.InsertDriveFile,
                            contentDescription = "Has MMS",
                            tint = scheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = conversation.lastTimeLabel.ifEmpty { "Now" },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (conversation.unreadCount > 0) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryBadge(category = conversation.category, showIcon = false)
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = conversation.simLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (conversation.unreadCount > 0) {
                        UnreadCountBadge(count = conversation.unreadCount)
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = if (isSecured) {
                        "Secured conversation — preview hidden"
                    } else {
                        conversation.preview.ifEmpty { "New conversation — say hello." }.replace('\n', ' ')
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (conversation.unreadCount > 0 && !isSecured) scheme.onSurface else scheme.onSurfaceVariant,
                    fontWeight = if (conversation.unreadCount > 0 && !isSecured) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EmptyInbox(
    hasAnyConversations: Boolean,
    smsReady: Boolean,
    showArchived: Boolean,
    showSaved: Boolean,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TelaIconTile(
            modifier = Modifier.size(76.dp),
            cornerRadius = 22.dp,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = when {
                showSaved && hasAnyConversations -> "No saved messages"
                showArchived -> "No archived conversations"
                hasAnyConversations -> "No messages match"
                !smsReady -> "Your real inbox will appear here"
                else -> "No messages yet"
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                showSaved && hasAnyConversations -> "Open a conversation, long-press a message and tap the star " +
                    "to save it here. Nothing is uploaded."
                showArchived -> "Archive a conversation from its menu to hide it from the main inbox. " +
                    "Archiving never deletes SMS."
                hasAnyConversations -> "Try a different filter or search term."
                !smsReady -> "Finish the SMS setup above and Tela will load the conversations already on your SIM."
                else -> "New SMS you send or receive will appear here. Messages stay on this phone."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (hasAnyConversations && !showArchived) {
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = onClearFilters) {
                Text("Clear filters")
            }
        }
    }
}

@Composable
private fun NewMessageDialog(
    initialName: String,
    initialAddress: String,
    initialMessage: String,
    onDismiss: () -> Unit,
    onCreate: (name: String, address: String, message: String) -> Unit,
) {
    var name by rememberSaveable(initialName, initialAddress, initialMessage) { mutableStateOf(initialName) }
    var address by rememberSaveable(initialName, initialAddress, initialMessage) { mutableStateOf(initialAddress) }
    var message by rememberSaveable(initialName, initialAddress, initialMessage) { mutableStateOf(initialMessage) }
    val canStart = address.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New message") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Send a real SMS from your default SIM. Use +91 for Indian mobile numbers, or an alphanumeric sender ID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Phone number or sender ID") },
                    placeholder = { Text("+91 98765 43210") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name, address, message) },
                enabled = canStart,
            ) {
                Text("Start chat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

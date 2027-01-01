package app.tela.sms.ui.inbox

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import app.tela.sms.data.SelectionSummary
import app.tela.sms.data.TelaCategory
import app.tela.sms.data.permanentDeleteNote
import app.tela.sms.data.summarizeSelection
import app.tela.sms.ui.SmsSetupActions
import app.tela.sms.ui.SmsSetupCard
import app.tela.sms.ui.TelaViewModel
import app.tela.sms.ui.components.TelaAvatar
import app.tela.sms.ui.components.TelaIconTile
import app.tela.sms.ui.components.UnreadCountBadge
import app.tela.sms.ui.theme.LocalTelaDarkTheme
import app.tela.sms.ui.theme.categoryTone
import kotlinx.coroutines.delay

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
    var inboxSelecting by remember { mutableStateOf(false) }
    var selectionIds by remember { mutableStateOf(emptySet<String>()) }
    var showInboxMenu by remember { mutableStateOf(false) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showDuplicates by remember { mutableStateOf(false) }
    val composeRequest = viewModel.composeRequest
    LaunchedEffect(composeRequest) {
        if (composeRequest != null) showNewMessage = true
    }
    // Launcher shortcut "Search messages": open the search bar and focus it.
    val searchFocusRequester = remember { FocusRequester() }
    val openSearchRequest = viewModel.openSearchRequest
    LaunchedEffect(openSearchRequest) {
        if (openSearchRequest) {
            showSearch = true
            delay(120)
            runCatching { searchFocusRequester.requestFocus() }
            viewModel.consumeOpenSearchRequest()
        }
    }
    BackHandler(enabled = inboxSelecting) {
        inboxSelecting = false
        selectionIds = emptySet()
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
                Box {
                    IconButton(onClick = { showInboxMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Inbox options",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DropdownMenu(
                        expanded = showInboxMenu,
                        onDismissRequest = { showInboxMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Select conversations") },
                            leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                            onClick = {
                                showInboxMenu = false
                                inboxSelecting = true
                                selectionIds = emptySet()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                val trashCount = viewModel.trashEntries.size
                                Text(if (trashCount == 0) "Trash" else "Trash ($trashCount)")
                            },
                            leadingIcon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null) },
                            onClick = {
                                showInboxMenu = false
                                viewModel.openTrash()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Find duplicate messages") },
                            leadingIcon = { Icon(Icons.Rounded.DoneAll, contentDescription = null) },
                            onClick = {
                                showInboxMenu = false
                                showDuplicates = true
                            },
                        )
                    }
                }
            }

            if (inboxSelecting) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                inboxSelecting = false
                                selectionIds = emptySet()
                            },
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close selection")
                        }
                        Text(
                            text = "${selectionIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        val allSelected = filteredConversations.isNotEmpty() &&
                            filteredConversations.all { it.id in selectionIds }
                        TextButton(
                            onClick = {
                                selectionIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    filteredConversations.map { it.id }.toSet()
                                }
                            },
                            enabled = filteredConversations.isNotEmpty(),
                        ) {
                            Text(if (allSelected) "Clear all" else "Select all")
                        }
                    }
                }
            }

            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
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
                                if (!inboxSelecting) {
                                    when (value) {
                                        SwipeToDismissBoxValue.StartToEnd -> viewModel.togglePinConversation(conversation.id)
                                        SwipeToDismissBoxValue.EndToStart -> viewModel.toggleArchiveConversation(conversation.id)
                                        SwipeToDismissBoxValue.Settled -> Unit
                                    }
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
                                selectionMode = inboxSelecting,
                                selected = conversation.id in selectionIds,
                                onClick = {
                                    if (inboxSelecting) {
                                        selectionIds = if (conversation.id in selectionIds) {
                                            selectionIds - conversation.id
                                        } else {
                                            selectionIds + conversation.id
                                        }
                                    } else {
                                        viewModel.openConversation(conversation.id)
                                    }
                                },
                                onLongClick = {
                                    inboxSelecting = true
                                    selectionIds = selectionIds + conversation.id
                                },
                            )
                        }
                    }
                }
            }
        }

        if (inboxSelecting) {
            val hasSelection = selectionIds.isNotEmpty()
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 6.dp,
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                viewModel.markConversationsRead(selectionIds)
                                inboxSelecting = false
                                selectionIds = emptySet()
                            },
                            enabled = hasSelection,
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Read")
                        }
                        TextButton(
                            onClick = {
                                viewModel.archiveConversations(selectionIds, archived = true)
                                inboxSelecting = false
                                selectionIds = emptySet()
                            },
                            enabled = hasSelection,
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Archive")
                        }
                        TextButton(
                            onClick = {
                                viewModel.saveConversations(selectionIds, saved = true)
                                inboxSelecting = false
                                selectionIds = emptySet()
                            },
                            enabled = hasSelection,
                        ) {
                            Icon(Icons.Rounded.StarOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Save")
                        }
                        TextButton(
                            onClick = { showTagDialog = true },
                            enabled = hasSelection,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Label, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Tag")
                        }
                        TextButton(
                            onClick = { confirmBulkDelete = true },
                            enabled = hasSelection,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Move to Trash", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        } else {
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

    if (confirmBulkDelete) {
        val selectedConversations = allConversations.filter { it.id in selectionIds }
        val summary = summarizeSelection(
            selectedConversations.flatMap { it.messages },
            viewModel.starredMessageIds,
        )
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("Move to Trash?") },
            text = {
                Text(
                    buildString {
                        append("Moves ${summary.smsCount} SMS and ${summary.mmsCount} MMS from ")
                        append("${selectedConversations.size} conversation")
                        append(if (selectedConversations.size == 1) "" else "s")
                        append(" to Tela's local Trash. Nothing is permanently deleted yet: restore from Trash ")
                        append("until you empty it, or delete an item forever there. Saved stars stay in Trash ")
                        append("until permanent delete.")
                        if (summary.mmsCount > 0) {
                            append(" Permanent delete also removes the MMS attachment parts and address rows.")
                        }
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmBulkDelete = false
                        val ids = selectionIds
                        inboxSelecting = false
                        selectionIds = emptySet()
                        viewModel.trashConversations(ids)
                    },
                ) {
                    Text("Move to Trash", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") }
            },
        )
    }

    if (showTagDialog) {
        var tagChoice by remember { mutableStateOf<TelaCategory?>(null) }
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("Tag ${selectionIds.size} conversation${if (selectionIds.size == 1) "" else "s"}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = "A tag overrides Shield's automatic category for these senders in the inbox and filters. " +
                            "You can remove it any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TagOptionRow(
                        label = "Automatic (remove tag)",
                        selected = tagChoice == null,
                        onClick = { tagChoice = null },
                    )
                    TelaCategory.entries.forEach { category ->
                        TagOptionRow(
                            label = category.label,
                            selected = tagChoice == category,
                            onClick = { tagChoice = category },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTagDialog = false
                        viewModel.tagConversations(selectionIds, tagChoice)
                        inboxSelecting = false
                        selectionIds = emptySet()
                    },
                ) {
                    Text("Apply tag")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showDuplicates) {
        val groups = viewModel.duplicateGroups()
        val extraCount = groups.sumOf { it.extraIds.size }
        AlertDialog(
            onDismissRequest = { showDuplicates = false },
            title = { Text("Duplicate messages") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (groups.isEmpty()) {
                        Text(
                            text = "No duplicate copies were found in the loaded inbox. Tela compares sender, " +
                                "direction, text and timestamp on this phone only.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        Text(
                            text = "Found $extraCount extra cop${if (extraCount == 1) "y" else "ies"} in " +
                                "${groups.size} group${if (groups.size == 1) "" else "s"}. Tela keeps the first " +
                                "copy and moves the extras to Trash so you can review or undo them.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        groups.take(12).forEach { group ->
                            Column {
                                Text(
                                    text = group.bodyPreview.replace('\n', ' ').take(110),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${group.copies.size} copies • ${group.copies.joinToString(", ") { it.conversationName }.take(80)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (groups.size > 12) {
                            Text(
                                text = "+ ${groups.size - 12} more groups",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (groups.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            showDuplicates = false
                            viewModel.removeDuplicates()
                        },
                    ) {
                        Text("Move extras to Trash")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDuplicates = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun TagOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: Conversation,
    isSecured: Boolean,
    isArchived: Boolean,
    hasSaved: Boolean,
    contactDndActive: Boolean,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = when {
        selected -> scheme.primary
        conversation.category == TelaCategory.FRAUD -> scheme.error.copy(alpha = 0.38f)
        conversation.category == TelaCategory.SPAM -> scheme.tertiary.copy(alpha = 0.30f)
        else -> scheme.outlineVariant.copy(alpha = 0.65f)
    }
    val dark = LocalTelaDarkTheme.current
    val categoryDot = categoryTone(conversation.category, dark).content
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) scheme.primaryContainer.copy(alpha = 0.35f) else scheme.surface,
        contentColor = scheme.onSurface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (selected) "Selected" else "Not selected",
                    tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            TelaAvatar(
                initials = conversation.initials,
                colorIndex = conversation.avatarColorIndex,
                size = 44.dp,
                photoUri = conversation.contactPhotoUri,
            )
            Spacer(modifier = Modifier.width(10.dp))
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
                            imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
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
                Spacer(modifier = Modifier.height(2.dp))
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
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(categoryDot),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = conversation.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = scheme.surfaceVariant,
                        contentColor = scheme.onSurfaceVariant,
                        modifier = Modifier.widthIn(max = 124.dp),
                    ) {
                        Text(
                            text = conversation.simLabel,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (conversation.unreadCount > 0) {
                        UnreadCountBadge(count = conversation.unreadCount)
                    }
                }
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

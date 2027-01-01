package app.tela.sms.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tela.sms.data.TelaCategory
import app.tela.sms.telephony.QuietHours
import app.tela.sms.telephony.automation.AutomationRule
import app.tela.sms.telephony.automation.MessageTemplate as TemplateModel
import app.tela.sms.telephony.automation.RuleAction
import app.tela.sms.telephony.automation.RuleTrigger
import app.tela.sms.telephony.automation.ScheduledMessage
import app.tela.sms.telephony.automation.ScheduledRepeat
import app.tela.sms.telephony.automation.ScheduledStatus
import app.tela.sms.telephony.automation.TemplateSamples
import app.tela.sms.ui.TelaViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private val AUTO_CLEAN_CATEGORIES = TelaCategory.entries.toList()

@Composable
internal fun AutomationSection(viewModel: TelaViewModel) {
    val scheme = MaterialTheme.colorScheme
    var editingTemplate by remember { mutableStateOf<TemplateModel?>(null) }
    var showNewTemplate by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AutomationRule?>(null) }
    var showNewRule by remember { mutableStateOf(false) }
    var editingScheduled by remember { mutableStateOf<ScheduledMessage?>(null) }
    var showSamplePicker by remember { mutableStateOf(false) }

    Column {
        SettingsSectionTitle("Automation")
        SettingsCard {
            // ---- Templates ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(icon = Icons.AutoMirrored.Rounded.TextSnippet)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Templates",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Reusable replies you can insert from the chat composer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { showNewTemplate = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Add")
                }
                TextButton(onClick = { showSamplePicker = true }) {
                    Text("Samples")
                }
            }
            if (viewModel.templates.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "No templates yet. Add quick replies for directions, availability or payment details.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                viewModel.templates.forEach { template ->
                    TemplateRow(
                        template = template,
                        onEdit = { editingTemplate = template },
                        onDelete = { viewModel.deleteTemplate(template.id) },
                    )
                }
            }

            SettingDivider()

            // ---- Scheduled messages ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(icon = Icons.Rounded.Schedule)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Scheduled messages",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Messages you queued with Send later in a conversation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            val scheduled = viewModel.scheduledMessages
            if (scheduled.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Nothing scheduled. Open a chat, type a message, then tap Send later.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                scheduled.forEach { message ->
                    ScheduledRow(
                        message = message,
                        onEdit = { editingScheduled = message },
                        onCancel = { viewModel.cancelScheduled(message.id) },
                        onRemove = { viewModel.deleteScheduled(message.id) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            CardNote(
                "Scheduled sends use Android alarms, which are inexact: Doze can delay them. Tela re-arms " +
                    "pending sends after a reboot, and a send that came due while Tela was closed goes out " +
                    "when you next open the app. A failed send is never retried; a repeating message queues " +
                    "its next send only after the current one succeeds.",
            )

            SettingDivider()

            // ---- Rules ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(icon = Icons.Rounded.Tag)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rules (if / then)",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "When an incoming SMS matches your conditions, Tela Flow runs the actions you pick.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { showNewRule = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("New")
                }
            }
            if (viewModel.automationRules.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "No rules yet. Example: if the body contains \"OTP\", notify me — or if a sender is a " +
                        "company header and contains \"offer\", archive and mute it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                viewModel.automationRules.forEach { rule ->
                    RuleRow(
                        rule = rule,
                        onEdit = { editingRule = rule },
                        onDelete = { viewModel.deleteRule(rule.id) },
                        onToggleEnabled = { enabled -> viewModel.setRuleEnabled(rule.id, enabled) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = scheme.tertiary,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(15.dp),
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = "Rules run only on SMS delivered to Tela while it is your default SMS app. " +
                        "Auto-reply is off unless enabled per rule, sends a real SMS (carrier charges may apply), " +
                        "and is rate-limited to avoid loops. Rules can never downgrade a Fraud flag.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            SettingDivider()

            // ---- Rule packs ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(icon = Icons.Rounded.AutoAwesome)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rule packs",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Starter rules you can add. Nothing runs until you enable each rule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            viewModel.rulePacks().forEach { pack ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pack.title, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                        Text(
                            text = pack.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { viewModel.importRulePack(pack.id) }) {
                        Text("Add")
                    }
                }
            }

            SettingDivider()

            // ---- Auto-clean ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(icon = Icons.Rounded.DeleteForever)
                Spacer(modifier = Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-clean by age",
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Delete older incoming SMS in any category you choose. Off by default; Personal is only touched when you turn it on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            AUTO_CLEAN_CATEGORIES.forEach { category ->
                val currentDays = viewModel.autoCleanDays[category] ?: 0
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Off", 7 to "7d", 30 to "30d", 90 to "90d").forEach { (days, label) ->
                        SettingChip(
                            label = label,
                            selected = currentDays == days,
                            onClick = { viewModel.updateAutoCleanDays(category, days) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            CardNote(
                "Auto-clean needs Shield labels for non-OTP categories; turning Shield off pauses those " +
                    "deletions. Cleanups run when you open Tela and are best-effort.",
            )

            SettingDivider()

            // ---- Daily digest ----
            ToggleRow(
                icon = Icons.Rounded.Notifications,
                title = "Daily digest",
                subtitle = "One count-only notification each day: unread, Shield-flagged and OTPs waiting. No message text is ever shown.",
                checked = viewModel.digestEnabled,
                onCheckedChange = { enabled -> viewModel.updateDigest(enabled, viewModel.digestHour) },
            )
            if (viewModel.digestEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                HourStepperRow(
                    label = "Digest time",
                    hour = viewModel.digestHour,
                    onDecrease = { viewModel.updateDigest(true, viewModel.digestHour - 1) },
                    onIncrease = { viewModel.updateDigest(true, viewModel.digestHour + 1) },
                )
                CardNote(
                    "The digest alarm is inexact (Doze may delay it) and Tela posts it on next open if the hour passed.",
                )
            }

            // ---- Per-contact DND ----
            if (viewModel.contactDndMap.isNotEmpty()) {
                SettingDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(icon = Icons.Rounded.NotificationsPaused)
                    Spacer(modifier = Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Contact DND",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "Set a per-contact silence window from the conversation menu. Trusted senders still alert.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                viewModel.contactDndMap.forEach { (key, dnd) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${QuietHours.formatHour(dnd.startHour)} – ${QuietHours.formatHour(dnd.endHour)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { viewModel.setContactDnd(key, null) }) {
                            Text("Turn off")
                        }
                    }
                }
            }
        }
    }

    // ---- Flow history ----
    SettingDivider()
    Row(verticalAlignment = Alignment.CenterVertically) {
        RowIcon(icon = Icons.Rounded.History)
        Spacer(modifier = Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Flow history",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Text(
                text = "Encrypted local record of the last 100 Flow rule firings. Sender and a short message preview are stored; full bodies are not.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Switch(checked = viewModel.flowHistoryEnabled, onCheckedChange = { viewModel.updateFlowHistoryEnabled(it) })
    }
    if (viewModel.flowHistoryEnabled && viewModel.flowHistory.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        viewModel.flowHistory.reversed().take(10).forEach { entry ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.ruleName,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${entry.sender} • ${entry.actions.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (entry.messageDeleted) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteForever,
                        contentDescription = null,
                        tint = scheme.error,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = { viewModel.clearFlowHistory() }) {
            Text("Clear history")
        }
    } else if (viewModel.flowHistoryEnabled) {
        Text(
            text = "No Flow rule firings recorded yet.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }

    if (showNewTemplate || editingTemplate != null) {
        val target = editingTemplate
        TemplateEditorDialog(
            initial = target,
            onDismiss = {
                showNewTemplate = false
                editingTemplate = null
            },
            onSave = { name, body ->
                viewModel.saveTemplate(name = name, body = body, id = target?.id)
                showNewTemplate = false
                editingTemplate = null
            },
        )
    }

    if (showNewRule || editingRule != null) {
        val target = editingRule
        RuleEditorDialog(
            initial = target,
            templates = viewModel.templates,
            onDismiss = {
                showNewRule = false
                editingRule = null
            },
            onSave = { rule ->
                viewModel.saveRule(rule)
                showNewRule = false
                editingRule = null
            },
        )
    }

    editingScheduled?.let { message ->
        ScheduledEditDialog(
            message = message,
            onDismiss = { editingScheduled = null },
            onSave = { newBody, newTime, repeat ->
                viewModel.editScheduled(message.id, newBody, newTime, repeat)
                editingScheduled = null
            },
        )
    }

    if (showSamplePicker) {
        TemplateSamplesDialog(
            onDismiss = { showSamplePicker = false },
            onAdd = { language ->
                viewModel.addTemplateSamples(language)
                showSamplePicker = false
            },
        )
    }
}

/** Bundled Indian-language reply samples, imported into Templates on demand. */
@Composable
private fun TemplateSamplesDialog(
    onDismiss: () -> Unit,
    onAdd: (String?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Regional reply samples") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Ready-made replies in Indian languages, bundled on this phone. " +
                        "They are added to Templates, where you can edit or delete them. " +
                        "Nothing is sent until you send it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                TemplateSamples.languages.forEach { language ->
                    val count = TemplateSamples.forLanguage(language).size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = language,
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "$count samples",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onAdd(language) }) { Text("Add") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(null) }) { Text("Add all languages") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun TemplateRow(
    template: TemplateModel,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = template.body.replace('\n', ' '),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit template", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteForever,
                    contentDescription = "Delete template",
                    tint = scheme.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ScheduledRow(
    message: ScheduledMessage,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pending = message.status == ScheduledStatus.PENDING
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = message.address,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(
                        text = message.status.label(),
                        container = if (pending) {
                            scheme.secondaryContainer
                        } else {
                            scheme.surfaceVariant
                        },
                        content = if (pending) {
                            scheme.onSecondaryContainer
                        } else {
                            scheme.onSurfaceVariant
                        },
                    )
                }
                Text(
                    text = formatScheduledAt(message.sendAtEpochMs) +
                        if (message.repeat != ScheduledRepeat.NONE) {
                            " • Repeats ${message.repeat.label.lowercase()}"
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pending) scheme.primary else scheme.onSurfaceVariant,
                )
                Text(
                    text = message.body.replace('\n', ' '),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (pending) {
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit scheduled message",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                TextButton(onClick = onCancel) { Text("Cancel") }
            } else {
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Rounded.DeleteForever,
                        contentDescription = "Remove scheduled message",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** Edits a PENDING scheduled message: text, send time and recurrence. */
@Composable
private fun ScheduledEditDialog(
    message: ScheduledMessage,
    onDismiss: () -> Unit,
    onSave: (String, Long, ScheduledRepeat) -> Unit,
) {
    var body by remember(message.id) { mutableStateOf(message.body) }
    var repeat by remember(message.id) { mutableStateOf(message.repeat) }
    val presets = remember(message.id) {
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
            "Tomorrow 9:00 AM" to atNext(9),
            "Tomorrow 8:00 PM" to atNext(20),
        )
    }
    // Keep the original time when it is still in the future; otherwise start at
    // the first preset so the user cannot accidentally save a past time.
    var selectedIndex by remember(message.id) {
        mutableStateOf(presets.indexOfFirst { it.second == message.sendAtEpochMs }.takeIf { it >= 0 } ?: 0)
    }
    var error by remember(message.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Edit scheduled message") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "To ${message.address}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = {
                        body = it
                        error = null
                    },
                    label = { Text("Message text") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Send at",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                presets.forEachIndexed { index, (label, at) ->
                    val checked = index == selectedIndex
                    Surface(
                        onClick = {
                            selectedIndex = index
                            error = null
                        },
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
                            RadioButton(selected = checked, onClick = {
                                selectedIndex = index
                                error = null
                            })
                            Column {
                                Text(label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = formatScheduledAt(at),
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
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = body.trim()
                    val at = presets[selectedIndex].second
                    when {
                        trimmed.isEmpty() -> error = "Message text can't be empty."
                        at <= System.currentTimeMillis() -> error = "Choose a time in the future."
                        else -> onSave(trimmed, at, repeat)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RuleRow(
    rule: AutomationRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (rule.enabled) scheme.onSurface else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (rule.enabled) "On" else "Off",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rule.enabled) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
                Switch(checked = rule.enabled, onCheckedChange = onToggleEnabled)
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit rule", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteForever,
                        contentDescription = "Delete rule",
                        tint = scheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = summarizeRule(rule),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TemplateEditorDialog(
    initial: TemplateModel?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(if (initial == null) "New template" else "Edit template") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = {
                        body = it
                        error = null
                    },
                    label = { Text("Message text") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    isError = error != null,
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    text = "Templates are stored encrypted on this phone and never leave it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (body.isBlank()) {
                        error = "Template text can't be empty."
                    } else {
                        onSave(name, body)
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RuleEditorDialog(
    initial: AutomationRule?,
    templates: List<TemplateModel>,
    onDismiss: () -> Unit,
    onSave: (AutomationRule) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ruleId = remember(initial?.id) { initial?.id ?: UUID.randomUUID().toString() }
    val initialTrigger = initial?.trigger ?: RuleTrigger()
    val initialActions = initial?.actions.orEmpty()

    var name by remember(ruleId) { mutableStateOf(initial?.name.orEmpty()) }
    var enabled by remember(ruleId) { mutableStateOf(initial?.enabled ?: true) }
    var senderContains by remember(ruleId) { mutableStateOf(initialTrigger.senderContains) }
    var senderIsHeader by remember(ruleId) { mutableStateOf(initialTrigger.senderIsHeader) }
    var bodyAny by remember(ruleId) { mutableStateOf(initialTrigger.bodyContainsAny.joinToString(", ")) }
    var bodyAll by remember(ruleId) { mutableStateOf(initialTrigger.bodyContainsAll.joinToString(", ")) }
    var bodyRegex by remember(ruleId) { mutableStateOf(initialTrigger.bodyRegex) }
    var categoryFilter by remember(ruleId) { mutableStateOf(initialTrigger.category) }
    var isContact by remember(ruleId) { mutableStateOf(initialTrigger.isContact) }

    val initialCategoryAction = initialActions.filterIsInstance<RuleAction.SetCategory>().firstOrNull()
    var setCategoryOn by remember(ruleId) { mutableStateOf(initialCategoryAction != null) }
    var setCategory by remember(ruleId) {
        mutableStateOf(initialCategoryAction?.category ?: TelaCategory.PERSONAL.name)
    }
    var archiveOn by remember(ruleId) {
        mutableStateOf(initialActions.any { it is RuleAction.Archive && it.archive })
    }
    var muteOn by remember(ruleId) {
        mutableStateOf(initialActions.any { it is RuleAction.Mute && it.mute })
    }
    var blockOn by remember(ruleId) {
        mutableStateOf(initialActions.any { it is RuleAction.BlockSender && it.block })
    }
    var trustOn by remember(ruleId) {
        mutableStateOf(initialActions.any { it is RuleAction.TrustSender && it.trust })
    }
    val initialNotify = initialActions.filterIsInstance<RuleAction.Notify>().firstOrNull()
    var notifyOn by remember(ruleId) { mutableStateOf(initialNotify != null) }
    var notifyTitle by remember(ruleId) { mutableStateOf(initialNotify?.title ?: "Tela Flow") }
    var notifyPreview by remember(ruleId) { mutableStateOf(initialNotify?.bodyPreview ?: true) }
    val initialReply = initialActions.filterIsInstance<RuleAction.AutoReply>().firstOrNull()
    var autoReplyOn by remember(ruleId) { mutableStateOf(initialReply != null) }
    var replyTemplateId by remember(ruleId) {
        mutableStateOf(initialReply?.templateId?.takeIf { id -> templates.any { it.id == id } })
    }
    var replyLiteral by remember(ruleId) { mutableStateOf(initialReply?.literalText.orEmpty()) }
    var deleteOn by remember(ruleId) {
        mutableStateOf(initialActions.any { it is RuleAction.DeleteMessage && it.delete })
    }
    var cooldownMinutes by remember(ruleId) { mutableStateOf(initial?.cooldownMinutes ?: 0) }
    var error by remember { mutableStateOf<String?>(null) }

    val regexInvalid = remember(bodyRegex) {
        bodyRegex.isNotBlank() && runCatching { Regex(bodyRegex) }.isFailure
    }
    val cooldownOptions = remember(initial?.cooldownMinutes) {
        val base = listOf(0, 15, 60, 360)
        val custom = initial?.cooldownMinutes ?: 0
        if (custom > 0 && custom !in base) (base + custom).sorted() else base
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(if (initial == null) "New rule" else "Edit rule") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rule name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Rule enabled",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                EditorHeading("When a message arrives (all set conditions must match)")
                OutlinedTextField(
                    value = senderContains,
                    onValueChange = { senderContains = it },
                    label = { Text("Sender contains / contact name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                EditorLabel("Sender type")
                ChipFlow(
                    labels = listOf("Any", "Phone number", "Company header"),
                    selectedIndex = when (senderIsHeader) {
                        null -> 0
                        false -> 1
                        true -> 2
                    },
                    onSelect = { index ->
                        senderIsHeader = when (index) {
                            1 -> false
                            2 -> true
                            else -> null
                        }
                    },
                )
                EditorLabel("Contact")
                ChipFlow(
                    labels = listOf("Any", "Saved contact", "Not a contact"),
                    selectedIndex = when (isContact) {
                        null -> 0
                        true -> 1
                        false -> 2
                    },
                    onSelect = { index ->
                        isContact = when (index) {
                            1 -> true
                            2 -> false
                            else -> null
                        }
                    },
                )
                OutlinedTextField(
                    value = bodyAny,
                    onValueChange = { bodyAny = it },
                    label = { Text("Body contains any of (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bodyAll,
                    onValueChange = { bodyAll = it },
                    label = { Text("Body contains all of (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bodyRegex,
                    onValueChange = {
                        bodyRegex = it
                        error = null
                    },
                    label = { Text("Body matches regex (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = regexInvalid,
                    supportingText = if (regexInvalid) {
                        { Text("Invalid pattern — this condition is ignored.") }
                    } else {
                        null
                    },
                )
                EditorLabel("Shield category")
                val filterOptions = listOf(null) + TelaCategory.entries
                ChipFlow(
                    labels = filterOptions.map { it?.label ?: "Any" },
                    selectedIndex = filterOptions.indexOfFirst { it?.name == categoryFilter }.coerceAtLeast(0),
                    onSelect = { index -> categoryFilter = filterOptions.getOrNull(index)?.name },
                )

                EditorHeading("Then do this")
                ActionToggleRow(
                    icon = Icons.Rounded.Archive,
                    title = "Archive conversation",
                    checked = archiveOn,
                    onCheckedChange = { archiveOn = it; error = null },
                )
                ActionToggleRow(
                    icon = Icons.Rounded.NotificationsOff,
                    title = "Mute conversation",
                    checked = muteOn,
                    onCheckedChange = { muteOn = it; error = null },
                )
                ActionToggleRow(
                    icon = Icons.Rounded.Tag,
                    title = "Change category label",
                    checked = setCategoryOn,
                    onCheckedChange = { setCategoryOn = it; error = null },
                )
                if (setCategoryOn) {
                    ChipFlow(
                        labels = TelaCategory.entries.map { it.label },
                        selectedIndex = TelaCategory.entries.indexOfFirst { it.name == setCategory }.coerceAtLeast(0),
                        onSelect = { index -> setCategory = TelaCategory.entries[index].name },
                    )
                    Text(
                        text = "Asked to hide Fraud? Tela Shield keeps Fraud flagged — rules can never downgrade it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                ActionToggleRow(
                    icon = Icons.Rounded.Block,
                    title = "Block sender",
                    checked = blockOn,
                    onCheckedChange = { blockOn = it; error = null },
                )
                ActionToggleRow(
                    icon = Icons.Rounded.Shield,
                    title = "Trust sender",
                    checked = trustOn,
                    onCheckedChange = { trustOn = it; error = null },
                )
                ActionToggleRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Notify me with a Tela Flow alert",
                    checked = notifyOn,
                    onCheckedChange = { notifyOn = it; error = null },
                )
                if (notifyOn) {
                    OutlinedTextField(
                        value = notifyTitle,
                        onValueChange = { notifyTitle = it },
                        label = { Text("Alert title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Show message preview in alert",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = notifyPreview, onCheckedChange = { notifyPreview = it })
                    }
                }
                ActionToggleRow(
                    icon = Icons.AutoMirrored.Rounded.TextSnippet,
                    title = "Auto-reply (sends a real SMS)",
                    checked = autoReplyOn,
                    onCheckedChange = { autoReplyOn = it; error = null },
                )
                if (autoReplyOn) {
                    Text(
                        text = "⚠ Auto-reply is off unless enabled here. It sends from your SIM and carrier " +
                            "charges may apply. Tela waits at least 60 minutes between replies for a rule, " +
                            "never replies to company headers, blocked senders, STOP or auto-reply messages, " +
                            "and needs Tela as your default SMS app. A failed send is not retried.",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.tertiary,
                    )
                    EditorLabel("Reply text")
                    val templateOptions = listOf<TemplateModel?>(null) + templates
                    ChipFlow(
                        labels = templateOptions.map { it?.name ?: "Custom text" },
                        selectedIndex = templateOptions.indexOfFirst { it?.id == replyTemplateId }.coerceAtLeast(0),
                        onSelect = { index ->
                            replyTemplateId = templateOptions.getOrNull(index)?.id
                        },
                    )
                    if (replyTemplateId == null) {
                        OutlinedTextField(
                            value = replyLiteral,
                            onValueChange = {
                                replyLiteral = it
                                error = null
                            },
                            label = { Text("Custom auto-reply message") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                ActionToggleRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Delete the incoming message",
                    checked = deleteOn,
                    onCheckedChange = { deleteOn = it; error = null },
                )

                EditorHeading("Cooldown (minimum gap between firings)")
                ChipFlow(
                    labels = cooldownOptions.map { minutes ->
                        when (minutes) {
                            0 -> "Every match"
                            360 -> "6 hours"
                            else -> "$minutes min"
                        }
                    },
                    selectedIndex = cooldownOptions.indexOf(cooldownMinutes).coerceAtLeast(0),
                    onSelect = { index -> cooldownMinutes = cooldownOptions.getOrNull(index) ?: 0 },
                )
                if (autoReplyOn && cooldownMinutes < 60) {
                    Text(
                        text = "Auto-reply rules always wait at least 60 minutes.",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trigger = RuleTrigger(
                        senderContains = senderContains.trim(),
                        senderIsHeader = senderIsHeader,
                        bodyContainsAny = splitTerms(bodyAny),
                        bodyContainsAll = splitTerms(bodyAll),
                        bodyRegex = bodyRegex.trim(),
                        category = categoryFilter,
                        isContact = isContact,
                    )
                    val actions = buildList<RuleAction> {
                        if (archiveOn) add(RuleAction.Archive(true))
                        if (muteOn) add(RuleAction.Mute(true))
                        if (setCategoryOn) add(RuleAction.SetCategory(setCategory))
                        if (blockOn) add(RuleAction.BlockSender(true))
                        if (trustOn) add(RuleAction.TrustSender(true))
                        if (notifyOn) {
                            add(RuleAction.Notify(notifyTitle.trim().ifEmpty { "Tela Flow" }, notifyPreview))
                        }
                        if (autoReplyOn) {
                            val templateId = replyTemplateId?.takeIf { id -> templates.any { it.id == id } }
                            add(
                                RuleAction.AutoReply(
                                    templateId = templateId,
                                    literalText = if (templateId == null) replyLiteral.trim() else "",
                                ),
                            )
                        }
                        if (deleteOn) add(RuleAction.DeleteMessage(true))
                    }
                    val hasTrigger = trigger.senderContains.isNotBlank() ||
                        trigger.senderIsHeader != null ||
                        trigger.bodyContainsAny.isNotEmpty() ||
                        trigger.bodyContainsAll.isNotEmpty() ||
                        trigger.bodyRegex.isNotBlank() ||
                        trigger.category != null ||
                        trigger.isContact != null
                    val replyMissing = autoReplyOn &&
                        replyTemplateId == null &&
                        replyLiteral.isBlank()
                    error = when {
                        !hasTrigger -> "Add at least one condition so the rule only fires when you mean it."
                        actions.isEmpty() -> "Turn on at least one action."
                        replyMissing -> "Add auto-reply text or pick a template."
                        else -> null
                    }
                    if (error == null) {
                        onSave(
                            AutomationRule(
                                id = ruleId,
                                name = name.trim().ifEmpty { "Rule" },
                                enabled = enabled,
                                trigger = trigger,
                                actions = actions,
                                cooldownMinutes = cooldownMinutes,
                                lastFiredEpochMs = initial?.lastFiredEpochMs ?: 0L,
                            ),
                        )
                    }
                },
            ) { Text("Save rule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EditorHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun EditorLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ChipFlow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.chunked(4).forEachIndexed { chunkIndex, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chunk.forEachIndexed { indexInChunk, label ->
                    val index = chunkIndex * 4 + indexInChunk
                    SettingChip(
                        label = label,
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun splitTerms(raw: String): List<String> =
    raw.split(',', '\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

private fun ScheduledStatus.label(): String = when (this) {
    ScheduledStatus.PENDING -> "Scheduled"
    ScheduledStatus.SENT -> "Sent"
    ScheduledStatus.FAILED -> "Failed"
    ScheduledStatus.CANCELLED -> "Cancelled"
}

private fun formatScheduledAt(epochMs: Long): String =
    SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(epochMs))

private fun summarizeRule(rule: AutomationRule): String {
    val triggerParts = buildList {
        if (rule.trigger.senderContains.isNotBlank()) add("sender has \"${rule.trigger.senderContains}\"")
        rule.trigger.senderIsHeader?.let { add(if (it) "company header" else "phone number") }
        if (rule.trigger.isContact == true) add("saved contact")
        if (rule.trigger.isContact == false) add("not a contact")
        rule.trigger.category?.let { name ->
            val label = TelaCategory.entries.firstOrNull { it.name == name }?.label ?: name
            add("category $label")
        }
        if (rule.trigger.bodyContainsAny.isNotEmpty()) {
            add("body has any of ${rule.trigger.bodyContainsAny.joinToString("/")}")
        }
        if (rule.trigger.bodyContainsAll.isNotEmpty()) {
            add("body has all of ${rule.trigger.bodyContainsAll.joinToString("/")}")
        }
        if (rule.trigger.bodyRegex.isNotBlank()) add("body matches /${rule.trigger.bodyRegex}/")
    }
    val actionParts = rule.actions.map { action ->
        when (action) {
            is RuleAction.Archive -> "archive"
            is RuleAction.Mute -> "mute"
            is RuleAction.SetCategory -> "label " + (
                TelaCategory.entries.firstOrNull { it.name == action.category }?.label ?: action.category
                )
            is RuleAction.BlockSender -> "block"
            is RuleAction.TrustSender -> "trust"
            is RuleAction.Notify -> "notify"
            is RuleAction.AutoReply -> "auto-reply"
            is RuleAction.DeleteMessage -> "delete"
        }
    }
    return "If ${triggerParts.joinToString(" + ").ifEmpty { "any SMS" }} → ${actionParts.joinToString(", ")}"
}

package app.tela.sms.ui.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tela.sms.data.DetectedBill
import app.tela.sms.data.FailedPayment
import app.tela.sms.data.LedgerCategory
import app.tela.sms.data.LedgerCorrection
import app.tela.sms.data.LedgerDirection
import app.tela.sms.data.LedgerEdit
import app.tela.sms.data.LedgerFilterQuery
import app.tela.sms.data.LedgerFilters
import app.tela.sms.data.LedgerTransaction
import app.tela.sms.data.LedgerTrends
import app.tela.sms.data.MonthTrend
import app.tela.sms.data.RefundMatch
import app.tela.sms.ui.TelaViewModel
import app.tela.sms.telephony.TelephonyFormatting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tela Ledger: a private, on-device reading of bank/UPI/card messages. It never
 * connects to a bank, starts a payment or moves money.
 */
@Composable
fun LedgerScreen(viewModel: TelaViewModel) {
    val transactions = viewModel.ledgerTransactions()
    val summary = viewModel.ledgerSummary()
    var showBudgetEditor by remember { mutableStateOf(false) }
    var correctingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var filterQuery by remember { mutableStateOf(LedgerFilterQuery()) }
    val filteredTransactions = remember(transactions, filterQuery) {
        LedgerFilters.apply(transactions, filterQuery)
    }
    val bills = remember(transactions) { viewModel.detectedBills() }
    val refunds = remember(transactions) { viewModel.refundMatches() }
    val conversationList = viewModel.conversations.toList()
    val failedPayments = remember(conversationList) { viewModel.failedPayments() }
    val trends = remember(transactions) { viewModel.ledgerTrends() }
    val corrections = remember(transactions) { viewModel.ledgerCorrections() }
    val editsById = remember(transactions) {
        viewModel.ledgerEdits().associateBy { it.messageId }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Tela Ledger",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Private spending read from your SMS",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "summary") {
            LedgerSummaryCard(summary = summary)
        }

        if (summary.byCategory.isNotEmpty()) {
            item(key = "categories") {
                LedgerCategoryCard(summary = summary)
            }
        }

        if (trends.months.isNotEmpty()) {
            item(key = "trends") {
                LedgerTrendsCard(trends = trends)
            }
        }

        val budgetProgress = viewModel.ledgerBudgetProgress()
        item(key = "budgets") {
            LedgerBudgetCard(
                progress = budgetProgress,
                onEdit = { showBudgetEditor = true },
            )
        }

        val recurring = viewModel.recurringCharges()
        if (recurring.isNotEmpty()) {
            item(key = "recurring") {
                LedgerRecurringCard(charges = recurring)
            }
        }

        if (bills.isNotEmpty()) {
            item(key = "bills") {
                LedgerBillsCard(
                    bills = bills,
                    onRemind = { bill -> viewModel.remindBill(bill, billRemindAt(bill)) },
                )
            }
        }

        if (refunds.isNotEmpty() || failedPayments.isNotEmpty()) {
            item(key = "refunds") {
                LedgerRefundCard(refunds = refunds, failed = failedPayments)
            }
        }

        val unusual = viewModel.unusualSpends()
        if (unusual.isNotEmpty()) {
            item(key = "unusual") {
                LedgerUnusualCard(spends = unusual)
            }
        }

        if (corrections.isNotEmpty()) {
            item(key = "corrections") {
                LedgerCorrectionsCard(
                    corrections = corrections,
                    onUndo = { correction -> viewModel.resetLedgerEdit(correction.messageId) },
                )
            }
        }

        // Monthly-summary notification, budget alerts and CSV export share one compact card.
        item(key = "controls") {
            LedgerControlsCard(
                viewModel = viewModel,
                summaryEnabled = viewModel.ledgerSummaryEnabled,
                onToggleSummary = { viewModel.updateLedgerSummaryEnabled(it) },
                alertsEnabled = viewModel.ledgerBudgetAlertsEnabled,
                onToggleAlerts = { viewModel.updateLedgerBudgetAlertsEnabled(it) },
            )
        }

        item(key = "list-title") {
            Text(
                text = if (transactions.isEmpty()) "No transactions parsed yet" else "Recent transactions",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (transactions.isNotEmpty()) {
            item(key = "filters") {
                LedgerFilterBar(
                    query = filterQuery,
                    shownCount = filteredTransactions.size,
                    totalCount = transactions.size,
                    onChange = { filterQuery = it },
                )
            }
        }

        if (transactions.isEmpty()) {
            item(key = "empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    Text(
                        text = "Tela looks for clear bank, UPI, card, ATM and wallet messages with an amount and " +
                            "credited/debited wording. OTPs, payment requests, failures and reversals are ignored. " +
                            "This is a reading aid, not accounting software.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else if (filteredTransactions.isEmpty()) {
            item(key = "empty-filtered") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    Text(
                        text = "No transactions match these filters. Clear them to see all parsed messages.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(filteredTransactions.take(120)) { transaction ->
                LedgerTransactionRow(
                    transaction = transaction,
                    categoryEdited = editsById[transaction.messageId]?.categoryOverride != null,
                    onCorrect = { correctingTransaction = transaction },
                )
            }
        }

        item(key = "honesty") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = "Everything is parsed on this phone and stays there. Tela does not link banks, " +
                        "read balances, start payments or upload transactions. Amounts and merchants depend on " +
                        "how each bank words its SMS. Tap a transaction to set its category or mark it as not " +
                        "a transaction - the original SMS is never changed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }

    if (showBudgetEditor) {
        LedgerBudgetEditorDialog(
            viewModel = viewModel,
            onDismiss = { showBudgetEditor = false },
        )
    }

    val correcting = correctingTransaction
    if (correcting != null) {
        LedgerCorrectionDialog(
            viewModel = viewModel,
            transaction = correcting,
            onDismiss = { correctingTransaction = null },
        )
    }
}

@Composable
private fun LedgerSummaryCard(summary: app.tela.sms.data.LedgerSummary) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = summary.monthLabel.ifBlank { "This month" },
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LedgerAmount(
                    label = "Money in",
                    amount = summary.moneyIn,
                    tint = scheme.primary,
                    icon = Icons.Rounded.ArrowDownward,
                    modifier = Modifier.weight(1f),
                )
                LedgerAmount(
                    label = "Money out",
                    amount = summary.moneyOut,
                    tint = scheme.error,
                    icon = Icons.Rounded.ArrowUpward,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${summary.transactionCount} transaction${if (summary.transactionCount == 1) "" else "s"} " +
                    "recognized this month",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LedgerAmount(
    label: String,
    amount: Double,
    tint: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatMoney(amount),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LedgerCategoryCard(summary: app.tela.sms.data.LedgerSummary) {
    val scheme = MaterialTheme.colorScheme
    val total = summary.byCategory.values.sum().coerceAtLeast(0.01)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Where money went",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))
            summary.byCategory.entries.forEachIndexed { index, entry ->
                if (index > 0) Spacer(modifier = Modifier.height(11.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.key.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatMoney(entry.value),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { (entry.value / total).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp),
                    color = scheme.primary,
                    trackColor = scheme.surfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LedgerTransactionRow(
    transaction: LedgerTransaction,
    categoryEdited: Boolean = false,
    onCorrect: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val moneyIn = transaction.direction == LedgerDirection.MONEY_IN
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onCorrect, onLongClick = onCorrect),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (moneyIn) scheme.secondaryContainer else scheme.errorContainer.copy(alpha = 0.55f),
                contentColor = if (moneyIn) scheme.onSecondaryContainer else scheme.onErrorContainer,
            ) {
                Icon(
                    imageVector = if (moneyIn) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    modifier = Modifier.padding(8.dp).size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(transaction.category.label)
                        if (categoryEdited) append("  •  edited")
                        append("  •  ${transaction.sender}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = app.tela.sms.telephony.TelephonyFormatting.formatMessageTime(transaction.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = (if (moneyIn) "+" else "−") + formatMoney(transaction.amount),
                style = MaterialTheme.typography.titleSmall,
                color = if (moneyIn) scheme.primary else scheme.error,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Month-by-month spend, the change vs last month and a three-month average. */
@Composable
private fun LedgerTrendsCard(trends: LedgerTrends) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Spending trends",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Text(
                text = "Month by month, read from your SMS on this phone. Tela never links banks.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            trends.months.take(6).forEachIndexed { index, month ->
                if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                TrendMonthRow(month = month)
            }
            val change = trends.spendChangeVsLastMonthPct
            if (change != null) {
                Spacer(modifier = Modifier.height(10.dp))
                val text = when {
                    change >= 1.0 -> "Up ${String.format(Locale.getDefault(), "%.0f", change)}% vs last month"
                    change <= -1.0 -> "Down ${String.format(Locale.getDefault(), "%.0f", -change)}% vs last month"
                    else -> "Spend in line with last month"
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        change >= 1.0 -> scheme.error
                        change <= -1.0 -> scheme.primary
                        else -> scheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.Medium,
                )
            }
            trends.threeMonthAverageOut?.let { average ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "3-month average spend: ${formatMoney(average)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TrendMonthRow(month: MonthTrend) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(month.monthLabel, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
            if (month.topCategory != null) {
                Text(
                    text = "Top: ${month.topCategory.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "−${formatMoney(month.moneyOut)}",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.error,
                fontWeight = FontWeight.SemiBold,
            )
            if (month.moneyIn > 0.0) {
                Text(
                    text = "+${formatMoney(month.moneyIn)} in",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary,
                )
            }
        }
    }
}

/** Stored corrections with an undo path, so nothing is ever a dead end. */
@Composable
private fun LedgerCorrectionsCard(
    corrections: List<LedgerCorrection>,
    onUndo: (LedgerCorrection) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Corrections",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Text(
                text = "Your fixes to parsed messages. Stored encrypted on this phone; the original SMS is never changed.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            corrections.forEach { correction ->
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = correction.title ?: "Message no longer in the ledger",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                correction.excluded -> "Marked as not a transaction"
                                correction.categoryOverride != null ->
                                    "Category changed to ${correction.categoryOverride.label}"
                                else -> "Corrected"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onUndo(correction) }) { Text("Undo") }
                }
            }
        }
    }
}

/** Sets a category override or marks a message as not a transaction. */
@Composable
private fun LedgerCorrectionDialog(
    viewModel: TelaViewModel,
    transaction: LedgerTransaction,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val currentEdit = remember(transaction.messageId) {
        viewModel.ledgerEdits().firstOrNull { it.messageId == transaction.messageId }
    }
    val moneyIn = transaction.direction == LedgerDirection.MONEY_IN
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Correct this transaction") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = transaction.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${transaction.sender}  •  ${if (moneyIn) "+" else "−"}${formatMoney(transaction.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                val selectedCategory = currentEdit?.categoryOverride ?: transaction.category
                LedgerCategory.entries.chunked(3).forEach { rowCategories ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowCategories.forEach { category ->
                            val selected = category == selectedCategory
                            Surface(
                                onClick = { viewModel.setTransactionCategory(transaction.messageId, category) },
                                shape = RoundedCornerShape(50),
                                color = if (selected) scheme.primaryContainer else scheme.surfaceVariant,
                                contentColor = if (selected) {
                                    scheme.onPrimaryContainer
                                } else {
                                    scheme.onSurfaceVariant
                                },
                            ) {
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Corrections change only how this message appears in Tela Ledger. " +
                        "The original SMS is never changed.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        viewModel.setTransactionExcluded(transaction.messageId, true)
                        onDismiss()
                    },
                ) {
                    Text(
                        text = "Not a transaction",
                        color = scheme.error,
                    )
                }
                if (currentEdit != null) {
                    TextButton(
                        onClick = {
                            viewModel.resetLedgerEdit(transaction.messageId)
                            onDismiss()
                        },
                    ) { Text("Undo correction") }
                }
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = {},
    )
}

@Composable
private fun LedgerBudgetCard(
    progress: List<app.tela.sms.data.BudgetProgress>,
    onEdit: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Monthly budgets",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.TextButton(onClick = onEdit) {
                    Text(if (progress.isEmpty()) "Set budgets" else "Edit budgets")
                }
            }
            Text(
                text = "Read from your parsed SMS, never a bank. Progress is your own monthly limit.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            if (progress.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "No budgets set yet. Add a monthly limit per category to see progress here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (progress.isNotEmpty()) Spacer(modifier = Modifier.height(12.dp))
            progress.forEachIndexed { index, item ->
                if (index > 0) Spacer(modifier = Modifier.height(11.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.budget.category.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${formatMoney(item.spent)} / ${formatMoney(item.budget.monthlyLimit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.isOver) scheme.error else scheme.onSurfaceVariant,
                        fontWeight = if (item.isOver) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { item.fraction.toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = when {
                        item.isOver -> scheme.error
                        item.isNear -> scheme.tertiary
                        else -> scheme.primary
                    },
                    trackColor = scheme.surfaceVariant,
                )
                if (item.isOver) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Over budget by ${formatMoney(item.spent - item.budget.monthlyLimit)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerRecurringCard(charges: List<app.tela.sms.data.RecurringCharge>) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Recurring charges",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Repeated similar debits — subscriptions, bills or EMIs detected from your SMS.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            charges.take(8).forEach { charge ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(charge.merchant, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                        Text(
                            text = "${charge.occurrences}×  •  ~${formatMoney(charge.typicalAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = charge.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerUnusualCard(spends: List<app.tela.sms.data.UnusualSpend>) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.tertiaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, scheme.tertiary.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Unusual spending",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onTertiaryContainer,
            )
            Spacer(modifier = Modifier.height(8.dp))
            spends.take(5).forEach { spend ->
                Text(
                    text = "• ${spend.transaction.title}: ${spend.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onTertiaryContainer,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun LedgerControlsCard(
    viewModel: TelaViewModel,
    summaryEnabled: Boolean,
    onToggleSummary: (Boolean) -> Unit,
    alertsEnabled: Boolean,
    onToggleAlerts: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(viewModel.ledgerCsv().toByteArray())
                        }
                    }
                }
            }
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Monthly summary",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "One private count-only notification a month: how many spends and credits Tela saw. " +
                            "No amounts, merchants or message text. Off by default; timing is inexact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(checked = summaryEnabled, onCheckedChange = onToggleSummary)
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Budget alerts",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "One notification per category when spend crosses 80% or 100% of its monthly " +
                            "limit - at most once per state per month. Amounts come from your own SMS. " +
                            "Off by default; checked when you open Tela.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(checked = alertsEnabled, onCheckedChange = onToggleAlerts)
            }
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { launcher.launch("tela-ledger.csv") }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Upload, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Export as CSV", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                    Text(
                        text = "Save your own ledger to a file you choose. User-initiated only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerBillsCard(
    bills: List<DetectedBill>,
    onRemind: (DetectedBill) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val now = remember(bills) { System.currentTimeMillis() }
    val dayFormat = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Bills & dues",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Bills, EMIs, rent and recharges spotted in your SMS. Tela only reminds you; it never pays.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            bills.take(6).forEach { bill ->
                val due = bill.nextDueEpochMs
                val dueSoon = due != null && due > now
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${bill.merchant} • ${formatMoney(bill.amount)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val dueText = when {
                            due != null && due > now ->
                                "Next due ${dayFormat.format(Date(due))} (day ${bill.dueDayOfMonth})"
                            bill.dueDayOfMonth != null ->
                                "Due day ${bill.dueDayOfMonth} has passed this month"
                            else -> "No due day in the SMS"
                        }
                        Text(
                            text = "$dueText • ${bill.category.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onRemind(bill) }) {
                        Text(if (dueSoon) "Remind ${dayFormat.format(Date(due!!))}" else "Remind tomorrow")
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Reminders are local notifications. Date alarms are inexact and may be delayed by Doze; " +
                    "Tela catches up when you open it.",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LedgerRefundCard(
    refunds: List<RefundMatch>,
    failed: List<FailedPayment>,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Refunds & failed payments",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Rough matches from SMS wording; check with your bank. Tela never contacts a bank or files a dispute.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            if (refunds.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Refund matched", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                refunds.take(5).forEach { match ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            text = "${formatMoney(match.refund.amount)} back • ${match.refund.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Matches debit of ${formatMoney(match.original.amount)} on " +
                                TelephonyFormatting.formatMessageTime(match.original.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (failed.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Failed or declined payments", style = MaterialTheme.typography.labelLarge, color = scheme.error)
                failed.take(5).forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            text = item.amount?.let { "${formatMoney(it)} • failed or declined" }
                                ?: "Failed or declined payment",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "From ${item.sender.ifBlank { "unknown sender" }} • " +
                                TelephonyFormatting.formatMessageTime(item.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Text(
                            text = item.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerFilterBar(
    query: LedgerFilterQuery,
    shownCount: Int,
    totalCount: Int,
    onChange: (LedgerFilterQuery) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query.text,
            onValueChange = { onChange(query.copy(text = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search merchant or sender") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.text.isNotEmpty()) {
                    IconButton(onClick = { onChange(query.copy(text = "")) }) {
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
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "direction-all") {
                LedgerFilterChip(
                    label = "All",
                    selected = query.direction == null,
                    onClick = { onChange(query.copy(direction = null)) },
                )
            }
            items(LedgerDirection.entries) { direction ->
                val selected = query.direction == direction
                LedgerFilterChip(
                    label = if (direction == LedgerDirection.MONEY_IN) "Money in" else "Money out",
                    selected = selected,
                    onClick = { onChange(query.copy(direction = if (selected) null else direction)) },
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LedgerCategory.entries) { category ->
                val selected = category in query.categories
                LedgerFilterChip(
                    label = category.label,
                    selected = selected,
                    onClick = {
                        onChange(
                            query.copy(
                                categories = if (selected) {
                                    query.categories - category
                                } else {
                                    query.categories + category
                                },
                            ),
                        )
                    },
                )
            }
        }
        if (query.isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Showing $shownCount of $totalCount transactions",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onChange(LedgerFilterQuery()) }) { Text("Clear filters") }
            }
        }
    }
}

@Composable
private fun LedgerFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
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

/** When "Remind" fires for a detected bill: the parsed due date, or tomorrow 9:00 am. */
private fun billRemindAt(bill: DetectedBill, nowMs: Long = System.currentTimeMillis()): Long {
    val due = bill.nextDueEpochMs
    return if (due != null && due > nowMs) due else tomorrowMorningEpochMs(nowMs)
}

private fun tomorrowMorningEpochMs(nowMs: Long = System.currentTimeMillis()): Long {
    val calendar = Calendar.getInstance().apply {
        timeInMillis = nowMs
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return calendar.timeInMillis
}

@Composable
private fun LedgerBudgetEditorDialog(
    viewModel: TelaViewModel,
    onDismiss: () -> Unit,
) {
    val existing = remember {
        viewModel.ledgerBudgets().associateBy { it.category }
    }
    val inputs = remember {
        androidx.compose.runtime.mutableStateMapOf<LedgerCategory, String>().apply {
            LedgerCategory.entries.forEach { category ->
                existing[category]?.let { budget ->
                    put(
                        category,
                        if (budget.monthlyLimit % 1.0 == 0.0) {
                            budget.monthlyLimit.toLong().toString()
                        } else {
                            budget.monthlyLimit.toString()
                        },
                    )
                }
            }
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Monthly budgets") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Set a rupee limit per category, or leave blank for no budget. Stored encrypted on this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LedgerCategory.entries.forEach { category ->
                    androidx.compose.material3.OutlinedTextField(
                        value = inputs[category].orEmpty(),
                        onValueChange = { value ->
                            inputs[category] = value.filter { it.isDigit() || it == '.' }.take(9)
                        },
                        label = { Text(category.label) },
                        prefix = { Text("₹") },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                LedgerCategory.entries.forEach { category ->
                    val typed = inputs[category]?.trim().orEmpty()
                    val limit = typed.toDoubleOrNull()
                    if (limit != null && limit > 0.0) {
                        viewModel.setLedgerBudget(category, limit)
                    } else if (existing.containsKey(category)) {
                        viewModel.removeLedgerBudget(category)
                    }
                }
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun formatMoney(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    formatter.minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    return formatter.format(amount)
}
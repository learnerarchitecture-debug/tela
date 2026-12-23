package app.tela.sms.ui.ledger

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import app.tela.sms.data.LedgerCategory
import app.tela.sms.data.LedgerDirection
import app.tela.sms.data.LedgerTransaction
import app.tela.sms.ui.TelaViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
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

        val unusual = viewModel.unusualSpends()
        if (unusual.isNotEmpty()) {
            item(key = "unusual") {
                LedgerUnusualCard(spends = unusual)
            }
        }

        item(key = "export") {
            LedgerExportRow(viewModel = viewModel)
        }

        item(key = "list-title") {
            Text(
                text = if (transactions.isEmpty()) "No transactions parsed yet" else "Recent transactions",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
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
        } else {
            items(transactions.take(120)) { transaction ->
                LedgerTransactionRow(transaction = transaction)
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
                        "how each bank words its SMS.",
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

@Composable
private fun LedgerTransactionRow(transaction: LedgerTransaction) {
    val scheme = MaterialTheme.colorScheme
    val moneyIn = transaction.direction == LedgerDirection.MONEY_IN
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                    text = "${transaction.category.label}  •  ${transaction.sender}",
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
private fun LedgerExportRow(viewModel: TelaViewModel) {
    val scheme = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val snackbar = androidx.compose.material3.SnackbarHostState()
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(viewModel.ledgerCsv().toByteArray())
                        }
                    }
                }
                // Snackbar feedback is shown by the parent; keep it silent here.
                result
            }
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLow,
        onClick = { launcher.launch("tela-ledger.csv") },
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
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
package app.tela.sms.ui.ledger

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tela.sms.data.LedgerCategory
import app.tela.sms.data.LedgerDirection
import app.tela.sms.data.LedgerTransaction
import app.tela.sms.ui.TelaViewModel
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

private fun formatMoney(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    formatter.minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    return formatter.format(amount)
}
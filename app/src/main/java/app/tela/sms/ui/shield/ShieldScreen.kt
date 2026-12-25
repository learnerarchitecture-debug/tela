package app.tela.sms.ui.shield

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.data.Conversation
import app.tela.sms.data.ShieldDigest
import app.tela.sms.data.ShieldSensitivity
import app.tela.sms.data.TelaCategory
import app.tela.sms.ui.TelaViewModel
import app.tela.sms.ui.components.CategoryBadge
import app.tela.sms.ui.components.TelaAvatar
import app.tela.sms.ui.components.categoryIcon
import app.tela.sms.ui.theme.LocalTelaDarkTheme
import app.tela.sms.ui.theme.TelaSaffron
import app.tela.sms.ui.theme.TelaSignal
import app.tela.sms.ui.theme.categoryTone

@Composable
fun ShieldScreen(
    viewModel: TelaViewModel,
    onOpenConversation: (String) -> Unit,
) {
    val conversations = viewModel.conversations
    val incomingCount = conversations.sumOf { conversation ->
        conversation.messages.count { !it.isOutgoing }
    }
    val flagged = viewModel.flaggedConversations()
    val counts = viewModel.categoryCounts()
    val shieldOn = viewModel.shieldEnabled

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Tela Shield",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "On-device scam and spam checks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "hero") {
            ShieldHeroCard(
                incomingCount = incomingCount,
                flaggedCount = flagged.size,
                shieldOn = shieldOn,
            )
        }

        item(key = "categories") {
            CategoryBreakdown(counts = counts, totalConversations = conversations.size)
        }

        item(key = "adaptive") {
            AdaptiveLearningCard(viewModel = viewModel)
        }

        item(key = "sensitivity") {
            ShieldSensitivityCard(viewModel = viewModel)
        }

        item(key = "digest") {
            ShieldDigestCard(viewModel = viewModel, conversations = conversations)
        }

        item(key = "flagged-title") {
            SectionTitle(
                title = "Needs your attention",
                subtitle = if (flagged.isEmpty()) {
                    "No conversations are currently flagged."
                } else {
                    "Tap a flagged conversation to review it. You can trust the sender or block them."
                },
            )
        }

        if (flagged.isEmpty()) {
            item(key = "flagged-empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    Text(
                        text = "Nothing flagged right now. New suspicious messages will appear here with a plain-English reason.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            flagged.forEach { conversation ->
                item(key = "flagged-${conversation.id}") {
                    FlaggedRow(
                        conversation = conversation,
                        onClick = { onOpenConversation(conversation.id) },
                    )
                }
            }
        }

        val campaigns = viewModel.massScamCampaigns()
        if (campaigns.isNotEmpty()) {
            item(key = "mass-scam") {
                MassScamCard(campaigns = campaigns)
            }
        }

        val duplicates = viewModel.duplicateSenders()
        if (duplicates.isNotEmpty()) {
            item(key = "dup-senders") {
                DuplicateSenderCard(duplicates = duplicates)
            }
        }

        item(key = "scam-education") {
            ScamEducationCard()
        }

        item(key = "how") {
            HowShieldDecides()
        }

        item(key = "report") {
            FraudReportingCard()
        }
    }
}

@Composable
private fun MassScamCard(campaigns: List<app.tela.sms.data.MassScamDetector.Campaign>) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.errorContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.30f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Coordinated scam waves",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "The same message is arriving from several different senders. Treat these with extra care.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.height(10.dp))
            campaigns.take(5).forEach { campaign ->
                Text(
                    text = "• ${campaign.senderCount} senders — \"${campaign.sampleMessage.take(60)}…\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onErrorContainer,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun DuplicateSenderCard(duplicates: List<app.tela.sms.data.DuplicateSenderDetector.Duplicate>) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Numbers used under multiple names",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            duplicates.take(5).forEach { duplicate ->
                Text(
                    text = "• ${duplicate.names.joinToString(" / ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ScamEducationCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Know the scams",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Short explainers for the patterns Shield watches for. Bundled on-device, no cloud.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            app.tela.sms.data.ScamEducation.cards.forEach { card ->
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = card.howItWorks,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = "What to do: ${card.whatToDo}",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ShieldHeroCard(
    incomingCount: Int,
    flaggedCount: Int,
    shieldOn: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF232B9D), Color(0xFF101A4E), Color(0xFF0B5E6B)),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val topRight = Offset(size.width * 0.92f, size.height * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(TelaSignal.copy(alpha = 0.28f), Color.Transparent),
                    center = topRight,
                    radius = size.width * 0.55f,
                ),
                radius = size.width * 0.55f,
                center = topRight,
            )
            val bottomLeft = Offset(size.width * 0.05f, size.height * 0.95f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(TelaSaffron.copy(alpha = 0.20f), Color.Transparent),
                    center = bottomLeft,
                    radius = size.width * 0.5f,
                ),
                radius = size.width * 0.5f,
                center = bottomLeft,
            )
        }

        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = TelaSignal,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (shieldOn) "Shield is active" else "Shield is paused",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Text(
                        text = if (shieldOn) {
                            "Checking real incoming SMS on this phone — no network needed"
                        } else {
                            "Turn Shield back on in Settings to resume scanning"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB9C4EC),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HeroStat(
                    value = incomingCount.toString(),
                    label = "Messages scanned",
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    value = flaggedCount.toString(),
                    label = "Flagged threads",
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    value = "0",
                    label = "Sent to cloud",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFC3CDF0),
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun CategoryBreakdown(
    counts: Map<TelaCategory, Int>,
    totalConversations: Int,
) {
    val dark = LocalTelaDarkTheme.current
    val denominator = totalConversations.coerceAtLeast(1)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Categories",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Every conversation gets one clear label.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))

            TelaCategory.entries.forEachIndexed { index, category ->
                val tone = categoryTone(category, dark)
                val count = counts[category] ?: 0
                if (index > 0) Spacer(modifier = Modifier.height(13.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(tone.container),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = categoryIcon(category),
                            contentDescription = null,
                            tint = tone.content,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (count == 1) "1 thread" else "$count threads",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { count.toFloat() / denominator },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50)),
                            color = tone.content,
                            trackColor = tone.container.copy(alpha = 0.55f),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlaggedRow(
    conversation: Conversation,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = if (conversation.category == TelaCategory.FRAUD) {
        scheme.error.copy(alpha = 0.38f)
    } else {
        scheme.tertiary.copy(alpha = 0.30f)
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = scheme.surface,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TelaAvatar(
                initials = conversation.initials,
                colorIndex = conversation.avatarColorIndex,
                size = 44.dp,
            )
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    CategoryBadge(category = conversation.category, showIcon = false)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = conversation.categoryReason ?: conversation.preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private data class DecisionRule(
    val icon: ImageVector,
    val title: String,
    val body: String,
)

private val decisionRules = listOf(
    DecisionRule(
        icon = Icons.Rounded.Tag,
        title = "Sender header check",
        body = "Reads DLT-style headers such as JD-BNBANK or AD-KALAKRT for service versus promotional signals.",
    ),
    DecisionRule(
        icon = Icons.Rounded.Gavel,
        title = "Indian scam patterns",
        body = "KYC and electricity-bill threats, parcel or customs lures, digital arrest, loan and job scams.",
    ),
    DecisionRule(
        icon = Icons.Rounded.Link,
        title = "Link risk",
        body = "Shortened links and APK install links raise the risk score immediately.",
    ),
    DecisionRule(
        icon = Icons.Rounded.Lock,
        title = "OTP guardrails",
        body = "Codes get their own category and any request to share an OTP is treated as fraud.",
    ),
    DecisionRule(
        icon = Icons.Rounded.Shield,
        title = "Adaptive learning",
        body = "Your Trust / Not spam / Block choices and replies tune bounded sender and word weights on this phone.",
    ),
    DecisionRule(
        icon = Icons.Rounded.Gavel,
        title = "Offline scam blocklist",
        body = "Curated high-confidence patterns for KYC, OTP, digital arrest, parcel, loan, job, investment and UPI scams. No trained model is shipped yet.",
    ),
    DecisionRule(
        icon = Icons.Rounded.Warning,
        title = "Sender spoof heuristics",
        body = "Checks for brand-header/link mismatch, phone numbers impersonating institutions, and cross-brand link claims. These are risk signals, not proof.",
    ),
)

@Composable
private fun HowShieldDecides() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "How Tela Shield decides",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))
            decisionRules.forEachIndexed { index, rule ->
                if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = rule.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rule.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = rule.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = "Tela Shield classifies every incoming SMS on this phone using explainable rules plus a " +
                        "bounded adaptive profile built from your Trust, Not spam, Block and reply behaviour. Hard fraud " +
                        "signals such as OTP requests, APK links and shortened links still win over learned trust. " +
                        "The profile is encrypted on-device, stores no full message bodies, and nothing is uploaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun FraudReportingCard() {
    val uriHandler = LocalUriHandler.current
    val scheme = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.errorContainer.copy(alpha = 0.55f),
        contentColor = scheme.onErrorContainer,
        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.25f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "If you suspect fraud",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "If money has already left your account or you shared an OTP, act fast: call the " +
                    "national cyber-fraud helpline 1930 and file a complaint at cybercrime.gov.in. " +
                    "You can also report junk SMS by forwarding it to 1909 or on Chakshu (Sanchar Saathi).",
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 18.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { uriHandler.openUri("tel:1930") }) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call 1930")
                }
                TextButton(onClick = { uriHandler.openUri("https://cybercrime.gov.in") }) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("cybercrime.gov.in")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { uriHandler.openUri("sms:1909") }) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report SMS to 1909")
                }
                TextButton(onClick = { uriHandler.openUri("https://sancharsaathi.gov.in") }) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sanchar Saathi")
                }
            }
        }
    }
}

@Composable
private fun AdaptiveLearningCard(viewModel: TelaViewModel) {
    val scheme = MaterialTheme.colorScheme
    val stats = viewModel.shieldStats
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Shield learns from your choices",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "When you trust a sender, mark spam as Not spam or block a sender, Shield updates a small " +
                    "encrypted profile on this phone: sender counters and word weights, never full message bodies. " +
                    "Future classifications adjust and say why in plain English.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LearnStat(stats.trustedSenders.toString(), "Trusted", Modifier.weight(1f))
                LearnStat(stats.blockedSenders.toString(), "Blocked", Modifier.weight(1f))
                LearnStat(stats.engagedSenders.toString(), "Replied", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (stats.totalSignals == 0) {
                    "No learned signals yet — ${stats.learnedTokens} word weights stored. Trust, block or reply to teach Shield."
                } else {
                    "${stats.learnedTokens} word weights learned locally. Hard fraud signals still override learned trust."
                },
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            if (stats.totalSignals > 0) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = { viewModel.resetShieldLearning() },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "Reset learned behaviour",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldSensitivityCard(viewModel: TelaViewModel) {
    val scheme = MaterialTheme.colorScheme
    val current = viewModel.shieldSensitivity
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Shield sensitivity",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "How eagerly Shield flags suspicious SMS on this phone. Changing it re-checks your " +
                    "stored messages locally; nothing is uploaded.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShieldSensitivity.entries.forEach { option ->
                    val selected = option == current
                    Surface(
                        onClick = { viewModel.updateShieldSensitivity(option) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) scheme.primary else scheme.surfaceContainerLow,
                        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.7f),
                        ),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = current.description,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ShieldDigestCard(
    viewModel: TelaViewModel,
    conversations: List<Conversation>,
) {
    val scheme = MaterialTheme.colorScheme
    val enabled = viewModel.shieldDigestEnabled
    val stats = ShieldDigest.stats(conversations, System.currentTimeMillis())
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weekly Shield digest",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "A count-only notification, at most once a week.",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = { viewModel.updateShieldDigestEnabled(it) },
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Last 7 days on this phone",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = ShieldDigest.summaryText(stats),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Counts only - no message bodies, sender names or OTP digits. 0 sent to cloud. " +
                    "When on, Tela posts one summary per week after a local Monday morning alarm " +
                    "(inexact, so it may arrive later) or the next time you open Tela.",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LearnStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

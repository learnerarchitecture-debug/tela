package app.tela.sms.ui.onboarding

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.ui.components.TelaIconTile
import app.tela.sms.ui.components.TelaMark
import app.tela.sms.ui.components.SettledMarkTime
import app.tela.sms.ui.theme.TelaSaffron
import app.tela.sms.ui.theme.TelaSignal
import kotlinx.coroutines.launch

private data class OnboardPage(
    val eyebrow: String,
    val title: String,
    val body: String,
    val features: List<String>,
)

private val pages = listOf(
    OnboardPage(
        eyebrow = "CELLULAR-FIRST",
        title = "Your messages, on your network.",
        body = "Tela reads and sends real SMS over cellular once it is your default SMS app — no account, no Tela server, and no data plan needed for SMS. Dual-SIM ready for India.",
        features = listOf(
            "SMS works even without mobile data",
            "Real inbox, sending and delivery reports",
            "Designed for Indian networks and numbering",
        ),
    ),
    OnboardPage(
        eyebrow = "TELA SHIELD",
        title = "Spam and fraud, flagged on your phone.",
        body = "Tela Shield's on-device rule engine classifies real incoming SMS — KYC scams, fake parcel alerts, electricity-bill threats and OTP theft — with a plain-English reason for every flag. Message text never leaves your phone.",
        features = listOf(
            "Real inbox classifier runs on-device",
            "KYC, parcel and bill-scam patterns",
            "OTP masking on the lock screen",
        ),
    ),
    OnboardPage(
        eyebrow = "PRIVATE BY DESIGN",
        title = "Local first. Source from v1.1.",
        body = "Tela reads and sends real SMS on your phone and sends MMS picture messages, with no ads, no trackers and no cloud inbox. Tela Vault encrypts Tela's local settings, drafts and backups with Android Keystore, and app lock is available in Settings. The source is public, with GPL-3.0 planned from v1.1.",
        features = listOf(
            "No ads, trackers or cloud inbox",
            "Encrypted Vault & app lock",
            "Developed by Ayush Gupta.",
        ),
    ),
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 22.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TelaIconTile(
                modifier = Modifier.size(40.dp),
                cornerRadius = 12.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "tela",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                letterSpacing = (-0.8).sp,
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onFinish,
                modifier = Modifier.alpha(if (currentPage == pages.lastIndex) 0f else 1f),
            ) {
                Text(text = "Skip")
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            pageSpacing = 18.dp,
        ) { pageIndex ->
            val page = pages[pageIndex]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.weight(0.12f))
                OnboardingArt(pageIndex = pageIndex)
                Spacer(modifier = Modifier.height(22.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = page.eyebrow,
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = page.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 23.sp,
                )
                Spacer(modifier = Modifier.height(18.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    page.features.forEach { feature ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = feature,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(0.18f))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pages.size) { index ->
                val selected = pagerState.currentPage == index
                val indicatorWidth by animateDpAsState(
                    targetValue = if (selected) 28.dp else 8.dp,
                    label = "page_indicator",
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(8.dp)
                        .width(indicatorWidth)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                )
            }
        }

        Button(
            onClick = {
                if (currentPage < pages.lastIndex) {
                    scope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                } else {
                    onFinish()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Text(
                text = if (currentPage == pages.lastIndex) "Explore Tela" else "Continue",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Alpha build • Set Tela as your default SMS app to read and send real SMS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun OnboardingArt(pageIndex: Int) {
    when (pageIndex) {
        0 -> CellularArt()
        1 -> ShieldArt()
        else -> PrivacyArt()
    }
}

@Composable
private fun CellularArt() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(248.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF232B9D), Color(0xFF101A4E), Color(0xFF0B5E6B)),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.43f)
            listOf(0.24f, 0.37f, 0.50f).forEach { fraction ->
                drawCircle(
                    color = TelaSignal.copy(alpha = 0.17f),
                    radius = size.minDimension * fraction,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }
            drawCircle(
                color = TelaSaffron.copy(alpha = 0.95f),
                radius = 4.5.dp.toPx(),
                center = Offset(size.width * 0.80f, size.height * 0.22f),
            )
            drawCircle(
                color = TelaSignal.copy(alpha = 0.9f),
                radius = 3.5.dp.toPx(),
                center = Offset(size.width * 0.17f, size.height * 0.32f),
            )
        }

        Icon(
            imageVector = Icons.Rounded.SignalCellularAlt,
            contentDescription = null,
            tint = TelaSignal,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(18.dp)
                .size(24.dp),
        )
        Icon(
            imageVector = Icons.Rounded.SimCard,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.62f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp)
                .size(22.dp),
        )

        TelaMark(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 26.dp)
                .size(126.dp),
            time = SettledMarkTime,
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("SMS", "MMS", "DUAL SIM").forEach { label ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.12f),
                    contentColor = Color.White,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldArt() {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(248.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(scheme.primaryContainer, scheme.secondaryContainer),
                ),
            ),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 20.dp)
                .size(106.dp)
                .clip(CircleShape)
                .background(scheme.surface.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(56.dp),
            )
        }

        FloatChip(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 16.dp),
            icon = Icons.Rounded.Lock,
            text = "OTP protected",
            contentColor = scheme.secondary,
        )
        FloatChip(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 16.dp, top = 16.dp),
            icon = Icons.Rounded.Shield,
            text = "On-device",
            contentColor = scheme.primary,
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = scheme.surface,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier.size(17.dp),
                )
                Column {
                    Text(
                        text = "Likely fraud · flagged",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.error,
                    )
                    Text(
                        text = "KYC request + shortened link",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacyArt() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(248.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF141C5C), Color(0xFF102A5C), Color(0xFF0B4B5B)),
                ),
            ),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TelaIconTile(
                modifier = Modifier.size(82.dp),
                cornerRadius = 22.dp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "tela",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
            )
            Text(
                text = "Private by design",
                color = Color(0xFFB4C0E8),
                style = MaterialTheme.typography.bodySmall,
            )
        }

        FloatChip(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 16.dp),
            icon = Icons.Rounded.Lock,
            text = "Local SMS on your phone",
            contentColor = TelaSignal,
        )
        FloatChip(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            icon = Icons.Rounded.Code,
            text = "Source code",
            contentColor = TelaSaffron,
        )
    }
}

@Composable
private fun FloatChip(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    text: String,
    contentColor: Color,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        contentColor = contentColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

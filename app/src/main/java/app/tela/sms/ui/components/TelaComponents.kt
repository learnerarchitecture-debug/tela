package app.tela.sms.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.data.Message
import app.tela.sms.data.TelaCategory
import app.tela.sms.ui.theme.AvatarPalette
import app.tela.sms.ui.theme.LocalTelaDarkTheme
import app.tela.sms.ui.theme.categoryTone

fun categoryIcon(category: TelaCategory): ImageVector = when (category) {
    TelaCategory.PERSONAL -> Icons.Rounded.Person
    TelaCategory.OTP -> Icons.Rounded.Lock
    TelaCategory.TRANSACTIONS -> Icons.Rounded.AccountBalance
    TelaCategory.PROMOTIONS -> Icons.Rounded.LocalOffer
    TelaCategory.SPAM -> Icons.Rounded.Report
    TelaCategory.FRAUD -> Icons.Rounded.Warning
}

@Composable
fun CategoryBadge(
    category: TelaCategory,
    modifier: Modifier = Modifier,
    showIcon: Boolean = true,
) {
    val dark = LocalTelaDarkTheme.current
    val tone = categoryTone(category, dark)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = tone.container,
        contentColor = tone.content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showIcon) {
                Icon(
                    imageVector = categoryIcon(category),
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = category.label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun TelaAvatar(
    initials: String,
    colorIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    val paletteColor = AvatarPalette[Math.floorMod(colorIndex, AvatarPalette.size)]
    Box(
        modifier = modifier
            .size(size)
            .background(paletteColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.34f).sp,
            letterSpacing = 0.3.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
fun UnreadCountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** Short preview line used in conversation rows. */
fun Message.previewLine(): String = body.replace('\n', ' ').trim()

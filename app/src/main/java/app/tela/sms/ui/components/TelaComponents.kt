package app.tela.sms.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    photoUri: String? = null,
) {
    val paletteColor = AvatarPalette[Math.floorMod(colorIndex, AvatarPalette.size)]
    val context = LocalContext.current
    var photo by remember(photoUri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photoUri) {
        photo = if (photoUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(photoUri)
                    context.applicationContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeStream(stream, null, bounds)
                        val sample = contactPhotoSample(bounds.outWidth, bounds.outHeight)
                        context.applicationContext.contentResolver.openInputStream(uri)?.use { second ->
                            BitmapFactory.decodeStream(
                                second,
                                null,
                                BitmapFactory.Options().apply {
                                    inSampleSize = sample
                                    inPreferredConfig = Bitmap.Config.RGB_565
                                },
                            )
                        }
                    }
                }.getOrNull()
            }
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(paletteColor),
        contentAlignment = Alignment.Center,
    ) {
        val image = photo
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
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
}

/** Keeps contact photo decoding small so a row of avatars stays light. */
internal fun contactPhotoSample(width: Int, height: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    while (width / (sample * 2) >= 192 || height / (sample * 2) >= 192) {
        sample *= 2
    }
    return sample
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

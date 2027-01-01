package app.tela.sms.ui.chat

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.tela.sms.data.MessageAttachment
import app.tela.sms.telephony.MmsParts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Full-screen viewer for photos stored with MMS messages. Supports pinch-zoom,
 * double-tap zoom, swiping between the conversation's photos, sharing a local
 * copy and saving a copy where the user chooses. Videos and other files still
 * open in another app after confirmation; Tela does not bundle a video player.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MmsAttachmentViewerDialog(
    attachments: List<MessageAttachment>,
    initialPartId: Long,
    onDismiss: () -> Unit,
) {
    if (attachments.isEmpty()) return
    val initialPage = attachments.indexOfFirst { it.partId == initialPartId }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { attachments.size })
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var zoomedPartId by remember { mutableStateOf<Long?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var pendingSave by remember { mutableStateOf<MessageAttachment?>(null) }
    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val attachment = pendingSave
        pendingSave = null
        if (uri != null && attachment != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(MmsParts.partUri(attachment.partId))?.use { input ->
                            context.contentResolver.openOutputStream(uri)?.use { output ->
                                input.copyTo(output)
                                true
                            } ?: false
                        } ?: false
                    }.getOrDefault(false)
                }
                status = if (saved) "Saved a copy to the location you chose." else "Could not save this attachment."
            }
        }
    }
    LaunchedEffect(status) {
        if (status != null) {
            delay(2800)
            status = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = zoomedPartId == null,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val attachment = attachments[page]
                ZoomableAttachmentImage(
                    attachment = attachment,
                    onZoomChanged = { zoomed ->
                        if (zoomed) {
                            zoomedPartId = attachment.partId
                        } else if (zoomedPartId == attachment.partId) {
                            zoomedPartId = null
                        }
                    },
                )
            }

            val current = attachments.getOrNull(pagerState.currentPage)
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close photo viewer",
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = current?.label ?: "Photo",
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (attachments.size > 1) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${attachments.size}",
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            val attachment = current ?: return@IconButton
                            scope.launch {
                                val uri = withContext(Dispatchers.IO) {
                                    MmsParts.openableUri(context, attachment)
                                }
                                if (uri == null) {
                                    status = "This attachment is not available on this phone."
                                    return@launch
                                }
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = attachment.contentType
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                val chooser = Intent.createChooser(send, "Share photo")
                                if (context !is android.app.Activity) {
                                    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(chooser) }.onFailure {
                                    status = "No app available to share this photo."
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share photo",
                            tint = Color.White,
                        )
                    }
                    IconButton(
                        onClick = {
                            val attachment = current ?: return@IconButton
                            pendingSave = attachment
                            val name = viewerFileName(attachment)
                            runCatching { saveLauncher.launch(name) }.onFailure {
                                pendingSave = null
                                status = "No file picker available."
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SaveAlt,
                            contentDescription = "Save a copy",
                            tint = Color.White,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                status?.let { message ->
                    Text(
                        text = message,
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                if (zoomedPartId != null) {
                    Text(
                        text = "Pinch to zoom, drag to move, double-tap or pinch back to fit",
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                } else if (attachments.size > 1) {
                    Text(
                        text = "Swipe for more photos in this conversation",
                        color = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                } else {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

@Composable
private fun ZoomableAttachmentImage(
    attachment: MessageAttachment,
    onZoomChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember(attachment.partId) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(attachment.partId) { mutableStateOf(false) }
    val scale = remember(attachment.partId) { mutableFloatStateOf(1f) }
    val offset = remember(attachment.partId) { mutableStateOf(Offset.Zero) }
    var containerSize by remember(attachment.partId) { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(attachment.partId) {
        bitmap = null
        failed = false
        val loaded = withContext(Dispatchers.IO) {
            MmsParts.loadBitmap(context.applicationContext, attachment.partId)
        }
        bitmap = loaded
        failed = loaded == null
    }
    LaunchedEffect(scale.floatValue) {
        onZoomChanged(scale.floatValue > 1.01f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it },
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        when {
            image != null -> Image(
                bitmap = image.asImageBitmap(),
                contentDescription = attachment.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale.floatValue
                        scaleY = scale.floatValue
                        translationX = offset.value.x
                        translationY = offset.value.y
                    }
                    .pointerInput(attachment.partId, image) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale.floatValue * zoom).coerceIn(1f, 5f)
                            scale.floatValue = nextScale
                            if (nextScale > 1f) {
                                val maxX = (containerSize.width * (nextScale - 1f)) / 2f
                                val maxY = (containerSize.height * (nextScale - 1f)) / 2f
                                offset.value = Offset(
                                    (offset.value.x + pan.x).coerceIn(-maxX, maxX),
                                    (offset.value.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            } else {
                                offset.value = Offset.Zero
                            }
                        }
                    }
                    .pointerInput(attachment.partId, image) {
                        detectTapGestures(
                            onDoubleTap = {
                                scale.floatValue = if (abs(scale.floatValue - 1f) < 0.05f) 2.5f else 1f
                                if (scale.floatValue <= 1.01f) offset.value = Offset.Zero
                            },
                        )
                    },
            )
            failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                )
                Text(
                    text = "Image not available on this phone",
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            else -> CircularProgressIndicator(color = Color.White)
        }
    }
}

private fun viewerFileName(attachment: MessageAttachment): String {
    val base = (attachment.name ?: "tela-photo")
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
        .take(80)
        .ifBlank { "tela-photo" }
    if (base.contains('.')) return base
    val extension = when {
        attachment.contentType.equals("image/png", ignoreCase = true) -> "png"
        attachment.contentType.equals("image/webp", ignoreCase = true) -> "webp"
        attachment.contentType.equals("image/gif", ignoreCase = true) -> "gif"
        else -> "jpg"
    }
    return "$base.$extension"
}

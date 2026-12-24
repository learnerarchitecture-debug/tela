package app.tela.sms.ui.launch

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tela.sms.R
import app.tela.sms.ui.components.TelaMark
import app.tela.sms.ui.components.easeOutCubic
import app.tela.sms.ui.components.timelineProgress

private const val LaunchIntroDuration = 2.15f

/**
 * Tela opening sequence, rendered in Compose so it is frame-synchronous with the
 * brand storyboard:
 *   0.10–0.50s  bubble + tail settle in
 *   0.32–0.70s  threaded "t" stem draws
 *   0.58–0.88s  crossbar draws
 *   0.72–1.02s  saffron signal dot pops
 *   0.82–1.18s  "tela" wordmark rises in
 *   1.05–1.45s  tagline fades in
 *   1.25–1.65s  footer microcopy fades in
 *   ~2.15s      hand-off to onboarding or inbox (caller fades this screen out)
 */
@Composable
fun TelaLaunchScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val time = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        try {
            time.animateTo(
                targetValue = LaunchIntroDuration,
                animationSpec = tween(durationMillis = 2150, easing = LinearEasing),
            )
        } finally {
            // Never let the launch overlay hold the UI if the animation is interrupted.
            onFinished()
        }
    }

    val t = time.value
    val wordAlpha = easeOutCubic(timelineProgress(t, 0.82f, 1.18f))
    val taglineAlpha = easeOutCubic(timelineProgress(t, 1.05f, 1.45f))
    val footerAlpha = easeOutCubic(timelineProgress(t, 1.25f, 1.65f))

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF060A22),
                        0.52f to Color(0xFF101A4E),
                        1f to Color(0xFF08374E),
                    ),
                ),
            ),
    ) {
        // Ambient teal + violet glows, matching the brand sheet.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topRight = Offset(size.width * 0.92f, size.height * 0.10f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3D2FE3C8), Color.Transparent),
                    center = topRight,
                    radius = size.width * 0.72f,
                ),
                radius = size.width * 0.72f,
                center = topRight,
            )
            val bottomLeft = Offset(size.width * 0.05f, size.height * 0.88f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3D5F4CFF), Color.Transparent),
                    center = bottomLeft,
                    radius = size.width * 0.78f,
                ),
                radius = size.width * 0.78f,
                center = bottomLeft,
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(0.30f))

            TelaMark(
                modifier = Modifier.size(188.dp),
                time = t,
                showGlow = true,
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "tela",
                color = Color.White,
                style = TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = 66.sp,
                    lineHeight = 68.sp,
                    letterSpacing = (-2.5).sp,
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = wordAlpha
                    translationY = (1f - wordAlpha) * 16.dp.toPx()
                },
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.app_tagline),
                color = Color(0xFFB4C0E8),
                style = TextStyle(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    letterSpacing = 0.2.sp,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = taglineAlpha },
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "ON-DEVICE SHIELD  •  MADE FOR INDIA",
                color = Color(0xFF8E9CCB),
                style = TextStyle(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.5.sp,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = footerAlpha * 0.9f },
            )
            Spacer(modifier = Modifier.height(38.dp))
        }
    }
}

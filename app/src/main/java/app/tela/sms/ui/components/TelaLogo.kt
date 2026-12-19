package app.tela.sms.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tela.sms.ui.theme.TelaLetter
import app.tela.sms.ui.theme.TelaSaffron
import kotlin.math.min

/**
 * Pulse keyframes shared by the Compose launch screen and the brand storyboard.
 * Timeline (seconds): mark 0.10–0.50, stem 0.32–0.70, crossbar 0.58–0.88,
 * signal dot 0.72–1.02. A settled mark uses [SettledMarkTime] or any value >= 1.1.
 */
const val SettledMarkTime = 2f

fun easeOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return 1f - (1f - x) * (1f - x) * (1f - x)
}

fun easeInOut(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return 3f * x * x - 2f * x * x * x
}

fun easeOutBack(t: Float, overshoot: Float = 1.70158f): Float {
    val x = t.coerceIn(0f, 1f)
    val c3 = overshoot + 1f
    return 1f + c3 * (x - 1f) * (x - 1f) * (x - 1f) + overshoot * (x - 1f) * (x - 1f)
}

fun timelineProgress(t: Float, start: Float, end: Float): Float {
    if (t <= start) return 0f
    if (t >= end) return 1f
    return (t - start) / (end - start)
}

/** The Tela mark in a 108 x 108 coordinate space, shared by every drawing routine. */
private object MarkGeometry {
    val bubble: Path = Path().apply {
        addRoundRect(
            RoundRect(
                left = 28f, top = 33f, right = 78f, bottom = 68f,
                cornerRadius = CornerRadius(13f, 13f),
            ),
        )
    }
    val tail: Path = Path().apply {
        moveTo(40f, 65f)
        cubicTo(39.5f, 71f, 37.5f, 77f, 34f, 82f)
        cubicTo(40.5f, 79.5f, 48f, 74.5f, 53f, 67f)
        close()
    }
    val stem: Path = Path().apply {
        moveTo(54f, 40.5f)
        lineTo(54f, 58f)
        cubicTo(54f, 63f, 57.8f, 65f, 64.2f, 62.4f)
    }
    val crossbar: Path = Path().apply {
        moveTo(44.5f, 47.5f)
        lineTo(64.5f, 47.5f)
    }
}

/**
 * Animated Tela emblem: white speech bubble, threaded "t" drawn with path trims,
 * and the saffron signal dot. Pass [time] in seconds (0..2.6) for the intro;
 * omit it (or use [SettledMarkTime]) for the static mark.
 */
@Composable
fun TelaMark(
    modifier: Modifier = Modifier,
    time: Float = SettledMarkTime,
    showGlow: Boolean = true,
    bubbleColor: Color = Color.White,
    letterColor: Color = TelaLetter,
    dotColor: Color = TelaSaffron,
) {
    Canvas(modifier = modifier) {
        drawTelaMark(
            time = time,
            showGlow = showGlow,
            bubbleColor = bubbleColor,
            letterColor = letterColor,
            dotColor = dotColor,
        )
    }
}

private fun DrawScope.drawTelaMark(
    time: Float,
    showGlow: Boolean,
    bubbleColor: Color,
    letterColor: Color,
    dotColor: Color,
) {
    val unit = size.minDimension / 108f
    val markP = easeOutCubic(timelineProgress(time, 0.10f, 0.50f))
    if (markP <= 0f) return

    val appear = markP
    val scale = 0.82f + 0.18f * markP
    val pixelScale = scale * unit
    val left = (size.width - 108f * unit) / 2f
    val top = (size.height - 108f * unit) / 2f
    val centerX = left + 54f * unit
    val centerY = top + 54f * unit

    if (showGlow) {
        val glowColor = Color(0xFF2FE3C8).copy(alpha = 0.26f * appear)
        val glowRadius = 62f * unit * scale
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor, glowColor.copy(alpha = 0.08f * appear), Color.Transparent),
                center = Offset(centerX, centerY + 2f * unit),
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = Offset(centerX, centerY + 2f * unit),
        )
    }

    // Translate so the mark's centre (54,54) lands at the canvas centre, then scale
    // the unit-space geometry to pixels. Coordinates inside remain in 108-space.
    withTransform({
        translate(
            left = centerX - 54f * pixelScale,
            top = centerY - 54f * pixelScale,
        )
        scale(scaleX = pixelScale, scaleY = pixelScale, pivot = Offset.Zero)
    }) {
        val bubbleAlpha = appear
        drawPath(MarkGeometry.bubble, bubbleColor.copy(alpha = bubbleAlpha))
        drawPath(MarkGeometry.tail, bubbleColor.copy(alpha = bubbleAlpha))

        val stemP = easeInOut(timelineProgress(time, 0.32f, 0.70f))
        val crossP = easeInOut(timelineProgress(time, 0.58f, 0.88f))
        drawTrimmedPath(MarkGeometry.stem, stemP, letterColor.copy(alpha = appear))
        drawTrimmedPath(MarkGeometry.crossbar, crossP, letterColor.copy(alpha = appear))

        val dotP = easeOutBack(timelineProgress(time, 0.72f, 1.02f))
        if (dotP > 0f) {
            drawCircle(
                color = dotColor.copy(alpha = min(1f, appear * 1.2f)),
                radius = 5.2f * dotP,
                center = Offset(76f, 26.5f),
            )
        }
    }
}

private fun DrawScope.drawTrimmedPath(path: Path, fraction: Float, color: Color) {
    if (fraction <= 0f) return
    val stroke = Stroke(width = 5.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    if (fraction >= 1f) {
        drawPath(path = path, color = color, style = stroke)
        return
    }
    val measure = PathMeasure()
    measure.setPath(path, forceClosed = false)
    val segment = Path()
    if (measure.getSegment(0f, measure.length * fraction, segment, startWithMoveTo = true)) {
        drawPath(path = segment, color = color, style = stroke)
    }
}

/** Squircle Tela app tile used in headers, onboarding and Settings. */
@Composable
fun TelaIconTile(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 13.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF292EA6), Color(0xFF151B64), Color(0xFF0B6C7A)),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            ),
    ) {
        TelaMark(
            modifier = Modifier.fillMaxSize(),
            time = SettledMarkTime,
            showGlow = false,
        )
    }
}

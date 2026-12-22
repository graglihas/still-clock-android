package app.stillclock

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

@Composable
fun ClockFace(
    face: Face,
    reading: ClockReading,
    palette: ClockPalette,
    animate: Boolean,
    stacked: Boolean,
    digitScale: DigitScale,
    modifier: Modifier = Modifier,
) {
    val digits = remember(reading.digits, stacked) {
        if (stacked) reading.digits.split(':').map { it.padStart(2, '0') } else listOf(reading.digits)
    }
    val localized = remember(reading.localizedDigits, reading.localizedZero, stacked) {
        if (stacked) reading.localizedDigits.split(':').map { it.padStart(2, reading.localizedZero) }
        else listOf(reading.localizedDigits)
    }

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val widest = digits.maxOf(::widthUnits)
        val widthBudget = minOf(maxWidth, 780.dp)
        val gap = minOf(14.dp, maxHeight * .026f)
        val captionBudget = if (reading.period.isEmpty()) 0.dp else minOf(38.dp, maxHeight * .20f)
        val rowBudget = (maxHeight - captionBudget - gap * (digits.size - 1)) / digits.size
        val height = minOf(rowBudget, widthBudget / widest) * .88f
        if (height < 8.dp) return@BoxWithConstraints

        val horizontal = minOf(digitScale.width / 100f, widthBudget.value / (height.value * widest))
        val vertical = minOf(digitScale.height / 100f, rowBudget.value / height.value)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            digits.forEachIndexed { index, text ->
                val width = height * widthUnits(text)
                Box(Modifier.size(width * horizontal, height * vertical), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.requiredSize(width, height).graphicsLayer {
                            scaleX = horizontal
                            scaleY = vertical
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        when (face) {
                            Face.Basic -> BasicFace(localized[index], palette, height)
                            Face.Flip -> FlipFace(localized[index], palette, animate, Modifier.size(width, height))
                            Face.Filament -> FilamentFace(text, palette, Modifier.size(width, height))
                        }
                    }
                }
            }
            if (reading.period.isNotEmpty()) {
                val captionSize = minOf((height * .17f).coerceIn(9.dp, 22.dp), captionBudget * .59f)
                Text(
                    reading.period,
                    color = palette.muted,
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = with(LocalDensity.current) { captionSize.toSp() },
                        letterSpacing = .08.em,
                        lineHeight = 1.em,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BasicFace(digits: String, palette: ClockPalette, height: Dp) {
    Text(
        text = digits,
        color = palette.text,
        maxLines = 1,
        softWrap = false,
        style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = with(LocalDensity.current) { height.toSp() },
            letterSpacing = (-.055).em,
            fontFeatureSettings = "tnum",
            lineHeight = 1.em,
            textDirection = TextDirection.Ltr,
        ),
    )
}

internal fun widthUnits(value: String): Float {
    val colons = value.count { it == ':' }
    return (value.length - colons) * .73f + colons * .34f
}

private data class FlipDigits(val old: String, val new: String)

@Composable
private fun FlipFace(digits: String, palette: ClockPalette, animate: Boolean, modifier: Modifier) {
    var cards by remember { mutableStateOf(FlipDigits(digits, digits)) }
    val fraction = remember { Animatable(1f) }
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            fontFeatureSettings = "tnum"
        }
    }
    LaunchedEffect(digits, animate) {
        val previous = cards.new
        if (animate && previous != digits && previous.length == digits.length) {
            fraction.snapTo(0f)
            cards = FlipDigits(previous, digits)
            fraction.animateTo(1f, tween(durationMillis = 230, easing = LinearEasing))
        } else {
            cards = FlipDigits(digits, digits)
            fraction.snapTo(1f)
        }
    }

    Canvas(modifier) {
        val active = cards
        val frame = fraction.value
        val h = size.height
        val unit = size.width / widthUnits(active.new)
        val mid = h * .5f
        paint.textSize = h * .79f
        paint.color = palette.text.toArgb()
        val baseline = mid - (paint.ascent() + paint.descent()) * .5f
        var x = 0f

        active.new.indices.forEach { index ->
            if (active.new[index] == ':') {
                drawSeparator(palette.muted, x + unit * .17f, h, h * .033f)
                x += unit * .34f
            } else {
                val left = x + unit * .037f
                val width = unit * .656f
                val center = left + width * .5f
                val right = left + width
                val round = CornerRadius(h * .084f)
                val flip = frame < 1f && active.old[index] != active.new[index]
                drawRoundRect(palette.panel, Offset(left, 0f), Size(width, h), round)

                clipRect(left, 0f, right, mid) {
                    drawDigit(active.new, index, center, baseline, paint)
                }
                clipRect(left, mid, right, h) {
                    drawDigit(if (flip) active.old else active.new, index, center, baseline, paint)
                }
                if (flip && frame < .5f) {
                    scale(1f, 1f - frame * 2f, Offset(center, mid)) {
                        clipRect(left, 0f, right, mid) {
                            drawRoundRect(palette.panel, Offset(left, 0f), Size(width, h), round)
                            drawDigit(active.old, index, center, baseline, paint)
                        }
                    }
                } else if (flip && frame > .5f) {
                    scale(1f, (frame - .5f) * 2f, Offset(center, mid)) {
                        clipRect(left, mid, right, h) {
                            drawRoundRect(palette.panel, Offset(left, 0f), Size(width, h), round)
                            drawDigit(active.new, index, center, baseline, paint)
                        }
                    }
                }
                drawRoundRect(palette.outline.copy(alpha = .55f), Offset(left + .5f, .5f),
                    Size(width - 1f, h - 1f), round, style = Stroke(width = 1f))
                drawLine(palette.background.copy(alpha = .75f), Offset(left, mid), Offset(right, mid),
                    strokeWidth = (h * .009f).coerceIn(1f, 3f))
                x += unit * .73f
            }
        }
    }
}

private fun DrawScope.drawDigit(value: String, index: Int, center: Float, baseline: Float, paint: Paint) {
    drawContext.canvas.nativeCanvas.drawText(value, index, index + 1, center, baseline, paint)
}

private fun DrawScope.drawSeparator(color: Color, x: Float, height: Float, radius: Float) {
    drawCircle(color, radius, Offset(x, height * .36f))
    drawCircle(color, radius, Offset(x, height * .64f))
}

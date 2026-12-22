package app.stillclock

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.sin
import kotlin.random.Random

private const val SCENE_FRAME_MS = 67L

private data class Particle(
    val x: Float,
    val y: Float,
    val size: Float,
    val speed: Float,
    val phase: Float,
    val appearance: Int,
)

@Composable
fun MoodScene(
    scene: Scene,
    motion: Motion,
    density: DensityChoice,
    particleSize: ParticleSize,
    palette: ClockPalette,
    running: Boolean,
) {
    if (motion == Motion.Off) return
    val particles = remember(scene, density) {
        val count = when (scene) {
            Scene.Snow -> 26
            Scene.Leaves -> 19
            Scene.Rain -> 31
        }
        val random = Random(scene.ordinal + 117)
        List(if (density == DensityChoice.Full) count * 2 else count) {
            Particle(
                random.nextFloat(), random.nextFloat(),
                .5f + random.nextFloat() * .7f, .74f + random.nextFloat() * .52f,
                random.nextFloat() * 6.283f, random.nextInt(3),
            )
        }
    }
    val colors = remember(scene, palette.dark) {
        when (scene) {
            Scene.Snow -> if (palette.dark) listOf(Color(0xFFCEDFE0), Color(0xFF97BBC3), Color.White)
                else listOf(Color(0xFF5A8093), Color(0xFF7399A0), Color(0xFF779AB0))
            Scene.Leaves -> if (palette.dark) listOf(Color(0xFFDE8958), Color(0xFFE2A649), Color(0xFFB85852))
                else listOf(Color(0xFFA34A27), Color(0xFF976413), Color(0xFFB05F4C))
            Scene.Rain -> if (palette.dark) listOf(Color(0xFF85B9CB), Color(0xFF7898B2), Color(0xFFA4BCD1))
                else listOf(Color(0xFF386B86), Color(0xFF4B83A3), Color(0xFF527486))
        }
    }
    val leaf = remember {
        Path().apply {
            moveTo(-.70f, 0f)
            cubicTo(-.32f, -.53f, .51f, -.31f, .79f, -.05f)
            cubicTo(.42f, .08f, -.10f, .55f, -.70f, 0f)
            close()
        }
    }
    val snowflake = remember {
        Path().apply {
            moveTo(0f, -1f)
            lineTo(0f, 1f)
            moveTo(-.86f, -.50f)
            lineTo(.86f, .50f)
            moveTo(-.86f, .50f)
            lineTo(.86f, -.50f)
        }
    }
    val snowStroke = remember { Stroke(width = .18f, cap = StrokeCap.Round) }
    val frame = remember(scene, motion, running) { mutableFloatStateOf(0f) }
    LaunchedEffect(frame) {
        if (motion != Motion.Animated || !running) return@LaunchedEffect
        val start = SystemClock.elapsedRealtime()
        while (isActive) {
            delay(SCENE_FRAME_MS)
            frame.floatValue = (SystemClock.elapsedRealtime() - start) / 1_000f
        }
    }

    Canvas(Modifier.fillMaxSize()) {
        val seconds = frame.floatValue
        val scale = size.minDimension
        val fall = when (scene) {
            Scene.Snow -> .038f
            Scene.Leaves -> .072f
            Scene.Rain -> .40f
        }
        particles.forEach { particle ->
            val traveled = particle.y + seconds * fall * particle.speed
            val y = (traveled % 1f) * 1.14f - .07f
            val x = when (scene) {
                Scene.Snow -> particle.x + sin(seconds * .40f + particle.phase) * .026f
                Scene.Leaves -> particle.x + sin(seconds * .71f + particle.phase) * .055f
                Scene.Rain -> particle.x - y * .15f
            }
            if (x < -.05f || x > 1.05f || y < -.05f || y > 1.05f) return@forEach
            val quiet = x >= .16f && x <= .84f && y >= .30f && y <= .70f
            val color = colors[particle.appearance].copy(alpha = if (quiet) .18f else .49f)
            val center = Offset(x * size.width, y * size.height)
            when (scene) {
                Scene.Snow -> {
                    val radius = scale * .004f * particle.size * particleSize.scale
                    if (particle.appearance == 0) {
                        scale(radius * 2.1f, radius * 2.1f, center) {
                            translate(center.x, center.y) {
                                drawPath(snowflake, color, style = snowStroke)
                            }
                        }
                    } else {
                        drawCircle(color, radius, center)
                    }
                }
                Scene.Rain -> drawLine(
                    color, center, center + Offset(-scale * .013f, scale * .046f) * particle.size,
                    strokeWidth = (scale * .0025f * particle.size).coerceAtLeast(1f),
                    cap = StrokeCap.Round,
                )
                Scene.Leaves -> {
                    val leafSize = scale * .026f * particle.size * particleSize.scale
                    translate(center.x, center.y) {
                        rotate(particle.phase * 57f + seconds * 38f * particle.speed, Offset.Zero) {
                            scale(leafSize, leafSize, Offset.Zero) { drawPath(leaf, color) }
                        }
                    }
                }
            }
        }
    }
}


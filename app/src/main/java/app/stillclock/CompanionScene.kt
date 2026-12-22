package app.stillclock

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlinx.coroutines.delay

private const val WALK_FRAME_MS = 40L
private const val WAKE_SECONDS = .65f
private const val SETTLE_SECONDS = .50f
private const val RESTING = -1f
private const val ART_WIDTH = 140f
private const val ART_HEIGHT = 60f
private const val WALL_TOP = 51f

@Composable
fun CompanionScene(
    animal: Animal,
    animalSize: AnimalSize,
    palette: ClockPalette,
    mayWalk: Boolean,
    automaticWalks: Boolean,
    walkSpeed: AnimalWalkSpeed,
    wakeInterval: AnimalWakeInterval,
    modifier: Modifier = Modifier,
) {
    val artwork = remember(animal) { companionArt(animal) }
    val stride = companionStride(animal)
    val progress = remember(animal, mayWalk) { mutableFloatStateOf(RESTING) }
    val nextWalkSpeed by rememberUpdatedState(walkSpeed)
    var walkActive by remember(animal, mayWalk) { mutableStateOf(false) }
    var atRight by rememberSaveable(animal) { mutableStateOf(true) }
    val ink = palette.muted.copy(alpha = if (palette.dark) .52f else .64f)
    val masonry = ink.copy(alpha = ink.alpha * .63f)
    val wake = {
        if (walkActive) {
            false
        } else {
            walkActive = true
            true
        }
    }

    LaunchedEffect(animal, mayWalk, automaticWalks, wakeInterval, walkActive) {
        if (mayWalk && automaticWalks && !walkActive) {
            delay(wakeInterval.restMillis)
            wake()
        }
    }
    LaunchedEffect(progress, walkActive) {
        if (!walkActive) return@LaunchedEffect
        val crossingSeconds = nextWalkSpeed.crossingSeconds
        val start = SystemClock.uptimeMillis()
        progress.floatValue = 0f
        while (true) {
            delay(WALK_FRAME_MS)
            val elapsed = (SystemClock.uptimeMillis() - start) / 1_000f
            if (elapsed >= WAKE_SECONDS + crossingSeconds + SETTLE_SECONDS) break
            progress.floatValue = ((elapsed - WAKE_SECONDS) / crossingSeconds).coerceIn(0f, 1f)
        }
        atRight = !atRight
        progress.floatValue = RESTING
        walkActive = false
    }

    val animalTouch = if (mayWalk) {
        Modifier.pointerInput(animal, animalSize, progress) {
            fun touchesAnimal(point: Offset): Boolean {
                val placement = companionPlacement(
                    size.width.toFloat(), size.height.toFloat(),
                    animalSize.widthDp.dp.toPx(), atRight, progress.floatValue,
                ) ?: return false
                val bounds = if (placement.awake) artwork.awakeBounds else artwork.restingBounds
                return placement.contains(point, bounds)
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                if (!touchesAnimal(down.position)) return@awaitEachGesture
                down.consume()
                val up = waitForUpOrCancellation()
                if (up != null && touchesAnimal(up.position)) {
                    up.consume()
                    wake()
                }
            }
        }
    } else {
        Modifier
    }

    Canvas(modifier.then(animalTouch).semantics {
        contentDescription = "${animal.label} companion"
        if (mayWalk) onClick(label = "Wake and walk", action = wake)
    }) {
        val placement = companionPlacement(
            size.width, size.height, animalSize.widthDp.dp.toPx(), atRight, progress.floatValue,
        ) ?: return@Canvas
        val factor = placement.scale
        if (placement.awake) {
            val wallY = placement.y + WALL_TOP * factor
            drawLine(
                masonry.copy(alpha = masonry.alpha * .73f),
                Offset(7f * factor, wallY), Offset(size.width - factor, wallY),
                strokeWidth = 1.3f * factor, cap = StrokeCap.Round,
            )
        }
        translate(placement.x, placement.y) {
            scale(factor, factor, Offset.Zero) {
                if (!placement.awake) {
                    drawLine(masonry, Offset(7f, WALL_TOP), Offset(139f, WALL_TOP), 1.3f, StrokeCap.Round)
                }
                val brickStart = if (placement.facingLeft) 112f else 1f
                drawLine(masonry, Offset(brickStart, 57f), Offset(brickStart + 27f, 57f), 1f, StrokeCap.Round)
                drawLine(
                    masonry, Offset(brickStart + 10f, WALL_TOP), Offset(brickStart + 10f, 57f),
                    1f, StrokeCap.Round,
                )

                scale(if (placement.facingLeft) 1f else -1f, 1f, Offset(ART_WIDTH / 2f, 0f)) {
                    val cycle = placement.travel / factor / stride * 2f * PI.toFloat()
                    drawCompanionAnimal(artwork, ink, placement.awake, placement.walking, cycle)
                }
            }
        }
    }
}

private data class CompanionPlacement(
    val x: Float,
    val y: Float,
    val scale: Float,
    val travel: Float,
    val facingLeft: Boolean,
    val awake: Boolean,
    val walking: Boolean,
) {
    fun contains(point: Offset, bounds: Rect): Boolean {
        val normalizedX = (point.x - x) / scale
        val artX = if (facingLeft) normalizedX else ART_WIDTH - normalizedX
        return bounds.contains(Offset(artX, (point.y - y) / scale))
    }
}

private fun companionPlacement(
    width: Float,
    height: Float,
    desiredWidth: Float,
    atRight: Boolean,
    walkProgress: Float,
): CompanionPlacement? {
    val scale = minOf(desiredWidth / ART_WIDTH, width / ART_WIDTH, height / ART_HEIGHT)
    if (scale <= 0f) return null

    val distance = width - ART_WIDTH * scale
    val awake = walkProgress != RESTING
    val progress = if (awake) walkProgress else 0f
    val travel = distance * progress
    return CompanionPlacement(
        x = if (atRight) distance - travel else travel,
        y = height - ART_HEIGHT * scale,
        scale = scale,
        travel = travel,
        facingLeft = if (awake && progress == 1f) !atRight else atRight,
        awake = awake,
        walking = distance > 0f && progress > 0f && progress < 1f,
    )
}

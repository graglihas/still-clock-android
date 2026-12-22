package app.stillclock

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.sin

private fun lines(data: String) = PathParser().parsePathString(data).toPath()
private val contour = Stroke(1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val detail = Stroke(1.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val farLimb = Stroke(1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round)

internal class CompanionArt(
    val animal: Animal,
    val restingBounds: Rect,
    val awakeBounds: Rect,
    sleep: String,
    sleepMarks: String,
    walking: String,
    walkMarks: String,
    val eye: Offset,
    val roots: List<Offset>,
) {
    val sleep = lines(sleep)
    val sleepMarks = lines(sleepMarks)
    val body = lines(walking)
    val marks = lines(walkMarks)
    val limb = Path()
}

internal fun companionArt(animal: Animal): CompanionArt = when (animal) {
    Animal.Cat -> CompanionArt(
        animal, Rect(16f, 15f, 124f, 51f), Rect(12f, 3f, 134f, 51f),
        "M26 45 C18 45 15 41 17 36 Q18 32 23 29 Q23 22 25 17 Q30 19 35 26 Q40 24 44 26 Q47 22 50 20 Q53 24 53 29 C62 20 70 15 82 15 C103 14 119 26 121 37 C124 46 114 50 103 50 H33 Q25 50 26 45 Q30 45 34 46",
        "M23 36 Q26 39 30 36 M57 47 C66 47 68 41 76 40 C82 39 88 39 95 42 C101 45 112 43 113 38",
        "M44 35 Q30 37 20 32 Q15 28 17 23 L22 20 L22 10 L32 17 Q37 15 42 17 L49 11 L50 22 C60 22 67 16 82 16 Q101 15 113 22 C123 23 128 14 125 9 Q123 5 125 4 C132 8 134 23 121 28 Q118 36 107 39 M95 39 Q77 43 54 37",
        "M20 29 L14 28 M21 31 L14 32 M23 33 L18 35", Offset(26f, 25f),
        listOf(Offset(50f, 37f), Offset(102f, 39f), Offset(46f, 34.7f), Offset(98f, 38.4f)),
    )
    Animal.Fox -> CompanionArt(
        animal, Rect(13f, 17f, 125f, 51f), Rect(12f, 7f, 137f, 51f),
        "M14 40 Q22 36 28 31 L30 18 Q37 20 44 27 Q50 25 56 28 L62 20 L65 31 C74 19 97 14 113 24 Q126 31 123 40 C120 47 107 50 96 50 H39 C28 51 24 46 22 45 Q16 45 14 40 Z",
        "M32 35 Q36 39 42 36 M57 46 C67 43 69 38 80 36 C94 33 99 41 111 38 M88 37 Q85 42 92 48 M14 40 L20 40",
        "M52 35 Q44 37 36 34 Q22 37 13 30 Q23 24 29 21 L33 8 L44 19 Q51 18 56 22 L64 14 L65 25 Q84 17 100 23 Q110 20 122 15 Q131 14 136 18 C128 25 120 35 110 34 Q104 39 97 38 M88 37 Q69 38 60 35",
        "M111 20 Q114 26 119 28 M13 30 L18 30", Offset(35.5f, 26f),
        listOf(Offset(58f, 35f), Offset(95f, 37.5f), Offset(53f, 34.5f), Offset(90f, 36.8f)),
    )
    Animal.Dog -> CompanionArt(
        animal, Rect(9f, 14f, 127f, 51f), Rect(7f, 8f, 134f, 51f),
        // A hound with its chin laid across its front paws. The visible ear
        // follows the cheek down onto the ledge.
        "M17 44 Q11 44 10 40 Q9 38 13 37 L23 35 Q27 31 29 26 C33 18 43 16 50 20 Q57 22 62 29 C71 20 80 16 94 17 C111 17 119 25 122 37 Q127 42 122 46 Q118 50 103 50 H64 M59 47 Q52 50 43 50 H20 Q15 50 16 47 Q17 45 23 45 M17 44 Q27 45 35 41",
        "M25 35 Q28 38 32 34 M10 39 Q12 41 15 38 M40 25 C44 21 50 23 51 29 C53 35 52 42 48 45 Q44 48 40 43 C37 39 37 32 39 29 M22 49 Q23 47 26 47 M61 44 Q67 38 75 36 M80 42 C76 37 80 31 87 29 M78 46 C88 43 100 47 111 43 Q117 41 117 38",
        "M46 35 C40 34 36 32 32 31 C26 31 20 33 14 30 Q9 28 9 25 Q8 22 12 22 L22 21 Q26 18 28 14 C33 8 42 8 48 12 Q55 16 58 20 C69 21 79 16 93 18 Q105 19 113 23 C123 21 128 15 132 10 C134 21 125 29 113 30 Q111 35 105 38 M94 37 C80 32 74 35 68 37 Q60 40 54 37",
        "M10 23 Q13 24 14 22 M16 28 Q20 29 24 27 M39 15 C43 12 48 16 49 21 Q51 28 47 32 Q43 35 39 29 Q36 24 37 20 M51 19 Q53 24 57 25",
        Offset(29.5f, 19.6f),
        listOf(Offset(52f, 36f), Offset(101f, 37.6f), Offset(47f, 34.8f), Offset(96.5f, 36.7f)),
    )
    Animal.Bird -> CompanionArt(
        animal, Rect(31f, 11f, 111f, 51f), Rect(24f, 6f, 113f, 51f),
        // A perched finch, with a conical bill, a folded flight wing and a
        // short forked tail. Its toes curl over the lip of the wall.
        "M34 29 L42 24 C43 17 49 12 57 12 C65 12 69 17 73 21 Q79 25 86 27 L109 33 L103 36 L105 38 L89 37 C84 45 74 48 63 47 C52 47 44 41 43 32 L34 29 Z",
        "M44 28 L38 29 M48 23 Q51 26 55 23 M60 30 C65 23 75 25 86 30 L94 34 Q82 37 71 37 Q65 36 62 33 M71 30 Q75 33 83 33 M57 46 L56 49 L51 50 M56 49 L60 50 M69 47 L68 50 L63 50",
        "M25 23 L37 16 C40 8 49 6 56 9 Q62 11 66 17 C70 21 78 22 86 26 L110 25 L105 29 L109 30 L89 33 C84 39 77 42 69 43 Q52 46 44 36 Q39 31 38 25 Z",
        "M28 22 L38 21 M58 26 C65 20 76 24 84 27 L93 30 Q81 34 69 34 Q62 33 59 29 M69 27 Q75 30 82 30",
        Offset(46f, 16.6f), listOf(Offset(70f, 42.7f), Offset(60f, 43f)),
    )
}

internal fun companionStride(animal: Animal): Float = when (animal) {
    Animal.Cat -> 29f
    Animal.Fox -> 32f
    Animal.Dog -> 36f
    Animal.Bird -> 15f
}

private const val TURN = (2.0 * PI).toFloat()
private val footfall = floatArrayOf(.5f, .65f, 0f, .15f)

internal fun DrawScope.drawCompanionAnimal(art: CompanionArt, ink: Color, awake: Boolean, walking: Boolean, cycle: Float) {
    if (!awake) {
        drawPath(art.sleep, ink, style = contour)
        drawPath(art.sleepMarks, ink, style = detail)
        return
    }
    val bird = art.animal == Animal.Bird
    val phase = if (walking) cycle / TURN else 0f
    val bounce = if (walking) sin(cycle * 2f) * (if (bird) .83f else .54f) else 0f
    for ((i, root) in art.roots.withIndex()) {
        val far = if (bird) i == 0 else i < 2
        val hind = !bird && i % 2 == 1
        val t = (phase + if (bird) i * .5f else footfall[i]) % 1f
        val stance = if (bird) .60f else .63f
        val swing = ((t - stance) / (1f - stance)).coerceIn(0f, 1f)
        val lift = if (walking) sin(PI.toFloat() * swing) else 0f
        // During stance the toe moves exactly as far back as the animal
        // travels forwards. During swing it comes clear and passes ahead.
        val stride = companionStride(art.animal)
        val advance = if (!walking) {
            if (far) 2.2f else -1.2f
        } else if (t < stance) {
            (t - stance * .5f) * stride
        } else {
            // Continue at ground speed through toe-off and touchdown.
            // A cubic blends the recovery without snapping at either end.
            (t - stance * .5f - swing * swing * (3f - 2f * swing)) * stride
        }
        val pad = root.x + advance
        val ground = 50.5f - lift * (if (bird) 4f else 6f) - if (far) .7f else 0f
        val fromY = root.y + bounce
        val path = art.limb
        path.reset()
        if (bird) {
            val hock = root.x + 2.6f + advance * .27f
            val hockY = fromY + 2.1f - lift * 1.3f
            path.moveTo(root.x, fromY)
            path.lineTo(hock, hockY)
            path.lineTo(pad, ground - 1f)
            path.quadraticTo(pad - 2f, ground - 1.3f, pad - 4f, ground)
            path.moveTo(pad, ground - 1f)
            path.lineTo(pad + 2.4f, ground)
        } else {
            val knee = root.x + (if (hind) -3.5f else 2.3f) + advance * .26f - lift * 1.4f
            val kneeY = fromY + (ground - fromY) * .32f
            val ankle = pad + (if (hind) 3.1f else 1.1f) + lift * 1.8f
            val ankleY = ground - (if (hind) 4.2f else 3f) - lift
            path.moveTo(root.x - 1.7f, fromY)
            path.quadraticTo(knee - 1.8f, kneeY, ankle - .85f, ankleY)
            path.lineTo(pad - .9f, ground - 1.8f)
            path.quadraticTo(pad - 4.2f, ground - 1.4f, pad - 3.4f, ground)
            path.quadraticTo(pad - 1.4f, ground + .3f, pad + 1f, ground)
            path.lineTo(ankle + 1.15f, ankleY)
            path.quadraticTo(knee + 2.5f, kneeY, root.x + 2.6f, fromY - .1f)
        }
        drawPath(path, if (far) ink.copy(alpha = ink.alpha * .68f) else ink, style = if (far) farLimb else detail)
    }
    translate(top = bounce) {
        drawPath(art.body, ink, style = contour)
        drawPath(art.marks, ink, style = detail)
        drawCircle(ink, 1.35f, art.eye)
    }
}


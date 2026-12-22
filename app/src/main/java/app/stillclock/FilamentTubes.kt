package app.stillclock

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser

private fun formed(data: String) = PathParser().parsePathString(data).toPath()

// Each numeral is bent from one length of wire. Its ends return to the
// rear lead frame on two darker, unheated pieces of metal.
private class Wire(data: String, leads: String) {
    val shape = formed(data)
    val returns = formed(leads)
}

private val numerals = arrayOf(
    Wire("M35 104 C21 104 16 88 16 65 C16 42 20 26 35 25 C51 24 56 42 56 64 C56 88 50 103 38 104", "M35 104 L30 111 V119 M38 104 L41 111 V119"),
    Wire("M21 42 Q29 35 37 25 Q39 24 39 28 L39 103", "M21 42 L13 48 V111 L26 120 M39 103 L40 120"),
    Wire("M16 43 C18 20 51 18 54 41 C57 57 47 65 36 77 L17 99 Q15 103 19 103 H55", "M16 43 L12 50 V111 L27 120 M55 103 L48 118"),
    Wire("M17 36 C29 18 56 23 54 45 Q53 58 34 63 Q31 65 35 65 C64 65 60 102 39 104 Q24 107 16 93", "M17 36 L12 46 V109 L27 119 M16 93 L19 111 L41 120"),
    Wire("M45 103 V28 Q45 23 42 28 L15 75 Q13 79 18 79 H57", "M45 103 L41 120 M57 79 L60 85 V108 L27 120"),
    Wire("M54 27 H23 Q21 27 21 30 L18 62 C30 56 45 55 52 66 C62 82 53 104 37 104 Q23 105 16 94", "M54 27 L61 34 V108 L42 120 M16 94 L20 112 L27 120"),
    Wire("M50 27 C28 23 16 47 16 75 C16 94 24 105 37 104 C55 104 62 76 49 65 Q35 52 18 69", "M50 27 L59 35 V111 L40 120 M18 69 L12 78 V110 L26 120"),
    Wire("M15 28 H54 Q57 28 54 33 C43 53 32 78 29 103", "M15 28 L11 37 V109 L27 120 M29 103 L40 120"),
    Wire("M34 62 C10 49 16 25 35 25 C56 24 62 48 40 61 C29 68 15 71 16 86 C16 110 55 111 56 85 Q57 72 37 63", "M34 62 L13 79 V111 L26 120 M37 63 L59 78 V110 L42 120"),
    Wire("M22 103 C42 108 56 80 55 52 C55 35 47 25 35 25 C15 25 11 51 21 62 Q34 76 53 59", "M22 103 L27 120 M53 59 L60 68 V109 L41 120"),
)

private val ampoule = formed("M12 118 Q8 115 8 107 V27 Q8 17 15 13 Q24 9 32 9 L35 5 Q36 4 37 6 L39 9 Q50 9 58 14 Q64 17 64 27 V107 Q64 115 59 118 Z")
private val glint = formed("M10 61 V29 Q10 18 18 15 M62 83 V103 Q62 113 57 115")
private val mica = formed("M12 112 Q30 108 59 112 L56 115 Q32 117 15 115 Z")
private fun filamentStroke(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val lead = filamentStroke(.62f)
private val spill = filamentStroke(7.4f)
private val bloom = filamentStroke(3.6f)
private val emitter = filamentStroke(1.8f)
private val core = filamentStroke(.68f)

private class Lamp(val palette: ClockPalette) {
    val smoke = Brush.horizontalGradient(
        0f to Color(0xFF48433A), .07f to Color(0xFF282723), .27f to Color(0xFF171716),
        .61f to Color(0xFF1D1B19), .87f to Color(0xFF22221F), 1f to Color(0xFF3A362E),
        startX = 8f, endX = 64f,
    )
    val diffuse = Brush.radialGradient(listOf(Color(0x295F3818), Color.Transparent), Offset(36f, 67f), 49f)
    val socket = Brush.horizontalGradient(
        0f to Color(0xFF332F29), .18f to Color(0xFF595046), .69f to Color(0xFF3A352F),
        1f to Color(0xFF26241F), startX = 10f, endX = 62f,
    )
    val heat = lerp(Color(0xFFFFAB50), palette.glow, .17f)
    val whiteHot = lerp(Color(0xFFFFE5AA), palette.filament, .13f)
}

@Composable
internal fun FilamentFace(digits: String, palette: ClockPalette, modifier: Modifier) {
    val lamp = remember(palette) { Lamp(palette) }
    Canvas(modifier) {
        val unit = size.width / widthUnits(digits)
        var x = 0f
        for (digit in digits) {
            if (digit == ':') {
                val centerX = x + unit * .17f
                val r = size.height * .0125f
                for (height in separatorHeights) {
                    val center = Offset(centerX, size.height * height)
                    drawCircle(if (palette.dark) lamp.heat.copy(alpha = .13f) else Color(0xFF45362A), r * 1.9f, center)
                    drawCircle(lamp.heat, r, center)
                }
                x += unit * .34f
            } else {
                translate(x, 0f) {
                    scale(unit * .73f / 72f, size.height / 140f, Offset.Zero) {
                        drawLamp(numerals[digit - '0'], lamp)
                    }
                }
                x += unit * .73f
            }
        }
    }
}

private val separatorHeights = floatArrayOf(.355f, .56f)
private val pinPositions = floatArrayOf(21f, 31f, 41f, 51f)
private fun DrawScope.drawLamp(wire: Wire, lamp: Lamp) {
    for (x in pinPositions) {
        drawLine(Color(0xFF62584A), Offset(x, 125f), Offset(x, 133f), 1.5f)
    }
    drawPath(ampoule, lamp.smoke)
    drawPath(ampoule, lamp.diffuse)
    drawPath(glint, Color(0x447D7E71), style = lead)
    drawPath(wire.returns, Color(0xFF645346), style = lead)
    drawPath(mica, Color(0xFF48443A))
    // A weak reflection sits on the rear of the smoked envelope.
    translate(1.8f, 1.45f) { drawPath(wire.shape, Color(0x307C512F), style = lead) }
    drawPath(wire.shape, lamp.heat.copy(alpha = .048f), style = spill)
    drawPath(wire.shape, lamp.heat.copy(alpha = .14f), style = bloom)
    drawPath(wire.shape, lamp.heat, style = emitter)
    drawPath(wire.shape, lamp.whiteHot, style = core)
    drawRect(lamp.socket, Offset(10f, 118f), Size(52f, 7f))
    drawLine(Color(0xFF746A56), Offset(12f, 118.3f), Offset(60f, 118.3f), .65f)
}


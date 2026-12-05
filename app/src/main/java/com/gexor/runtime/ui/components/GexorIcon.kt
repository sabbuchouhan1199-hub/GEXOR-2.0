package com.gexor.runtime.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

enum class GexorGlyph { MORE, SEND, STOP, COPY, RETRY, NEW_CHAT, MENU, DOWN, CHAT, CPU, SETTINGS, BACK, NEXT, APPEARANCE, INFO, DIAGNOSTICS }

@Composable
fun GexorIcon(glyph: GexorGlyph, modifier: Modifier = Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val stroke = 1.8f * u
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(ink, Offset(x1*u,y1*u), Offset(x2*u,y2*u), stroke, StrokeCap.Round)
        when (glyph) {
            GexorGlyph.MORE -> for (y in listOf(5f, 12f, 19f)) drawCircle(ink, 1.7f*u, Offset(12*u,y*u))
            GexorGlyph.BACK -> { line(19f,12f,5f,12f); line(5f,12f,11f,6f); line(5f,12f,11f,18f) }
            GexorGlyph.NEXT -> { line(9f,6f,15f,12f); line(15f,12f,9f,18f) }
            GexorGlyph.CHAT -> {
                drawRoundRect(ink, Offset(3*u,4*u), Size(18*u,14*u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3*u), style = Stroke(stroke))
                line(7f,18f,7f,21f); line(7f,21f,11f,18f)
            }
            GexorGlyph.CPU -> {
                drawRect(ink, Offset(6*u,6*u), Size(12*u,12*u), style = Stroke(stroke))
                drawRect(ink, Offset(9*u,9*u), Size(6*u,6*u), style = Stroke(stroke))
                for (v in listOf(9f,15f)) {
                    line(v,3f,v,6f); line(v,18f,v,21f); line(3f,v,6f,v); line(18f,v,21f,v)
                }
            }
            GexorGlyph.SETTINGS -> {
                // Eight square-ended teeth and a central bore, using a single outlined gear path.
                val gear = androidx.compose.ui.graphics.Path()
                val steps = listOf(8f, 10f, 10f, 8f)
                for (tooth in 0 until 8) {
                    for (index in steps.indices) {
                        val angle = (tooth * 45.0 + listOf(-22.5, -11.0, 11.0, 22.5)[index] - 90.0) * kotlin.math.PI / 180.0
                        val r = steps[index]
                        val x = (12f + r * kotlin.math.cos(angle).toFloat()) * u
                        val y = (12f + r * kotlin.math.sin(angle).toFloat()) * u
                        if (tooth == 0 && index == 0) gear.moveTo(x, y) else gear.lineTo(x, y)
                    }
                }
                gear.close()
                drawPath(gear, ink, style = Stroke(stroke, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawCircle(ink, 3.2f*u, Offset(12*u,12*u), style = Stroke(stroke))
            }
            GexorGlyph.APPEARANCE -> {
                drawCircle(ink, 5*u, Offset(12*u,12*u), style = Stroke(stroke))
                line(12f,2f,12f,4f); line(12f,20f,12f,22f); line(2f,12f,4f,12f); line(20f,12f,22f,12f)
                line(5f,5f,7f,7f); line(17f,17f,19f,19f); line(5f,19f,7f,17f); line(17f,7f,19f,5f)
            }
            GexorGlyph.INFO -> {
                drawCircle(ink, 9*u, Offset(12*u,12*u), style = Stroke(stroke))
                drawCircle(ink, u, Offset(12*u,8*u)); line(12f,11f,12f,17f)
            }
            GexorGlyph.DIAGNOSTICS -> {
                line(3f,12f,7f,12f); line(7f,12f,10f,5f); line(10f,5f,14f,19f); line(14f,19f,17f,12f); line(17f,12f,21f,12f)
            }
            GexorGlyph.SEND -> { line(12f,19f,12f,5f); line(6f,11f,12f,5f); line(12f,5f,18f,11f) }
            GexorGlyph.DOWN -> { line(12f,5f,12f,19f); line(6f,13f,12f,19f); line(12f,19f,18f,13f) }
            GexorGlyph.STOP -> drawRect(ink, Offset(7*u,7*u), Size(10*u,10*u))
            GexorGlyph.MENU -> { line(3f,7f,21f,7f); line(3f,12f,15f,12f); line(3f,17f,18f,17f) }
            GexorGlyph.NEW_CHAT -> {
                drawRect(ink, Offset(3*u,3*u), Size(18*u,18*u), style=Stroke(stroke))
                line(12f,7f,12f,17f); line(7f,12f,17f,12f)
            }
            GexorGlyph.COPY -> {
                drawRect(ink, Offset(8*u,8*u), Size(12*u,12*u), style=Stroke(stroke))
                line(4f,15f,4f,4f); line(4f,4f,15f,4f)
            }
            GexorGlyph.RETRY -> {
                drawArc(ink, -65f, 300f, false, Offset(4*u,4*u), Size(16*u,16*u), style=Stroke(stroke, cap=StrokeCap.Round))
                line(20f,4f,20f,10f); line(20f,10f,14f,10f)
            }
        }
    }
}

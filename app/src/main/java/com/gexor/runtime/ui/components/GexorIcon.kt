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

enum class GexorGlyph { SEND, STOP, COPY, RETRY, NEW_CHAT, MENU, DOWN }

@Composable
fun GexorIcon(glyph: GexorGlyph, modifier: Modifier = Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val stroke = 1.8f * u
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(ink, Offset(x1*u,y1*u), Offset(x2*u,y2*u), stroke, StrokeCap.Round)
        when (glyph) {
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

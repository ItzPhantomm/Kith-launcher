package com.kith.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

@Composable
fun AppIcon(kind: String, dp: Dp) {
    Canvas(Modifier.size(dp)) {
        val s = this.size.minDimension
        val r = CornerRadius(s * 0.24f)
        when (kind) {
            "files" -> {
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF4DA3FF), Color(0xFF1E62E8))), cornerRadius = r)
                val w = s * 0.56f; val h = s * 0.40f; val x0 = (s - w) / 2; val y0 = s * 0.36f
                drawRoundRect(Color(0xFFEAF3FF), Offset(x0, y0 - s * 0.07f), Size(w * 0.42f, s * 0.12f), CornerRadius(s * 0.04f))
                drawRoundRect(Color(0xFFEAF3FF), Offset(x0, y0), Size(w, h), CornerRadius(s * 0.06f))
                drawLine(Color(0xFF7FA9EE), Offset(x0 + w * 0.25f, y0 + h * 0.5f), Offset(x0 + w * 0.75f, y0 + h * 0.5f), s * 0.035f, StrokeCap.Round)
            }
            "code" -> {
                drawRoundRect(Color(0xFF111A2B), cornerRadius = r)
                drawRoundRect(Color(0x33FFFFFF), cornerRadius = r, style = Stroke(s * 0.015f))
                val sw = s * 0.075f
                val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val left = Path().apply { moveTo(s * 0.36f, s * 0.34f); lineTo(s * 0.2f, s * 0.5f); lineTo(s * 0.36f, s * 0.66f) }
                val right = Path().apply { moveTo(s * 0.64f, s * 0.34f); lineTo(s * 0.8f, s * 0.5f); lineTo(s * 0.64f, s * 0.66f) }
                drawPath(left, Color(0xFF4DA3FF), style = st)
                drawPath(right, Color(0xFF4DA3FF), style = st)
                drawLine(Color(0xFFFF9E4A), Offset(s * 0.56f, s * 0.3f), Offset(s * 0.44f, s * 0.7f), sw, StrokeCap.Round)
            }
            "term" -> {
                drawRoundRect(Color(0xFF0F141E), cornerRadius = r)
                drawRoundRect(Color(0x33FFFFFF), cornerRadius = r, style = Stroke(s * 0.015f))
                val sw = s * 0.08f
                val chev = Path().apply { moveTo(s * 0.28f, s * 0.34f); lineTo(s * 0.48f, s * 0.5f); lineTo(s * 0.28f, s * 0.66f) }
                drawPath(chev, Color(0xFF3DDC84), style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawLine(Color.White, Offset(s * 0.54f, s * 0.68f), Offset(s * 0.76f, s * 0.68f), sw, StrokeCap.Round)
            }
            "settings" -> {
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF4A5568), Color(0xFF2D3748))), cornerRadius = r)
                val ys = listOf(0.32f, 0.5f, 0.68f)
                val xs = listOf(0.38f, 0.64f, 0.46f)
                ys.forEachIndexed { i, y ->
                    drawLine(Color(0xFFCBD5E1), Offset(s * 0.22f, s * y), Offset(s * 0.78f, s * y), s * 0.045f, StrokeCap.Round)
                    drawCircle(if (i == 2) Color(0xFFFF9E4A) else Color.White, s * 0.075f, Offset(s * xs[i], s * y))
                }
            }
            else -> { // launchpad
                drawRoundRect(Color(0xFF1B2332), cornerRadius = r)
                drawRoundRect(Color(0x33FFFFFF), cornerRadius = r, style = Stroke(s * 0.015f))
                val cols = listOf(Color(0xFFFF6B8A), Color(0xFF3DDC84), Color(0xFFB48EF7), Color(0xFFFF9E4A), Color.White, Color(0xFFFEBC2E),
                    Color(0xFF2DD4BF), Color(0xFF14B8A6), Color(0xFF4DA3FF))
                for (i in 0 until 9) {
                    val cx = s * (0.28f + 0.22f * (i % 3))
                    val cy = s * (0.28f + 0.22f * (i / 3))
                    drawRoundRect(cols[i], Offset(cx - s * 0.06f, cy - s * 0.06f), Size(s * 0.12f, s * 0.12f), CornerRadius(s * 0.03f))
                }
            }
        }
    }
}

@Composable
fun KLogo(dp: Dp) {
    Canvas(Modifier.size(dp)) {
        val s = this.size.minDimension
        val c = Color.White
        val sw = s * 0.16f
        drawLine(c, Offset(s * 0.28f, s * 0.14f), Offset(s * 0.28f, s * 0.86f), sw, StrokeCap.Round)
        drawLine(c, Offset(s * 0.78f, s * 0.14f), Offset(s * 0.32f, s * 0.52f), sw, StrokeCap.Round)
        drawLine(c, Offset(s * 0.42f, s * 0.44f), Offset(s * 0.8f, s * 0.86f), sw, StrokeCap.Round)
    }
}

@Composable
fun FolderGlyph(dp: Dp, color: Color) {
    Canvas(Modifier.size(dp)) {
        val s = this.size.minDimension
        val p = Path().apply {
            moveTo(s * 0.08f, s * 0.26f); lineTo(s * 0.38f, s * 0.26f); lineTo(s * 0.46f, s * 0.38f)
            lineTo(s * 0.92f, s * 0.38f); lineTo(s * 0.92f, s * 0.8f); lineTo(s * 0.08f, s * 0.8f); close()
        }
        drawPath(p, color, style = Stroke(s * 0.075f, join = StrokeJoin.Round))
    }
}

@Composable
fun SearchGlyph(dp: Dp, color: Color) {
    Canvas(Modifier.size(dp)) {
        val s = this.size.minDimension
        drawCircle(color, s * 0.28f, Offset(s * 0.43f, s * 0.43f), style = Stroke(s * 0.1f))
        drawLine(color, Offset(s * 0.65f, s * 0.65f), Offset(s * 0.9f, s * 0.9f), s * 0.1f, StrokeCap.Round)
    }
}

@Composable
fun TuneGlyph(dp: Dp, color: Color) {
    Canvas(Modifier.size(dp)) {
        val s = this.size.minDimension
        drawLine(color, Offset(s * 0.1f, s * 0.34f), Offset(s * 0.9f, s * 0.34f), s * 0.08f, StrokeCap.Round)
        drawLine(color, Offset(s * 0.1f, s * 0.68f), Offset(s * 0.9f, s * 0.68f), s * 0.08f, StrokeCap.Round)
        drawCircle(color, s * 0.12f, Offset(s * 0.68f, s * 0.34f))
        drawCircle(color, s * 0.12f, Offset(s * 0.32f, s * 0.68f))
    }
}

@Composable
fun BatteryGlyph(pct: Int, color: Color) {
    Canvas(Modifier.size(width = androidx.compose.ui.unit.Dp(26f), height = androidx.compose.ui.unit.Dp(12f))) {
        val w = size.width; val h = size.height
        val body = w * 0.9f
        drawRoundRect(color, Offset.Zero, Size(body, h), CornerRadius(h * 0.3f), style = Stroke(2f))
        drawRoundRect(color, Offset(4f, 4f), Size((body - 8f) * pct.coerceIn(0, 100) / 100f, h - 8f), CornerRadius(h * 0.15f))
        drawRoundRect(color, Offset(body + 1f, h * 0.3f), Size(w - body - 1f, h * 0.4f), CornerRadius(1f))
    }
}

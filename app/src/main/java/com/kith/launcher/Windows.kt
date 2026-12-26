package com.kith.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

class Win(val id: Int, val app: String, ws0: Int, x0: Float, y0: Float, w0: Float, h0: Float) {
    var ws by mutableIntStateOf(ws0)
    var x by mutableFloatStateOf(x0)
    var y by mutableFloatStateOf(y0)
    var w by mutableFloatStateOf(w0)
    var h by mutableFloatStateOf(h0)
    var minimized by mutableStateOf(false)
    var maximized by mutableStateOf(false)
}

@Composable
fun KWindow(
    win: Win, title: String, active: Boolean, aw: Float, ah: Float, imeOn: Boolean, bg: Color,
    onFocus: () -> Unit, onClose: () -> Unit, onMin: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val d = LocalDensity.current.density
    val focusCb by rememberUpdatedState(onFocus)
    val full = win.maximized || (imeOn && active)
    val shape = RoundedCornerShape(if (full) 0.dp else 12.dp)
    val base = if (full) {
        Modifier.offset(0.dp, 0.dp).size(aw.dp, (if (imeOn) ah else ah - 84f).dp)
    } else {
        Modifier.offset { IntOffset((win.x * d).roundToInt(), (win.y * d).roundToInt()) }.size(win.w.dp, win.h.dp)
    }
    Box(
        base.shadow(if (active) 22.dp else 6.dp, shape).clip(shape).background(bg)
            .border(1.dp, if (active) Color(0x40FFFFFF) else Color(0x1FFFFFFF), shape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.type == PointerEventType.Press) focusCb()
                    }
                }
            }
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().height(40.dp)
                    .pointerInput(win.id) { detectTapGestures(onDoubleTap = { win.maximized = !win.maximized }) }
                    .pointerInput(win.id) {
                        detectDragGestures { change, drag ->
                            if (!win.maximized) {
                                change.consume()
                                win.x = (win.x + drag.x / d).coerceIn(-(win.w - 90f), aw - 90f)
                                win.y = (win.y + drag.y / d).coerceIn(0f, ah - 44f)
                            }
                        }
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(6.dp))
                Light(Color(0xFFFF5F57), "×", active, onClose)
                Light(Color(0xFFFEBC2E), "−", active, onMin)
                Light(Color(0xFF28C840), "↗", active) { win.maximized = !win.maximized }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(title, color = if (active) K.text else K.dim, fontSize = 14.sp, maxLines = 1)
                }
                Spacer(Modifier.width(90.dp))
            }
            content()
        }
        if (!full) {
            Box(
                Modifier.align(Alignment.BottomEnd).size(30.dp)
                    .pointerInput(win.id) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            win.w = (win.w + drag.x / d).coerceIn(300f, 1400f)
                            win.h = (win.h + drag.y / d).coerceIn(220f, 1200f)
                        }
                    }
            ) {
                Canvas(Modifier.fillMaxSize().padding(9.dp)) {
                    drawLine(Color(0x66FFFFFF), Offset(size.width, 0f), Offset(0f, size.height), 2f)
                    drawLine(Color(0x66FFFFFF), Offset(size.width, size.height * 0.5f), Offset(size.width * 0.5f, size.height), 2f)
                }
            }
        }
    }
}

@Composable
private fun Light(color: Color, glyph: String, active: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(28.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(if (active) color else Color(0x33FFFFFF)), contentAlignment = Alignment.Center) {
            if (active) Text(glyph, fontSize = 9.sp, color = Color(0xAA000000))
        }
    }
}

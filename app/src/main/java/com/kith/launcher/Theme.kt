package com.kith.launcher

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

object K {
    val text = Color(0xFFE8EAF0)
    val dim = Color(0xFF8E97AC)
    val panel = Color(0xFF0B1220)
    val panel2 = Color(0xFF151D2E)
    val sel = Color(0xFF283040)
    val line = Color(0x22FFFFFF)
    val orange = Color(0xFFFF9E4A)
    val blue = Color(0xFF4DA3FF)
    val green = Color(0xFF3DDC84)
    val red = Color(0xFFFF5F57)
    val yellow = Color(0xFFFEBC2E)
    val lime = Color(0xFF28C840)
    val purple = Color(0xFFB48EF7)
    val cyan = Color(0xFF4FC3F7)
}

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("kith", Context.MODE_PRIVATE)
    var wallpaper by mutableIntStateOf(sp.getInt("wallpaper", 0))
    var showIcons by mutableStateOf(sp.getBoolean("icons", true))
    var showWidget by mutableStateOf(sp.getBoolean("widget", true))
    var pins by mutableStateOf((sp.getString("pins", "") ?: "").split(",").filter { it.isNotEmpty() })

    fun save() {
        sp.edit().putInt("wallpaper", wallpaper).putBoolean("icons", showIcons)
            .putBoolean("widget", showWidget).putString("pins", pins.joinToString(",")).apply()
    }

    fun togglePin(pkg: String) {
        pins = if (pkg in pins) pins - pkg else (pins + pkg).takeLast(2)
        save()
    }
}

class WP(val name: String, val top: Color, val mid: Color, val bot: Color, val g1: Color, val g2: Color)

val WALLPAPERS = listOf(
    WP("Ember", Color(0xFF3A2234), Color(0xFF3C2028), Color(0xFF1B100D), Color(0x66803A80), Color(0x66A04030)),
    WP("Midnight", Color(0xFF0B1220), Color(0xFF101C30), Color(0xFF070B14), Color(0x552B6CB0), Color(0x33207070)),
    WP("Aurora", Color(0xFF0C1B1E), Color(0xFF123530), Color(0xFF08100F), Color(0x5536A070), Color(0x44603A9A))
)

fun DrawScope.paintWallpaper(i: Int) {
    val w = WALLPAPERS[i.coerceIn(0, WALLPAPERS.lastIndex)]
    drawRect(Brush.verticalGradient(listOf(w.top, w.mid, w.bot)))
    drawRect(Brush.radialGradient(listOf(w.g1, Color.Transparent), center = Offset(size.width * 0.78f, size.height * 0.1f), radius = size.maxDimension * 0.6f))
    drawRect(Brush.radialGradient(listOf(w.g2, Color.Transparent), center = Offset(size.width * 0.12f, size.height * 0.45f), radius = size.maxDimension * 0.5f))
}

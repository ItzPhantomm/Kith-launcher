package com.kith.launcher

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MenuBar(
    appName: String, compact: Boolean, ws: Int,
    onWs: (Int) -> Unit, onMenu: (String) -> Unit, onSearch: () -> Unit, onControl: () -> Unit
) {
    val ctx = LocalContext.current
    val now by produceState(initialValue = Date()) { while (true) { delay(10_000); value = Date() } }
    val battery = remember(now) { batteryPct(ctx) }
    Row(
        Modifier.fillMaxWidth().height(40.dp).background(Color(0xE60A0F1A)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        KLogo(20.dp)
        Spacer(Modifier.width(14.dp))
        Text(appName, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (!compact) {
            listOf("Files" to "files", "Code" to "code", "Terminal" to "term", "Window" to "winmenu").forEach { (label, id) ->
                Text(label, color = K.text, fontSize = 15.sp, modifier = Modifier.clickable { onMenu(id) }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
        } else {
            Text("Window", color = K.text, fontSize = 14.sp, modifier = Modifier.clickable { onMenu("winmenu") }.padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0x22FFFFFF)).padding(3.dp)) {
            (1..3).forEach { n ->
                Text(
                    "$n", fontSize = 13.sp, color = if (n == ws) K.orange else K.dim,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (n == ws) Color(0x55A05A30) else Color.Transparent)
                        .clickable { onWs(n) }.padding(horizontal = 11.dp, vertical = 4.dp)
                )
            }
        }
        Box(Modifier.clickable(onClick = onSearch).padding(horizontal = 12.dp, vertical = 8.dp)) { SearchGlyph(18.dp, Color.White) }
        Box(Modifier.clickable(onClick = onControl).padding(horizontal = 6.dp, vertical = 8.dp)) { TuneGlyph(18.dp, Color.White) }
        if (!compact) Text("$battery%", color = K.text, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, end = 4.dp))
        BatteryGlyph(battery, K.text)
        Spacer(Modifier.width(10.dp))
        Text(
            SimpleDateFormat(if (compact) "HH:mm" else "EEE d MMM  HH:mm", Locale.getDefault()).format(now),
            color = K.text, fontSize = 14.sp
        )
    }
}

@Composable
fun ClockWidget(modifier: Modifier) {
    val ctx = LocalContext.current
    val now by produceState(initialValue = Date()) { while (true) { delay(15_000); value = Date() } }
    val bat = remember(now) { batteryPct(ctx) }
    val disk = remember(now) { diskPct() }
    Column(
        modifier.width(206.dp).clip(RoundedCornerShape(26.dp)).background(Color(0x33000000))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(26.dp)).padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), fontSize = 46.sp, color = Color.White, fontWeight = FontWeight.Light)
        Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now), fontSize = 14.sp, color = K.text)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("BAT", "$bat%", K.green, Modifier.weight(1f))
            StatChip("DISK", "$disk%", Color(0xFFFFB86B), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text("${Build.MANUFACTURER.uppercase()} ${Build.MODEL} · up ${uptimeText()}", fontSize = 11.sp, color = K.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StatChip(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x22FFFFFF)).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(label, fontSize = 11.sp, color = K.dim)
        Text(value, fontSize = 16.sp, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun DesktopIcons(modifier: Modifier, onOpen: (String) -> Unit) {
    Column(modifier.padding(end = 18.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        listOf("files" to "Files", "code" to "Codehub", "term" to "Terminal").forEach { (id, label) ->
            Column(Modifier.clickable { onOpen(id) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AppIcon(id, 60.dp)
                Spacer(Modifier.height(4.dp))
                Text(label, color = Color.White, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun Dock(
    running: Set<String>, compact: Boolean, pinned: List<AppEntry>,
    onApp: (String) -> Unit, onLaunchpad: () -> Unit, modifier: Modifier
) {
    val ctx = LocalContext.current
    val ic = if (compact) 42.dp else 54.dp
    Row(
        modifier.padding(bottom = 10.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xCC0E131F))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(24.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("files", "code", "term", "settings").forEach { id ->
            DockSlot(running.contains(id)) { Box(Modifier.clickable { onApp(id) }) { AppIcon(id, ic) } }
        }
        DockSlot(false) { Box(Modifier.clickable(onClick = onLaunchpad)) { AppIcon("grid", ic) } }
        if (pinned.isNotEmpty()) Box(Modifier.width(1.dp).height(ic - 8.dp).background(Color(0x44FFFFFF)))
        pinned.forEach { a ->
            DockSlot(false) {
                Image(
                    a.icon, contentDescription = a.label,
                    modifier = Modifier.size(ic).clip(RoundedCornerShape(12.dp)).clickable {
                        ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) }
                    }
                )
            }
        }
    }
}

@Composable
private fun DockSlot(isRunning: Boolean, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(if (isRunning) Color.White else Color.Transparent))
    }
}

@Composable
private fun Scrim(alpha: Float, onClose: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xFF000000).copy(alpha = alpha))
            .pointerInput(Unit) { detectTapGestures { onClose() } },
        content = content
    )
}

private fun openSystem(ctx: Context, action: String) {
    try { ctx.startActivity(Intent(action)) } catch (e: Exception) {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) }
    }
}

@Composable
private fun MenuItem(text: String, color: Color = K.text, onClick: () -> Unit) {
    Text(text, color = color, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp))
}

@Composable
fun WindowMenu(
    wins: List<Win>, titleOf: (Win) -> String, ws: Int, top: Win?,
    onFocus: (Win) -> Unit, onMinAll: () -> Unit, onCloseAll: () -> Unit, onMove: (Int) -> Unit, onClose: () -> Unit
) {
    Scrim(0f, onClose) {
        Column(
            Modifier.align(Alignment.TopStart).padding(start = 150.dp, top = 4.dp).width(230.dp)
                .clip(RoundedCornerShape(12.dp)).background(Color(0xF2111826)).border(1.dp, K.line, RoundedCornerShape(12.dp))
                .pointerInput(Unit) { detectTapGestures { } }.padding(vertical = 6.dp)
        ) {
            val here = wins.filter { it.ws == ws }
            if (here.isEmpty()) Text("No windows", color = K.dim, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            here.forEach { w -> MenuItem((if (w.minimized) "• " else "") + titleOf(w), K.text) { onFocus(w); onClose() } }
            Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))
            if (top != null) (1..3).filter { it != ws }.forEach { n -> MenuItem("Move to workspace $n", K.dim) { onMove(n); onClose() } }
            MenuItem("Minimize all", K.dim) { onMinAll(); onClose() }
            MenuItem("Close all", K.red) { onCloseAll(); onClose() }
        }
    }
}

@Composable
fun ControlCenter(onOpenSettingsApp: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val tiles = listOf(
        Triple("Wi-Fi", "◠", Settings.ACTION_WIFI_SETTINGS), Triple("Bluetooth", "ᛒ", Settings.ACTION_BLUETOOTH_SETTINGS),
        Triple("Sound", "♪", Settings.ACTION_SOUND_SETTINGS), Triple("Display", "☼", Settings.ACTION_DISPLAY_SETTINGS),
        Triple("Airplane", "✈", Settings.ACTION_AIRPLANE_MODE_SETTINGS), Triple("Battery", "▮", Settings.ACTION_BATTERY_SAVER_SETTINGS)
    )
    Scrim(0f, onClose) {
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 10.dp).width(270.dp)
                .clip(RoundedCornerShape(18.dp)).background(Color(0xF2111826)).border(1.dp, K.line, RoundedCornerShape(18.dp))
                .pointerInput(Unit) { detectTapGestures { } }.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (label, glyph, action) ->
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0x22FFFFFF))
                                .clickable { openSystem(ctx, action); onClose() }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(glyph, color = K.orange, fontSize = 18.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(label, color = K.text, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x22FFFFFF))
                    .clickable { onOpenSettingsApp(); onClose() }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon("settings", 24.dp)
                Spacer(Modifier.width(10.dp))
                Text("Kith Settings", color = K.text, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun Spotlight(apps: List<AppEntry>, onBuiltin: (String) -> Unit, onApp: (String) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val built = listOf("files" to "Files", "code" to "Codehub", "term" to "Terminal", "settings" to "Settings")
        .filter { q.isBlank() || it.second.contains(q, true) }
    val found = if (q.isBlank()) emptyList() else apps.filter { it.label.contains(q, true) }.take(8)
    Scrim(0.55f, onClose) {
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 30.dp).fillMaxWidth(0.92f).widthIn(max = 520.dp)
                .clip(RoundedCornerShape(18.dp)).background(Color(0xF2111826)).border(1.dp, K.line, RoundedCornerShape(18.dp))
                .pointerInput(Unit) { detectTapGestures { } }.padding(14.dp)
        ) {
            DarkField(q, { q = it }, "Spotlight search", focus = true)
            Spacer(Modifier.height(8.dp))
            built.forEach { (id, label) ->
                Row(Modifier.fillMaxWidth().clickable { onBuiltin(id) }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(id, 32.dp); Spacer(Modifier.width(12.dp)); Text(label, color = K.text, fontSize = 15.sp)
                }
            }
            found.forEach { a ->
                Row(Modifier.fillMaxWidth().clickable { onApp(a.pkg) }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(a.icon, a.label, Modifier.size(32.dp)); Spacer(Modifier.width(12.dp)); Text(a.label, color = K.text, fontSize = 15.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Launchpad(apps: List<AppEntry>, prefs: Prefs, onApp: (String) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color(0xEE0B0F18)).pointerInput(Unit) { detectTapGestures { onClose() } }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp).pointerInput(Unit) { detectTapGestures { } }) {
            DarkField(q, { q = it }, "Search apps", Modifier.widthIn(max = 420.dp))
            Text("Long-press an app to pin it to the dock (max 2)", color = K.dim, fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp))
            LazyVerticalGrid(columns = GridCells.Adaptive(84.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(apps.filter { it.label.contains(q, ignoreCase = true) }) { a ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.combinedClickable(onClick = { onApp(a.pkg) }, onLongClick = { prefs.togglePin(a.pkg) })
                    ) {
                        Image(a.icon, contentDescription = a.label, modifier = Modifier.size(54.dp))
                        Text((if (a.pkg in prefs.pins) "📌 " else "") + a.label, color = K.text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

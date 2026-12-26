package com.kith.launcher

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = K.orange)) { KithRoot() }
        }
    }
}

@Composable
fun SetupScreen(onSkip: () -> Unit) {
    val ctx = LocalContext.current
    val mono = FontFamily.Monospace
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp), verticalArrangement = Arrangement.Center) {
        KLogo(44.dp)
        Spacer(Modifier.height(10.dp))
        Text("kith", color = K.orange, fontSize = 38.sp, fontFamily = mono, fontWeight = FontWeight.Bold)
        Text("one-time setup", color = K.dim, fontSize = 14.sp, fontFamily = mono)
        Spacer(Modifier.height(28.dp))
        listOf(
            "1" to "Tap \"Open settings\" below.",
            "2" to "Choose Kith as your Home app.\nHuawei: Settings > Apps > Default apps > Home screen.",
            "3" to "Press the Home button. Done."
        ).forEach { (n, t) ->
            Row(Modifier.padding(bottom = 16.dp)) {
                Text("[$n]", color = K.orange, fontFamily = mono, fontSize = 14.sp)
                Spacer(Modifier.width(10.dp))
                Text(t, color = K.text, fontFamily = mono, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                try { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                catch (e: ActivityNotFoundException) { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            },
            colors = ButtonDefaults.buttonColors(containerColor = K.orange, contentColor = Color.Black)
        ) { Text("Open settings", fontFamily = mono) }
        Spacer(Modifier.height(10.dp))
        Text("skip for now", color = K.dim, fontFamily = mono, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onSkip).padding(8.dp))
    }
}

@Composable
fun KithRoot() {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val tick = rememberResumeTick()
    val prefs = remember { Prefs(ctx) }
    val isHome = remember(tick) { isDefaultHome(ctx) }
    var skipped by remember { mutableStateOf(false) }

    val wins = remember { mutableStateListOf<Win>() }
    var ws by remember { mutableIntStateOf(1) }
    var nextId by remember { mutableIntStateOf(1) }
    var overlay by remember { mutableStateOf<String?>(null) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    val term = remember { TermHolder(ctx) }
    val code = remember { CodeState(ctx) }
    val files = remember { FilesState(ctx) }
    LaunchedEffect(tick) { apps = withContext(Dispatchers.Default) { loadApps(ctx) } }

    val aw = area.width / density.density
    val ah = area.height / density.density
    val compact = aw in 1f..639f
    val imeOn = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density) > 0
    val top = wins.lastOrNull { it.ws == ws && !it.minimized }

    fun titleOf(w: Win) = when (w.app) { "files" -> "Files"; "code" -> "Codehub"; "term" -> "Terminal"; else -> "Settings" }
    fun focus(w: Win) {
        w.minimized = false
        if (wins.lastOrNull() !== w) { wins.remove(w); wins.add(w) }
    }
    fun openApp(id: String) {
        overlay = null
        val ex = wins.find { it.app == id }
        if (ex != null) { ex.ws = ws; focus(ex); return }
        if (aw <= 0f) return
        val n = wins.count { it.ws == ws }
        val w = if (aw > 700f) minOf(aw * 0.72f, 900f) else aw - 16f
        val h = (ah - 96f).coerceIn(240f, 760f)
        val x = if (aw > 700f) ((aw - w) / 2f + n * 16f).coerceAtMost(aw - w) else 8f
        val y = (10f + n * 16f).coerceAtMost(40f)
        wins.add(Win(nextId++, id, ws, x, y, w, h))
    }
    fun launch(pkg: String) {
        overlay = null
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let { ctx.startActivity(it) }
    }

    BackHandler(enabled = overlay != null || top != null) {
        if (overlay != null) overlay = null else top?.let { wins.remove(it) }
    }

    Box(Modifier.fillMaxSize().drawBehind { paintWallpaper(prefs.wallpaper) }) {
        if (!isHome && !skipped) {
            SetupScreen(onSkip = { skipped = true })
        } else {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                MenuBar(
                    appName = top?.let { titleOf(it) } ?: "Finder", compact = compact, ws = ws,
                    onWs = { ws = it; overlay = null },
                    onMenu = { id -> if (id == "winmenu") overlay = "winmenu" else openApp(id) },
                    onSearch = { overlay = "spotlight" },
                    onControl = { overlay = "control" }
                )
                Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { area = it }) {
                    if (prefs.showWidget) ClockWidget(Modifier.align(Alignment.TopStart).padding(16.dp))
                    if (prefs.showIcons && !compact) DesktopIcons(Modifier.align(Alignment.TopEnd), onOpen = { openApp(it) })

                    wins.forEach { w ->
                        key(w.id) {
                            if (w.ws == ws && !w.minimized) {
                                val bg = when (w.app) {
                                    "term" -> Color(0xE6080C14)
                                    "settings" -> Color(0xFF0D1422)
                                    else -> Color(0xFF0B111C)
                                }
                                KWindow(
                                    w, titleOf(w), w === top, aw, ah, imeOn, bg,
                                    onFocus = { focus(w) }, onClose = { wins.remove(w) }, onMin = { w.minimized = true }
                                ) {
                                    when (w.app) {
                                        "files" -> FilesApp(files, onOpenCode = { code.openExternal(it); openApp("code") })
                                        "code" -> CodehubApp(code)
                                        "term" -> TerminalApp(term)
                                        else -> SettingsApp(prefs, tick)
                                    }
                                }
                            }
                        }
                    }

                    if (!imeOn) {
                        Dock(
                            running = wins.filter { it.ws == ws && !it.minimized }.map { it.app }.toSet(),
                            compact = compact,
                            pinned = prefs.pins.mapNotNull { p -> apps.find { it.pkg == p } },
                            onApp = { openApp(it) },
                            onLaunchpad = { overlay = if (overlay == "launchpad") null else "launchpad" },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }

                    when (overlay) {
                        "launchpad" -> Launchpad(apps, prefs, onApp = { launch(it) }, onClose = { overlay = null })
                        "spotlight" -> Spotlight(apps, onBuiltin = { openApp(it) }, onApp = { launch(it) }, onClose = { overlay = null })
                        "control" -> ControlCenter(onOpenSettingsApp = { openApp("settings") }, onClose = { overlay = null })
                        "winmenu" -> WindowMenu(
                            wins = wins, titleOf = { titleOf(it) }, ws = ws, top = top,
                            onFocus = { focus(it) },
                            onMinAll = { wins.filter { it.ws == ws }.forEach { it.minimized = true } },
                            onCloseAll = { wins.removeAll { it.ws == ws } },
                            onMove = { n -> top?.let { it.ws = n } },
                            onClose = { overlay = null }
                        )
                    }
                }
            }
        }
    }
}

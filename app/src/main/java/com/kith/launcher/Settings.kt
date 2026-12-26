package com.kith.launcher

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsApp(prefs: Prefs, tick: Int) {
    val ctx = LocalContext.current
    var local by remember { mutableIntStateOf(0) }
    val isHome = remember(tick, local) { isDefaultHome(ctx) }
    val tx = remember(tick, local) { TermuxBridge.installed(ctx) }
    val perm = remember(tick, local) { TermuxBridge.hasPermission(ctx) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { local++ }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Section("Wallpaper") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WALLPAPERS.forEachIndexed { i, wp ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { prefs.wallpaper = i; prefs.save() }) {
                        Box(
                            Modifier.size(width = 84.dp, height = 54.dp).clip(RoundedCornerShape(10.dp))
                                .drawBehind { paintWallpaper(i) }
                                .border(2.dp, if (prefs.wallpaper == i) K.orange else Color.Transparent, RoundedCornerShape(10.dp))
                        )
                        Text(wp.name, color = if (prefs.wallpaper == i) K.orange else K.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        Section("Desktop") {
            SwitchRow("Clock widget", prefs.showWidget) { prefs.showWidget = it; prefs.save() }
            SwitchRow("Desktop icons (wide screens)", prefs.showIcons) { prefs.showIcons = it; prefs.save() }
        }
        Section("Home app") {
            StatusRow(if (isHome) "Kith is your default launcher" else "Kith is not the default launcher", isHome)
            if (!isHome) PillButton("Open home settings") {
                try { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                catch (e: ActivityNotFoundException) { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
        }
        Section("Termux (for the terminal's Termux mode)") {
            StatusRow(if (tx) "Termux is installed" else "Termux not found (get it from F-Droid or GitHub)", tx)
            StatusRow(if (perm) "Kith may run commands in Termux" else "Run-command permission not granted", perm)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tx) PillButton("Open Termux") {
                    ctx.packageManager.getLaunchIntentForPackage(TermuxBridge.PKG)?.let { ctx.startActivity(it) }
                }
                if (tx && !perm) PillButton("Grant permission", K.green) { permLauncher.launch(TermuxBridge.PERM) }
            }
            Text("In Termux, run this once, then restart Termux:", color = K.dim, fontSize = 12.sp)
            Text(
                TermuxBridge.SETUP_CMD, color = K.text, fontSize = 12.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF070B12)).padding(10.dp)
            )
            PillButton("Copy setup command", K.blue) {
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("setup", TermuxBridge.SETUP_CMD))
                Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
            }
        }
        Section("About") {
            Text("Kith 2.0 · a macOS x Arch style launcher for Android", color = K.text, fontSize = 13.sp)
            Text("Files, Codehub (runs Python 3.11), Terminal (Android shell + Termux)", color = K.dim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF111A2A)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title.uppercase(), color = K.dim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun SwitchRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = K.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = K.orange, checkedThumbColor = Color.White))
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(if (ok) K.green else K.red))
        Spacer(Modifier.width(10.dp))
        Text(label, color = K.text, fontSize = 13.sp)
    }
}

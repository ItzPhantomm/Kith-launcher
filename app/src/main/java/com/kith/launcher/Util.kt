package com.kith.launcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

@Composable
fun rememberResumeTick(): Int {
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return tick
}

fun isDefaultHome(c: Context): Boolean {
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val r = c.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
    return r?.activityInfo?.packageName == c.packageName
}

fun batteryPct(c: Context): Int {
    val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return 0
    val l = i.getIntExtra("level", -1)
    val s = i.getIntExtra("scale", 100)
    return if (l < 0) 0 else l * 100 / s
}

fun uptimeText(): String {
    val m = SystemClock.elapsedRealtime() / 60000
    val d = m / 1440; val h = (m % 1440) / 60; val mm = m % 60
    return if (d > 0) "${d}d ${h}h ${mm}m" else "${h}h ${mm}m"
}

fun diskPct(): Int {
    val st = StatFs(Environment.getDataDirectory().path)
    val total = st.blockCountLong * st.blockSizeLong
    val free = st.availableBlocksLong * st.blockSizeLong
    return if (total <= 0) 0 else ((total - free) * 100 / total).toInt()
}

fun hasFileAccess(c: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(c, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

class AppEntry(val label: String, val pkg: String, val icon: ImageBitmap)

fun loadApps(c: Context): List<AppEntry> {
    val pm = c.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .filter { it.activityInfo.packageName != c.packageName }
        .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm).toBitmap(128, 128).asImageBitmap()) }
        .sortedBy { it.label.lowercase() }
}

@Composable
fun KChip(label: String, color: Color = K.text, bg: Color = Color(0xFF1A2335), onClick: () -> Unit) {
    Text(
        label, color = color, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
fun DarkDialog(
    title: String, onDismiss: () -> Unit, confirmText: String? = null,
    onConfirm: () -> Unit = {}, content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = K.panel2, titleContentColor = K.text, textContentColor = K.text,
        title = { Text(title, fontSize = 17.sp) },
        text = content,
        confirmButton = { if (confirmText != null) TextButton(onClick = onConfirm) { Text(confirmText, color = K.orange) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = K.dim) } }
    )
}

@Composable
fun DarkField(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null, focus: Boolean = false
) {
    val fr = remember { FocusRequester() }
    if (focus) LaunchedEffect(Unit) { delay(120); runCatching { fr.requestFocus() } }
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = K.text, fontSize = 15.sp),
        cursorBrush = SolidColor(K.orange),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = modifier.focusRequester(fr),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0x22FFFFFF)).padding(horizontal = 12.dp, vertical = 11.dp)) {
                if (value.isEmpty()) Text(hint, color = K.dim, fontSize = 15.sp)
                inner()
            }
        }
    )
}

@Composable
fun PillButton(label: String, color: Color = K.orange, onClick: () -> Unit) {
    Text(
        label, color = color, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.14f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp)
    )
}

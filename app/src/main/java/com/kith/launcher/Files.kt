package com.kith.launcher

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import android.os.StatFs
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FilesState(val ctx: Context) {
    val root: File = Environment.getExternalStorageDirectory()
    var cur by mutableStateOf(root)
    var grid by mutableStateOf(false)
    var sort by mutableIntStateOf(0)
    var filter by mutableStateOf("")
    var refresh by mutableIntStateOf(0)
    val sortName: String get() = listOf("Name", "Date", "Size")[sort]
    fun canUp() = cur.path != root.path && cur.path != ctx.filesDir.path && cur.parentFile != null
    fun up() { if (canUp()) { cur = cur.parentFile!!; filter = "" } }
    fun go(f: File) { cur = f; filter = "" }
}

private val TEXT_EXT = setOf("py", "txt", "md", "json", "kt", "java", "js", "html", "css", "xml", "sh", "log", "csv", "yml", "yaml", "ini", "toml", "cfg", "properties")
private fun isText(f: File) = f.isFile && f.extension.lowercase() in TEXT_EXT

private fun openWith(ctx: Context, f: File) {
    try {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Open with"))
    } catch (e: Exception) {
        Toast.makeText(ctx, "No app can open this file", Toast.LENGTH_SHORT).show()
    }
}

private fun gb(b: Long) = "%.1f GB".format(b / 1073741824.0)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilesApp(st: FilesState, onOpenCode: (String) -> Unit) {
    val ctx = LocalContext.current
    val tick = rememberResumeTick()
    val granted = remember(tick, st.refresh) { hasFileAccess(ctx) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { st.refresh++ }
    var target by remember { mutableStateOf<File?>(null) }
    var dialog by remember { mutableStateOf("") }
    var plus by remember { mutableStateOf(false) }

    val list = remember(st.cur, st.refresh, st.sort, st.filter, granted) {
        val cmp: Comparator<File> = when (st.sort) {
            1 -> compareByDescending<File> { it.lastModified() }
            2 -> compareByDescending<File> { it.length() }
            else -> compareBy<File> { it.name.lowercase() }
        }
        (st.cur.listFiles()?.toList() ?: emptyList())
            .filter { st.filter.isBlank() || it.name.contains(st.filter, ignoreCase = true) }
            .sortedWith(compareBy<File> { !it.isDirectory }.then(cmp))
    }
    val dateFmt = remember { SimpleDateFormat("d MMM yyyy · HH:mm", Locale.getDefault()) }

    fun grant() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            } catch (e: Exception) {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            permLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        }
    }
    fun openFile(f: File) {
        when {
            f.isDirectory -> st.go(f)
            isText(f) -> onOpenCode(f.path)
            else -> openWith(ctx, f)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 560.dp
        Row(Modifier.fillMaxSize().background(K.panel)) {
            if (wide) {
                Column(Modifier.width(210.dp).fillMaxHeight().background(Color(0xFF0A101B)).padding(12.dp)) {
                    Text("FAVORITES", color = K.dim, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 8.dp))
                    listOf("Storage" to "", "Downloads" to "Download", "Documents" to "Documents", "Pictures" to "Pictures", "DCIM" to "DCIM", "Codehub" to "@code")
                        .forEach { (label, dir) ->
                            val f = when (dir) { "" -> st.root; "@code" -> File(ctx.filesDir, "codehub").apply { mkdirs() }; else -> File(st.root, dir) }
                            val sel = st.cur.path == f.path
                            Text(
                                label, color = if (sel) Color.White else K.text, fontSize = 15.sp,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) K.sel else Color.Transparent)
                                    .clickable { if (f.isDirectory) st.go(f) else Toast.makeText(ctx, "No $label folder", Toast.LENGTH_SHORT).show() }
                                    .padding(horizontal = 12.dp, vertical = 11.dp)
                            )
                        }
                    Spacer(Modifier.weight(1f))
                    val s = remember(st.refresh) { StatFs(Environment.getDataDirectory().path) }
                    val total = s.blockCountLong * s.blockSizeLong
                    val used = total - s.availableBlocksLong * s.blockSizeLong
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF111A2A)).padding(12.dp)) {
                        Text("STORAGE", color = K.dim, fontSize = 11.sp)
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF263044))) {
                            Box(Modifier.fillMaxWidth(if (total > 0) used.toFloat() / total else 0f).fillMaxHeight().background(K.blue))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${gb(used)} / ${gb(total)}", color = K.text, fontSize = 12.sp)
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ToolBtn("‹", enabled = st.canUp()) { st.up() }
                    val crumbs = st.cur.path.removePrefix(st.root.path).split("/").filter { it.isNotEmpty() }
                    Text(
                        (listOf("Storage") + crumbs).joinToString("  /  "), color = K.text, fontSize = 14.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF151D2E))
                            .padding(horizontal = 14.dp).wrapContentHeight(Alignment.CenterVertically)
                    )
                    ToolBtn(if (st.grid) "☰" else "▦") { st.grid = !st.grid }
                    ToolBtn("⇅") { st.sort = (st.sort + 1) % 3 }
                    Box {
                        ToolBtn("+") { plus = true }
                        androidx.compose.material3.DropdownMenu(expanded = plus, onDismissRequest = { plus = false }) {
                            androidx.compose.material3.DropdownMenuItem(text = { Text("New folder") }, onClick = { plus = false; dialog = "newfolder" })
                            androidx.compose.material3.DropdownMenuItem(text = { Text("New file") }, onClick = { plus = false; dialog = "newfile" })
                        }
                    }
                    ToolBtn("⟳") { st.refresh++ }
                }
                Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                    DarkField(st.filter, { st.filter = it }, "Filter in ${st.cur.name.ifEmpty { "Storage" }}…")
                }
                if (!granted) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A2F12)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow file access to browse your storage.", color = K.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("Allow", color = K.orange, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { grant() }.padding(6.dp))
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)) {
                    if (list.isEmpty()) Text("This folder is empty", color = K.dim, fontSize = 14.sp, modifier = Modifier.padding(20.dp))
                    if (!st.grid) {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 10.dp)) {
                            items(list, key = { it.path }) { f ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(onClick = { openFile(f) }, onLongClick = { target = f; dialog = "menu" })
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FileTile(f, 48)
                                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                        Text(f.name, color = K.text, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            dateFmt.format(Date(f.lastModified())) + if (f.isFile) " · ${humanSize(f.length())}" else "",
                                            color = K.dim, fontSize = 12.sp
                                        )
                                    }
                                    if (f.isDirectory) Text("›", color = K.dim, fontSize = 22.sp)
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp)) {
                            items(list, key = { it.path }) { f ->
                                Column(
                                    Modifier.clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(onClick = { openFile(f) }, onLongClick = { target = f; dialog = "menu" })
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    FileTile(f, 56)
                                    Text(f.name, color = K.text, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().background(Color(0xFF0A101B)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text("${list.size} items", color = K.dim, fontSize = 12.sp)
                    Spacer(Modifier.width(14.dp))
                    Text("Sort: ${st.sortName}", color = K.dim, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    Text("Long-press for actions", color = K.dim, fontSize = 12.sp)
                }
            }
        }
    }

    val t = target
    when {
        dialog == "menu" && t != null -> DarkDialog(t.name, { dialog = "" }) {
            Column {
                MenuRow("Open") { dialog = ""; openFile(t) }
                if (isText(t)) MenuRow("Open in Codehub") { dialog = ""; onOpenCode(t.path) }
                if (t.isFile) MenuRow("Open with…") { dialog = ""; openWith(ctx, t) }
                MenuRow("Rename") { dialog = "rename" }
                MenuRow("Copy path") {
                    dialog = ""
                    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("path", t.path))
                    Toast.makeText(ctx, "Path copied", Toast.LENGTH_SHORT).show()
                }
                MenuRow("Delete", K.red) { dialog = "delete" }
            }
        }
        dialog == "rename" && t != null -> {
            var n by remember { mutableStateOf(t.name) }
            DarkDialog("Rename", { dialog = "" }, "Rename", {
                if (n.isNotBlank() && n != t.name) t.renameTo(File(t.parentFile, n.trim()))
                dialog = ""; st.refresh++
            }) { DarkField(n, { n = it }, "Name", focus = true) }
        }
        dialog == "delete" && t != null -> DarkDialog("Delete ${t.name}?", { dialog = "" }, "Delete", {
            t.deleteRecursively(); dialog = ""; st.refresh++
        }) { Text(if (t.isDirectory) "This folder and everything in it will be deleted." else "This can't be undone.", color = K.dim) }
        dialog == "newfolder" || dialog == "newfile" -> {
            var n by remember { mutableStateOf("") }
            val isDir = dialog == "newfolder"
            DarkDialog(if (isDir) "New folder" else "New file", { dialog = "" }, "Create", {
                if (n.isNotBlank()) { val f = File(st.cur, n.trim()); if (isDir) f.mkdirs() else runCatching { f.createNewFile() } }
                dialog = ""; st.refresh++
            }) { DarkField(n, { n = it }, "Name", focus = true) }
        }
    }
}

@Composable
private fun MenuRow(label: String, color: Color = K.text, onClick: () -> Unit) {
    Text(label, color = color, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp))
}

@Composable
private fun ToolBtn(glyph: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF151D2E)).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(glyph, color = if (enabled) K.text else Color(0x44FFFFFF), fontSize = 18.sp) }
}

private fun humanSize(b: Long): String = when {
    b < 1024 -> "$b B"
    b < 1048576 -> "${b / 1024} KB"
    b < 1073741824 -> "${b / 1048576} MB"
    else -> gb(b)
}

@Composable
private fun FileTile(f: File, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(RoundedCornerShape(12.dp)).background(if (f.isDirectory) Color(0xFF16283D) else Color(0xFF1B2232)),
        contentAlignment = Alignment.Center
    ) {
        if (f.isDirectory) FolderGlyph((sizeDp * 0.55f).dp, K.blue)
        else {
            val ext = f.extension.lowercase()
            val c = when (ext) { "py" -> K.yellow; "png", "jpg", "jpeg", "gif", "webp" -> K.green; "mp4", "mkv" -> K.purple; "zip", "rar", "7z", "apk" -> K.orange; else -> K.dim }
            Text(if (ext.isEmpty()) "•" else ext.take(4).uppercase(), color = c, fontSize = (sizeDp * 0.24f).sp, fontWeight = FontWeight.Bold)
        }
    }
}

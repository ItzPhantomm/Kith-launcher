package com.kith.launcher

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.BufferedWriter
import java.io.File

// ---------- fox logo (generated, mirrored) ----------
private val FOX = listOf(
    "    /\\             /\\    ",
    "   /  \\___________/  \\   ",
    "  /  ░▒▒▓▓▓▓▓▓▓▓▓▒▒░  \\  ",
    " /  ▒▓██▓▓▓▓▓▓▓▓▓██▓▒  \\ ",
    "/  ▓█ o ▓▓▓▓▓▓▓▓▓ o █▓  \\",
    "(   ▒▓▓▓▓▓▓▓V▓▓▓▓▓▓▓▒   )",
    "(    ▒▓▓▓▓▓▓▓▓▓▓▓▓▓▒    )",
    " \\   ▒▒▓▓▓▓▓▓▓▓▓▓▓▒▒   / ",
    "  \\_   ▀▓███████▓▀   _/  ",
    "    \\_    ▀▀ ▀▀    _/    ",
    "      `-._______.-`      "
)

private val TAILS = listOf(
    "   (\\   (\\    ||    /)   /)",
    "   ( \\   ( \\  ||   / )  / )",
    "    ( \\   ( \\ ||  / )  / )",
    "     \\ \\   \\ \\||/ /   / /",
    "      \\ \\___\\_\\||/_/__/ /",
    "       \\_____\\_||_/____/",
    "              (__)"
)

private fun foxLine(s: String, ear: Boolean): AnnotatedString = buildAnnotatedString {
    for (ch in s) {
        val c = when (ch) {
            '░' -> Color(0xFF8A4B2A); '▒' -> Color(0xFFB8641F); '▓' -> Color(0xFFE5701F); '█' -> Color(0xFFFF8A2B)
            '▀' -> Color(0xFFE5701F)
            'o', 'V' -> Color.White
            ' ' -> Color.Unspecified
            else -> if (ear) Color(0xFFE9E3DD) else Color(0xFFC9772E)
        }
        withStyle(SpanStyle(color = c)) { append(ch) }
    }
}

private val ANSI = Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]")

sealed interface TItem
class TLine(val text: AnnotatedString) : TItem
class TNeo(val rows: List<Pair<String, String>>) : TItem

fun neoRows(ctx: Context): List<Pair<String, String>> {
    val mi = ActivityManager.MemoryInfo()
    ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
    fun gb(b: Long) = "%.1f GB".format(b / 1073741824.0)
    val st = StatFs(Environment.getDataDirectory().path)
    val total = st.blockCountLong * st.blockSizeLong
    val free = st.availableBlocksLong * st.blockSizeLong
    return listOf(
        "OS" to "Kith 2.0 · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "Host" to "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}",
        "Kernel" to (System.getProperty("os.version") ?: "linux"),
        "Arch" to (Build.SUPPORTED_ABIS.firstOrNull() ?: "?"),
        "Shell" to "persistent /system/bin/sh",
        "Uptime" to uptimeText(),
        "Memory" to "${gb(mi.totalMem - mi.availMem)} / ${gb(mi.totalMem)}",
        "Disk" to "${gb(total - free)} / ${gb(total)}",
        "Battery" to "${batteryPct(ctx)}%"
    )
}

class TermSession(val id: Int, mode0: String, val ctx: Context) {
    var mode by mutableStateOf(mode0)
    val items = mutableStateListOf<TItem>()
    var cwdShell by mutableStateOf(ctx.filesDir.path)
    var cwdTermux by mutableStateOf(TermuxBridge.HOME)
    var busy by mutableStateOf(false)
    var input by mutableStateOf("")
    val history = ArrayList<String>()
    var hIdx = -1
    private var proc: Process? = null
    private var writer: BufferedWriter? = null
    private var shPid = 0
    private var alive = false
    private var job = 0
    private val main = Handler(Looper.getMainLooper())

    val label: String get() = (if (mode == "shell") "sh" else "tx") + " #" + id
    private val cwd: String get() = if (mode == "shell") cwdShell else cwdTermux
    private val home: String get() = if (mode == "shell") ctx.filesDir.path else TermuxBridge.HOME
    fun shortCwd(): String = if (cwd.startsWith(home)) "~" + cwd.removePrefix(home) else cwd

    fun say(t: String, c: Color = K.text) {
        items.add(TLine(AnnotatedString(t, SpanStyle(color = c))))
        if (items.size > 1500) items.removeRange(0, 300)
    }

    fun prompt(cmd: String): AnnotatedString = buildAnnotatedString {
        withStyle(SpanStyle(color = K.blue, fontWeight = FontWeight.Bold)) { append("kith") }
        withStyle(SpanStyle(color = K.dim)) { append("@") }
        withStyle(SpanStyle(color = if (mode == "shell") K.orange else K.green)) { append(if (mode == "shell") "android " else "termux ") }
        withStyle(SpanStyle(color = K.purple)) { append(shortCwd() + " ") }
        withStyle(SpanStyle(color = K.green, fontWeight = FontWeight.Bold)) { append("❯ ") }
        withStyle(SpanStyle(color = K.text)) { append(cmd) }
    }

    fun welcome() {
        items.add(TNeo(neoRows(ctx)))
        say("")
        val found = listOf("sh", "toybox", "ping").filter { File("/system/bin/$it").exists() }.joinToString(", ")
        say("Android /system/bin/sh (API ${Build.VERSION.SDK_INT}) · Found: $found · Switch Mode to Termux for pkg/apt/python. Type `help` for commands.", K.dim)
    }

    private fun help() {
        listOf(
            "help          this list",
            "clear         clear the screen",
            "neofetch      system info with the fox",
            "sysinfo       system info as text",
            "tails         kitsune tails",
            "termux        open the Termux app",
            "termux-setup  how to connect Termux",
            "exit          close this tab",
            "Mode: Shell runs on Android's sh; Mode: Termux runs in Termux (pkg, apt, python...)."
        ).forEach { say(it) }
    }

    private fun setupHelp() {
        listOf(
            "1. Install Termux from F-Droid or GitHub (the Play Store build is outdated) and open it once.",
            "2. In Termux run:  ${TermuxBridge.SETUP_CMD}",
            "3. Close Termux completely and open it again.",
            "4. Allow \"Run commands in Termux environment\" for Kith (Settings app or phone App info > Permissions).",
            "5. Press Mode: Termux here. On Huawei also set Termux battery use to Unrestricted."
        ).forEach { say(it, K.yellow) }
    }

    fun submit(raw: String, requestPerm: () -> Unit) {
        val cmd = raw.trim()
        input = ""; hIdx = -1
        items.add(TLine(prompt(cmd)))
        if (cmd.isEmpty()) return
        if (history.lastOrNull() != cmd) history.add(cmd)
        when {
            cmd == "clear" -> items.clear()
            cmd == "help" -> help()
            cmd == "neofetch" -> items.add(TNeo(neoRows(ctx)))
            cmd == "sysinfo" -> neoRows(ctx).forEach { say(it.first.padEnd(8) + it.second) }
            cmd == "tails" -> TAILS.forEach { say(it, K.orange) }
            cmd == "termux-setup" -> setupHelp()
            cmd == "termux" -> {
                val i = ctx.packageManager.getLaunchIntentForPackage(TermuxBridge.PKG)
                if (i != null) ctx.startActivity(i) else say("Termux isn't installed. Run termux-setup.", K.red)
            }
            mode == "shell" -> sendShell(cmd)
            else -> sendTermux(cmd, requestPerm)
        }
    }

    // ----- shell mode -----
    private fun startShell() {
        try {
            val pb = ProcessBuilder("/system/bin/sh", "-c", "echo __KITH_PID__\$\$; exec /system/bin/sh").redirectErrorStream(true)
            pb.directory(File(cwdShell).takeIf { it.isDirectory } ?: ctx.filesDir)
            pb.environment()["HOME"] = ctx.filesDir.path
            pb.environment()["TERM"] = "dumb"
            val p = pb.start()
            proc = p
            writer = p.outputStream.bufferedWriter()
            alive = true
            Thread { readLoop(p) }.start()
        } catch (e: Exception) {
            say("kith: cannot start shell: ${e.message}", K.red)
        }
    }

    private fun readLoop(p: Process) {
        try {
            val r = p.inputStream.bufferedReader()
            val sb = StringBuilder()
            while (true) {
                val c = r.read()
                if (c == -1) break
                if (c == '\n'.code) {
                    val line = sb.toString(); sb.setLength(0)
                    main.post { onShellLine(line) }
                } else if (c != '\r'.code) sb.append(c.toChar())
            }
        } catch (_: Exception) { }
        main.post { if (proc === p) { alive = false; busy = false; say("[shell exited]", K.dim) } }
    }

    private fun onShellLine(raw: String) {
        val line = ANSI.replace(raw, "")
        val pid = line.indexOf("__KITH_PID__")
        if (pid >= 0) { shPid = line.substring(pid + 12).trim().toIntOrNull() ?: 0; return }
        val end = line.indexOf("__KITH_END__")
        if (end >= 0) {
            val before = line.substring(0, end)
            if (before.isNotEmpty()) say(before)
            val rest = line.substring(end + 12)
            val code = rest.substringBefore(':').toIntOrNull() ?: 0
            val dir = rest.substringAfter(':', "")
            if (dir.isNotEmpty()) cwdShell = dir
            if (code != 0) say("[exit $code]", K.dim)
            busy = false
            return
        }
        val bad = line.contains("not found") || line.contains("denied") || line.contains("No such file")
        say(line, if (bad) Color(0xFFFF7B72) else K.text)
    }

    private fun sendShell(cmd: String) {
        if (proc == null || !alive) startShell()
        busy = true
        val payload = cmd + "\nprintf '__KITH_END__%s:%s\\n' \"\$?\" \"\$(pwd)\"\n"
        Thread {
            try { writer?.write(payload); writer?.flush() }
            catch (e: Exception) { main.post { say("kith: ${e.message}", K.red); busy = false } }
        }.start()
    }

    private fun restartShell() { kill(); busy = false; startShell() }

    fun kill() {
        runCatching { writer?.close() }
        runCatching { proc?.destroy() }
        proc = null; writer = null; alive = false
    }

    // ----- termux mode -----
    private fun sendTermux(cmd: String, requestPerm: () -> Unit) {
        when (TermuxBridge.status(ctx)) {
            1 -> { say("Termux isn't installed. Type termux-setup for steps.", K.red); return }
            2 -> { say("Kith needs permission to run commands in Termux. Asking now… (if no dialog: App info > Permissions > Run commands in Termux)", K.yellow); requestPerm(); return }
        }
        busy = true
        val my = ++job
        val err = TermuxBridge.run(ctx, cmd, cwdTermux) { r -> main.post { onTermux(r, my) } }
        if (err != null) { busy = false; say(err, K.red); return }
        main.postDelayed({ if (busy && job == my) say("…still waiting for Termux (long commands like pkg install take a while). If nothing happens, run termux-setup.", K.dim) }, 10_000)
    }

    private fun onTermux(r: TermuxResult, my: Int) {
        if (my != job) return
        busy = false
        if (r.errmsg.isNotEmpty()) {
            say(r.errmsg, K.red)
            say("Run termux-setup to check allow-external-apps and permissions.", K.dim)
            return
        }
        var body = r.stdout
        val idx = body.lastIndexOf(TermuxBridge.MARK)
        if (idx >= 0) {
            val dir = body.substring(idx + TermuxBridge.MARK.length).trim()
            if (dir.isNotEmpty()) cwdTermux = dir
            body = body.substring(0, idx)
        }
        body.trimEnd('\n').lines().filter { it.isNotEmpty() || body.isNotBlank() }.forEach { if (body.isNotBlank()) say(ANSI.replace(it, "")) }
        if (r.stderr.isNotBlank()) r.stderr.trimEnd('\n').lines().forEach { say(ANSI.replace(it, ""), Color(0xFFFF7B72)) }
        if (r.exit != 0) say("[exit ${r.exit}]", K.dim)
    }

    fun ctrlC() {
        say("^C", K.dim)
        if (mode == "shell") {
            if (!alive || !busy) return
            val pid = shPid
            Thread {
                try {
                    val code = if (pid > 0) Runtime.getRuntime().exec(arrayOf("/system/bin/sh", "-c", "pkill -P $pid")).waitFor() else 1
                    if (code != 0) main.post { restartShell() }
                } catch (e: Exception) { main.post { restartShell() } }
            }.start()
        } else { job++; busy = false; say("(stopped waiting; the Termux command may still be running)", K.dim) }
    }

    fun ctrlD() { say("^D", K.dim); if (mode == "shell") { kill(); busy = false } }

    fun plainText(): String = items.joinToString("\n") {
        when (it) { is TLine -> it.text.text; is TNeo -> it.rows.joinToString("\n") { r -> r.first.padEnd(8) + r.second } }
    }
}

class TermHolder(val ctx: Context) {
    val sessions = mutableStateListOf<TermSession>()
    var active by mutableIntStateOf(0)
    var nextId = 1
    var fontSp by mutableIntStateOf(13)

    init { newSession() }

    fun newSession(mode: String = "shell") {
        val s = TermSession(nextId++, mode, ctx)
        s.welcome()
        sessions.add(s)
        active = sessions.lastIndex
    }

    fun close(i: Int) {
        sessions[i].kill()
        sessions.removeAt(i)
        if (sessions.isEmpty()) newSession() else active = active.coerceAtMost(sessions.lastIndex)
    }
}

@Composable
fun TerminalApp(h: TermHolder) {
    val ctx = LocalContext.current
    val s = h.sessions[h.active.coerceIn(0, h.sessions.lastIndex)]
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = h.fontSp.sp, lineHeight = (h.fontSp + 4).sp)
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        s.say(if (ok) "Permission granted. Run your command again." else "Permission denied. Enable it in App info > Permissions.", if (ok) K.green else K.red)
    }
    val requestPerm = { permLauncher.launch(TermuxBridge.PERM) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(s.id) { delay(150); runCatching { focus.requestFocus() } }

    fun submit(cmd: String) {
        if (cmd.trim() == "exit") { h.close(h.sessions.indexOf(s)); return }
        s.submit(cmd, requestPerm)
    }

    Column(Modifier.fillMaxSize()) {
        // tabs + controls
        Row(
            Modifier.fillMaxWidth().background(Color(0x33000000)).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            h.sessions.forEachIndexed { i, t ->
                val sel = i == h.active
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(if (sel) Color(0xFF1B2232) else Color.Transparent)
                        .border(1.dp, if (sel) K.orange else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { h.active = i }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (t.busy) K.yellow else K.green))
                    Spacer(Modifier.width(8.dp))
                    Text(t.label, color = K.text, fontSize = 14.sp)
                    if (h.sessions.size > 1) Text("  ×", color = K.dim, fontSize = 14.sp, modifier = Modifier.clickable { h.close(i) })
                }
            }
            KChip("+") { h.newSession(s.mode) }
            Spacer(Modifier.width(6.dp))
            KChip("Mode: " + if (s.mode == "shell") "Shell" else "Termux") {
                s.mode = if (s.mode == "shell") "termux" else "shell"
                if (s.mode == "termux") {
                    when (TermuxBridge.status(ctx)) {
                        1 -> s.say("Termux isn't installed. Type termux-setup for steps.", K.red)
                        2 -> { s.say("Termux found, but Kith needs run-command permission. Asking…", K.yellow); requestPerm() }
                        else -> s.say("Termux mode: commands run in Termux (pkg, apt, python…).", K.green)
                    }
                } else s.say("Shell mode: Android's built-in sh.", K.dim)
            }
            KChip("^C") { s.ctrlC() }
            KChip("^D") { s.ctrlD() }
            KChip("Copy") {
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("terminal", s.plainText()))
                Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
            }
            KChip("A−") { if (h.fontSp > 9) h.fontSp-- }
            KChip("A+") { if (h.fontSp < 24) h.fontSp++ }
        }

        key(s.id) {
            val list = rememberLazyListState()
            LaunchedEffect(s.items.size) { if (s.items.isNotEmpty()) list.scrollToItem(s.items.lastIndex) }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), state = list) {
                items(s.items.size) { i ->
                    when (val item = s.items[i]) {
                        is TLine -> Text(item.text, style = mono)
                        is TNeo -> NeoBlock(item.rows, mono)
                    }
                }
            }
        }

        val shortcuts = if (s.mode == "shell") listOf("ls -la", "neofetch", "sysinfo", "clear")
        else listOf("pkg update", "pkg install python", "python -V", "neofetch", "clear")
        Row(Modifier.fillMaxWidth().background(Color(0x33000000)).horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp)) {
            listOf("↑", "↓", "|", "/", "~", "-", ".", "&&").forEach { k ->
                Text(
                    k, color = K.dim, fontSize = 16.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable {
                        when (k) {
                            "↑" -> if (s.history.isNotEmpty()) {
                                s.hIdx = if (s.hIdx == -1) s.history.lastIndex else maxOf(0, s.hIdx - 1)
                                s.input = s.history[s.hIdx]
                            }
                            "↓" -> if (s.hIdx != -1) {
                                if (s.hIdx < s.history.lastIndex) { s.hIdx++; s.input = s.history[s.hIdx] } else { s.hIdx = -1; s.input = "" }
                            }
                            else -> s.input += k
                        }
                        Unit
                    }.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
            shortcuts.forEach { c ->
                Text(c, color = K.text, fontSize = 14.sp, modifier = Modifier.clickable { submit(c) }.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(s.prompt(""), style = mono)
            BasicTextField(
                value = s.input, onValueChange = { s.input = it }, singleLine = true,
                textStyle = mono.copy(color = K.text),
                cursorBrush = SolidColor(K.green),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrect = false, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit(s.input) }),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
        }
    }
}

@Composable
private fun NeoBlock(rows: List<Pair<String, String>>, mono: TextStyle) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        val art = @Composable {
            Column {
                FOX.forEachIndexed { i, l -> Text(foxLine(l, i < 2), style = mono.copy(lineHeight = (mono.fontSize.value + 2).sp), softWrap = false) }
            }
        }
        val info = @Composable {
            Column {
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(color = K.blue, fontWeight = FontWeight.Bold)) { append("kith") }
                    withStyle(SpanStyle(color = K.dim)) { append("@") }
                    withStyle(SpanStyle(color = K.orange, fontWeight = FontWeight.Bold)) { append("android") }
                }, style = mono)
                Box(Modifier.width(220.dp).height(1.dp).background(Color(0x55FFFFFF)))
                Spacer(Modifier.height(6.dp))
                rows.forEach { (k, v) ->
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = K.cyan, fontWeight = FontWeight.Bold)) { append(k.padStart(8)) }
                        append("  ")
                        withStyle(SpanStyle(color = K.text)) { append(v) }
                    }, style = mono)
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    listOf(Color(0xFF1E2535), Color(0xFFFF6B6B), Color(0xFFFF9E4A), Color(0xFFFEBC2E), Color(0xFF3DDC84), Color(0xFF2DD4BF), Color(0xFF4FC3F7), Color(0xFFB48EF7))
                        .forEach { Box(Modifier.size(width = 26.dp, height = 14.dp).background(it)) }
                }
            }
        }
        if (maxWidth > 620.dp) Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { art(); info() }
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { art(); info() }
    }
}

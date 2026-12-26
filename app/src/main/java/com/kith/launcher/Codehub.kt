package com.kith.launcher

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File

private val CBg = Color(0xFF0A0F18)
private val CPanel = Color(0xFF0E1522)
private val CText = Color(0xFFD6DCEA)

private const val STARTER = "# Welcome to Codehub\n# Clean distraction-free editing right inside Kith.\n\ndef greet(name: str) -> str:\n    return f\"Hello, {name}!\"\n\nprint(greet(\"Kith\"))\n"

class OutSeg(val text: String, val kind: Int) // 0 out, 1 err, 2 meta

class CodeState(val ctx: Context) {
    val dir: File = File(ctx.filesDir, "codehub").apply {
        mkdirs()
        if (listFiles().isNullOrEmpty()) File(this, "main.py").writeText(STARTER)
    }
    var files by mutableStateOf(scan())
    var current by mutableStateOf(files.first())
    var tf by mutableStateOf(TextFieldValue(""))
    var dirty by mutableStateOf(false)
    var fontSp by mutableIntStateOf(14)
    var wrap by mutableStateOf(false)
    var showFiles by mutableStateOf(true)
    var showOutput by mutableStateOf(false)
    var running by mutableStateOf(false)
    var statusNote by mutableStateOf("")
    var undoCount by mutableIntStateOf(0)
    val out = mutableStateListOf<OutSeg>()
    var outVersion by mutableIntStateOf(0)
    val runner = PyRunner(ctx)
    private val undo = ArrayList<TextFieldValue>()
    private var lastPush = 0L
    private var loadedOk = true

    init { load(current) }

    fun scan(): List<File> = (dir.listFiles()?.filter { it.isFile } ?: emptyList()).sortedBy { it.name.lowercase() }

    private fun load(f: File) {
        current = f
        val t = runCatching { f.readText() }.getOrNull()
        loadedOk = t != null
        tf = TextFieldValue(t ?: "")
        undo.clear(); undoCount = 0; dirty = false
    }

    fun open(f: File) { save(); load(f) }
    fun openExternal(path: String) { val f = File(path); if (f.isFile) { save(); load(f); files = scan() } }

    fun save() {
        if (loadedOk && dirty) { runCatching { current.writeText(tf.text) }; dirty = false }
    }

    fun edit(n: TextFieldValue) {
        val o = tf
        if (n.text != o.text) {
            val now = System.currentTimeMillis()
            if (now - lastPush > 700) {
                undo.add(o); if (undo.size > 100) undo.removeAt(0)
                undoCount = undo.size; lastPush = now
            }
            dirty = true
        }
        if (n.text.length == o.text.length + 1 && n.selection.collapsed && n.selection.start > 0 && n.text[n.selection.start - 1] == '\n') {
            val pos = n.selection.start
            val prevStart = n.text.lastIndexOf('\n', pos - 2) + 1
            val prev = n.text.substring(prevStart, pos - 1)
            var indent = prev.takeWhile { it == ' ' }
            if (prev.trimEnd().endsWith(":")) indent += "    "
            tf = TextFieldValue(n.text.substring(0, pos) + indent + n.text.substring(pos), TextRange(pos + indent.length))
        } else tf = n
    }

    fun undoAction() {
        if (undo.isEmpty()) return
        tf = undo.removeAt(undo.lastIndex)
        undoCount = undo.size; dirty = true
    }

    fun insert(s: String) {
        val a = tf.selection.min; val b = tf.selection.max
        edit(TextFieldValue(tf.text.replaceRange(a, b, s), TextRange(a + s.length)))
    }

    fun newFile(name: String) {
        val clean = name.trim().replace(Regex("[^A-Za-z0-9_.-]"), "_")
        if (clean.isEmpty()) return
        val f = File(dir, if (clean.endsWith(".py")) clean else "$clean.py")
        if (!f.exists()) f.writeText("")
        save(); files = scan(); load(f)
    }

    fun deleteCurrent() {
        if (current.parentFile?.path != dir.path) { Toast.makeText(ctx, "Only workspace files can be deleted here", Toast.LENGTH_SHORT).show(); return }
        current.delete()
        if (scan().isEmpty()) File(dir, "main.py").writeText(STARTER)
        files = scan(); load(files.first())
    }

    private fun addOut(s: String, kind: Int) {
        out.add(OutSeg(s, kind))
        var total = out.sumOf { it.text.length }
        while (total > 120_000 && out.size > 1) { total -= out[0].text.length; out.removeAt(0) }
        outVersion++
    }

    fun run() {
        if (running) return
        save()
        showOutput = true
        out.clear()
        addOut("▶ python ${current.name}\n", 2)
        running = true; statusNote = ""
        runner.run(current.path, { s, err -> addOut(s, if (err) 1 else 0) }) { ms, ok ->
            running = false
            statusNote = if (ok) "Finished in ${"%.2f".format(ms / 1000.0)}s" else "Failed"
            addOut("\n■ $statusNote\n", 2)
        }
    }

    fun stop() { runner.stop() }

    fun sendInput(line: String) {
        if (!running) return
        addOut(line + "\n", 2)
        runner.send(line)
    }

    fun clearOut() { out.clear(); outVersion++ }
}

// ---------- Python highlighting ----------
private val KW = Regex("""\b(?:and|as|assert|async|await|break|class|continue|def|del|elif|else|except|finally|for|from|global|if|import|in|is|lambda|None|nonlocal|not|or|pass|raise|return|True|False|try|while|with|yield)\b""")
private val BUILTIN = Regex("""\b(?:print|len|range|int|str|float|bool|list|dict|set|tuple|open|input|enumerate|zip|map|filter|sum|min|max|abs|sorted|type|isinstance|self)\b""")
private val NUM = Regex("""\b\d+(?:\.\d+)?\b""")
private val DEF = Regex("""\b(?:def|class)\s+([A-Za-z_]\w*)""")
private val DECO = Regex("""^\s*@[\w.]+""", RegexOption.MULTILINE)
private val STR = Regex("""\x22{3}[\s\S]*?\x22{3}|'{3}[\s\S]*?'{3}|\x22(?:\\.|[^\x22\\\n])*\x22|'(?:\\.|[^'\\\n])*'""")
private val COM = Regex("""#[^\n]*""")

private fun AnnotatedString.Builder.mark(src: String, re: Regex, c: Color, g: Int = 0) {
    for (m in re.findAll(src)) {
        val r = m.groups[g]?.range ?: continue
        addStyle(SpanStyle(color = c), r.first, r.last + 1)
    }
}

private fun highlight(src: String): AnnotatedString = buildAnnotatedString {
    append(src)
    mark(src, NUM, Color(0xFFF78C6C))
    mark(src, BUILTIN, Color(0xFF4FC3F7))
    mark(src, KW, Color(0xFFC792EA))
    mark(src, DEF, Color(0xFF82AAFF), 1)
    mark(src, DECO, Color(0xFFFFCB6B))
    mark(src, STR, Color(0xFF9AE6B4))
    mark(src, COM, Color(0xFF5C6B84))
}

private object PyHighlight : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(highlight(text.text), OffsetMapping.Identity)
}

@Composable
fun CodehubApp(st: CodeState) {
    val ctx = LocalContext.current
    LaunchedEffect(st.tf.text) { delay(500); st.save() }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-python")) { uri: Uri? ->
        if (uri != null) {
            runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(st.tf.text.toByteArray()) } }
                .onSuccess { Toast.makeText(ctx, "Exported", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "Export failed", Toast.LENGTH_SHORT).show() }
        }
    }
    var newFile by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val mono = FontFamily.Monospace
    val style = TextStyle(color = CText, fontFamily = mono, fontSize = st.fontSp.sp, lineHeight = (st.fontSp + 7).sp)
    val before = st.tf.text.substring(0, st.tf.selection.start.coerceIn(0, st.tf.text.length))
    val ln = before.count { it == '\n' } + 1
    val col = before.length - (before.lastIndexOf('\n') + 1) + 1
    val lineCount = st.tf.text.count { it == '\n' } + 1

    BoxWithConstraints(Modifier.fillMaxSize().background(CBg)) {
        val wide = maxWidth > 560.dp
        Row(Modifier.fillMaxSize()) {
            if (st.showFiles && wide) {
                Column(Modifier.width(200.dp).fillMaxHeight().background(CPanel).padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)) {
                        Text("WORKSPACE", color = K.dim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text("+", color = K.text, fontSize = 22.sp, modifier = Modifier.clickable { newFile = true }.padding(horizontal = 8.dp))
                    }
                    st.files.forEach { f ->
                        val sel = f.path == st.current.path
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (sel) K.sel else Color.Transparent)
                                .clickable { st.open(f) }.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(K.orange)); Spacer(Modifier.width(10.dp))
                            Text(f.name, color = if (sel) Color.White else K.text, fontSize = 15.sp, maxLines = 1)
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(Modifier.fillMaxWidth().background(CPanel).horizontalScroll(rememberScrollState()).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (st.running) KChip("■ Stop", K.red, Color(0xFF3A1A1E)) { st.stop() }
                    else KChip("▶ Run", K.green, Color(0xFF143324)) { st.run() }
                    KChip(if (st.showFiles) "Hide files" else "Files", if (st.showFiles) K.blue else K.text, if (st.showFiles) Color(0xFF16375F) else Color(0xFF1A2335)) { st.showFiles = !st.showFiles }
                    KChip("+ New") { newFile = true }
                    KChip("↶ Undo", if (st.undoCount > 0) K.text else Color(0x55FFFFFF)) { st.undoAction() }
                    KChip("Wrap", if (st.wrap) K.blue else K.text, if (st.wrap) Color(0xFF16375F) else Color(0xFF1A2335)) { st.wrap = !st.wrap }
                    KChip("⬇ Export") { st.save(); saver.launch(st.current.name) }
                    KChip("A−") { if (st.fontSp > 9) st.fontSp-- }
                    KChip("A+") { if (st.fontSp < 24) st.fontSp++ }
                    KChip("Delete", K.red, Color(0xFF2A1519)) { confirmDelete = true }
                }
                if (st.showFiles && !wide) {
                    Column(Modifier.fillMaxWidth().heightIn(max = 140.dp).background(CPanel).verticalScroll(rememberScrollState())) {
                        st.files.forEach { f ->
                            Text(f.name, color = if (f.path == st.current.path) Color.White else K.text, fontSize = 14.sp, fontFamily = mono,
                                modifier = Modifier.fillMaxWidth().clickable { st.open(f) }.padding(horizontal = 14.dp, vertical = 9.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(K.orange)); Spacer(Modifier.width(8.dp))
                    Text(st.current.name, color = K.text, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("Python", color = K.orange, fontSize = 13.sp)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(K.line))

                val vs = rememberScrollState()
                val hs = rememberScrollState()
                Row(Modifier.weight(1f).fillMaxWidth().verticalScroll(vs)) {
                    if (!st.wrap) {
                        Text(
                            (1..lineCount).joinToString("\n"),
                            style = style.copy(color = Color(0xFF55627A), textAlign = TextAlign.End),
                            modifier = Modifier.width(46.dp).padding(end = 10.dp, top = 8.dp)
                        )
                    } else Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f).then(if (st.wrap) Modifier else Modifier.horizontalScroll(hs)).padding(top = 8.dp)) {
                        BasicTextField(
                            value = st.tf, onValueChange = { st.edit(it) },
                            textStyle = style, cursorBrush = SolidColor(Color.White),
                            visualTransformation = PyHighlight,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrect = false),
                            modifier = (if (st.wrap) Modifier.fillMaxWidth() else Modifier.widthIn(min = 300.dp)).heightIn(min = 240.dp)
                        )
                    }
                }

                if (st.showOutput) OutputPanel(st)

                Row(Modifier.fillMaxWidth().background(CPanel).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
                    listOf("Tab", ":", "(", ")", "[", "]", "{", "}", "\"", "'", "=", "->", "#", "_", ".", ",").forEach { k ->
                        Text(k, color = CText, fontSize = 15.sp, fontFamily = mono,
                            modifier = Modifier.clickable { st.insert(if (k == "Tab") "    " else k) }.padding(horizontal = 14.dp, vertical = 9.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().background(Color(0xFF0A111C)).padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (st.running) K.yellow else if (st.dirty) K.orange else K.green))
                    Spacer(Modifier.width(8.dp))
                    Text(if (st.running) "Running…" else if (st.dirty) "Saving…" else "Saved", color = K.dim, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    Text("Ln $ln, Col $col  ·  UTF-8", color = K.dim, fontSize = 12.sp)
                }
            }
        }
    }

    if (newFile) {
        var name by remember { mutableStateOf("") }
        DarkDialog("New Python file", { newFile = false }, "Create", { st.newFile(name); newFile = false }) {
            DarkField(name, { name = it }, "script.py", focus = true)
        }
    }
    if (confirmDelete) {
        DarkDialog("Delete ${st.current.name}?", { confirmDelete = false }, "Delete", { confirmDelete = false; st.deleteCurrent() }) {
            Text("This can't be undone.", color = K.dim)
        }
    }
}

@Composable
private fun OutputPanel(st: CodeState) {
    val scroll = rememberScrollState()
    var input by remember { mutableStateOf("") }
    LaunchedEffect(st.outVersion) { delay(30); scroll.scrollTo(scroll.maxValue) }
    val text = buildAnnotatedString {
        for (seg in st.out) {
            val c = when (seg.kind) { 1 -> Color(0xFFFF7B72); 2 -> Color(0xFF6C7A93); else -> Color(0xFFD6DCEA) }
            withStyle(SpanStyle(color = c)) { append(seg.text) }
        }
    }
    Column(Modifier.fillMaxWidth().height(190.dp).background(Color(0xFF070B12))) {
        Row(Modifier.fillMaxWidth().background(CPanel).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("OUTPUT", color = K.dim, fontSize = 11.sp)
            Spacer(Modifier.width(10.dp))
            Text(if (st.running) "running…" else st.statusNote, color = K.dim, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text("Clear", color = K.text, fontSize = 12.sp, modifier = Modifier.clickable { st.clearOut() }.padding(8.dp))
            Text("✕", color = K.text, fontSize = 13.sp, modifier = Modifier.clickable { st.showOutput = false }.padding(8.dp))
        }
        Text(
            text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp,
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 12.dp, vertical = 6.dp)
        )
        Row(Modifier.fillMaxWidth().background(CPanel).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("❯", color = if (st.running) K.green else K.dim, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = input, onValueChange = { input = it }, singleLine = true, enabled = st.running,
                textStyle = TextStyle(color = CText, fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                cursorBrush = SolidColor(K.green),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send, autoCorrect = false, capitalization = KeyboardCapitalization.None),
                keyboardActions = KeyboardActions(onSend = { st.sendInput(input); input = "" }),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box { if (input.isEmpty()) Text(if (st.running) "type input for input() and press Send" else "press ▶ Run to start", color = Color(0xFF55627A), fontSize = 12.sp); inner() }
                }
            )
        }
    }
}

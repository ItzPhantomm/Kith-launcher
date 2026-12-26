package com.kith.launcher

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.util.concurrent.LinkedBlockingQueue

/** Called from kith_runner.py. */
interface PyIO {
    fun emit(s: String)
    fun emitErr(s: String)
    fun readLine(prompt: String): String?
    fun started(tid: Long)
}

/** Public named class so Python can call its methods reliably. */
class PyBridge(
    private val outFn: (String) -> Unit,
    private val errFn: (String) -> Unit,
    private val inFn: () -> String?,
    private val startFn: (Long) -> Unit
) : PyIO {
    override fun emit(s: String) = outFn(s)
    override fun emitErr(s: String) = errFn(s)
    override fun readLine(prompt: String): String? = inFn()
    override fun started(tid: Long) = startFn(tid)
}

class PyRunner(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val stdin = LinkedBlockingQueue<String>()
    @Volatile private var tid = 0L
    @Volatile var running = false
        private set

    fun send(line: String) { stdin.offer(line) }

    fun run(path: String, onOut: (String, Boolean) -> Unit, onDone: (Long, Boolean) -> Unit) {
        if (running) return
        running = true
        stdin.clear()
        Thread {
            val t0 = SystemClock.elapsedRealtime()
            var ok = true
            try {
                if (!Python.isStarted()) Python.start(AndroidPlatform(ctx.applicationContext))
                val bridge = PyBridge(
                    { s -> main.post { onOut(s, false) } },
                    { s -> main.post { onOut(s, true) } },
                    { val l = stdin.take(); if (l == EOF) null else l },
                    { t -> tid = t }
                )
                Python.getInstance().getModule("kith_runner").callAttr("run", path, bridge)
            } catch (e: Throwable) {
                ok = false
                main.post { onOut("Runner error: ${e.message}\n", true) }
            }
            running = false
            tid = 0L
            val ms = SystemClock.elapsedRealtime() - t0
            main.post { onDone(ms, ok) }
        }.start()
    }

    fun stop() {
        val t = tid
        if (!running) return
        stdin.offer(EOF)
        if (t != 0L) Thread {
            runCatching { Python.getInstance().getModule("kith_runner").callAttr("stop", t) }
        }.start()
    }

    companion object { const val EOF = "\u0000EOF" }
}

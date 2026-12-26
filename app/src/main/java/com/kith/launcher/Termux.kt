package com.kith.launcher

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.concurrent.ConcurrentHashMap

class TermuxResult(val stdout: String, val stderr: String, val exit: Int, val errmsg: String)

object TermuxBridge {
    const val PKG = "com.termux"
    const val PERM = "com.termux.permission.RUN_COMMAND"
    const val ACTION_RESULT = "com.kith.launcher.TERMUX_RESULT"
    const val PREFIX = "/data/data/com.termux/files/usr"
    const val HOME = "/data/data/com.termux/files/home"
    const val MARK = "__KITH_CWD__"
    const val SETUP_CMD = "mkdir -p ~/.termux && echo \"allow-external-apps=true\" >> ~/.termux/termux.properties"

    // $0 = working dir, $1 = command
    private const val SCRIPT = "cd \"\$0\" 2>/dev/null || cd \"\$HOME\"; eval \"\$1\"; ec=\$?; printf '\\n__KITH_CWD__%s' \"\$(pwd)\"; exit \$ec"

    private val callbacks = ConcurrentHashMap<Int, (TermuxResult) -> Unit>()
    private var nextId = 1
    private var registered = false

    fun installed(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo(PKG, 0); true }.getOrDefault(false)
    fun hasPermission(ctx: Context) = ContextCompat.checkSelfPermission(ctx, PERM) == PackageManager.PERMISSION_GRANTED

    /** 0 = ready, 1 = Termux missing, 2 = permission missing */
    fun status(ctx: Context): Int = if (!installed(ctx)) 1 else if (!hasPermission(ctx)) 2 else 0

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val id = i.getIntExtra("kith_id", -1)
            val cb = callbacks.remove(id) ?: return
            val b = i.getBundleExtra("result")
            val r = if (b == null) TermuxResult("", "", 1, "No result came back from Termux")
            else TermuxResult(b.getString("stdout") ?: "", b.getString("stderr") ?: "", b.getInt("exitCode", 0), b.getString("errmsg") ?: "")
            cb(r)
        }
    }

    private fun ensureReceiver(ctx: Context) {
        if (registered) return
        ContextCompat.registerReceiver(ctx.applicationContext, receiver, IntentFilter(ACTION_RESULT), ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
    }

    /** Returns an error message, or null when the command was handed to Termux. */
    fun run(ctx: Context, cmd: String, cwd: String, cb: (TermuxResult) -> Unit): String? {
        ensureReceiver(ctx)
        val id = synchronized(this) { nextId++ }
        callbacks[id] = cb
        val flags = PendingIntent.FLAG_ONE_SHOT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        val pi = PendingIntent.getBroadcast(
            ctx, id, Intent(ACTION_RESULT).setPackage(ctx.packageName).putExtra("kith_id", id), flags
        )
        val i = Intent()
            .setClassName(PKG, "com.termux.app.RunCommandService")
            .setAction("com.termux.RUN_COMMAND")
            .putExtra("com.termux.RUN_COMMAND_PATH", "$PREFIX/bin/bash")
            .putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", SCRIPT, cwd, cmd))
            .putExtra("com.termux.RUN_COMMAND_WORKDIR", HOME)
            .putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            .putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pi)
        return try {
            ctx.startForegroundService(i)
            null
        } catch (e: Exception) {
            callbacks.remove(id)
            "Couldn't reach Termux: ${e.message}"
        }
    }
}

package com.example.pocketlauncher.engine

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The last game launch, written to app storage as it happens so it survives a crash or a
 * forced close. The native core logger appends to the same file. Nothing is uploaded.
 */
internal object LaunchTrail {
    private const val MAX_CHARS = 48 * 1024
    private fun file(context: Context) = File(context.filesDir, "last_launch.txt")
    private fun time(millis: Long) = SimpleDateFormat("d MMM HH:mm:ss", Locale.UK).format(Date(millis))

    /** Returns the path for the native logger. */
    fun start(context: Context, system: String): String {
        val target = file(context)
        runCatching { target.writeText(time(System.currentTimeMillis()) + " Launching " + system + "\n") }
        return target.absolutePath
    }

    fun note(context: Context, text: String) {
        runCatching { file(context).appendText(time(System.currentTimeMillis()) + " " + text + "\n") }
    }

    fun read(context: Context): String = runCatching { file(context).readText().take(MAX_CHARS).trim() }.getOrDefault("")

    /** Why Android last ended the app, which is the only record of a native crash. */
    fun exits(context: Context): String {
        if (Build.VERSION.SDK_INT < 30) return ""
        return runCatching {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            manager.getHistoricalProcessExitReasons(context.packageName, 0, 4).joinToString("\n") {
                val reason = when (it.reason) {
                    ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native crash"
                    ApplicationExitInfo.REASON_CRASH -> "App crash"
                    ApplicationExitInfo.REASON_ANR -> "Not responding"
                    ApplicationExitInfo.REASON_LOW_MEMORY -> "Low memory"
                    ApplicationExitInfo.REASON_SIGNALED -> "Killed by signal"
                    ApplicationExitInfo.REASON_EXIT_SELF -> "Closed itself"
                    ApplicationExitInfo.REASON_USER_REQUESTED -> "Closed by user or system"
                    else -> "Other (" + it.reason + ")"
                }
                time(it.timestamp) + " " + reason + ", status " + it.status +
                    (it.description?.let { text -> ", " + text.take(160) } ?: "")
            }
        }.getOrDefault("")
    }
}

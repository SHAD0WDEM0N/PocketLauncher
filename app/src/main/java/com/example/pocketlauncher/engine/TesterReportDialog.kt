package com.example.pocketlauncher.engine

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.example.pocketlauncher.BuildConfig
import com.example.pocketlauncher.theme.AppearancePreferences

/** Preview before clipboard/share. Only the Settings entry allows a share-sheet launch. */
internal object TesterReportDialog {
    @Suppress("DEPRECATION")
    private fun device(activity: Activity): DeviceReport {
        val display = activity.windowManager.defaultDisplay
        val mode = display.mode
        val manager = activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return DeviceReport(
            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT,
            Build.SUPPORTED_ABIS.firstOrNull() ?: "Unavailable",
            mode.physicalWidth, mode.physicalHeight, display.refreshRate,
            activity.resources.displayMetrics.densityDpi,
            manager.deviceConfigurationInfo.glEsVersion
        )
    }

    fun show(activity: Activity, allowShare: Boolean = true) {
        val log = LaunchTrail.read(activity)
        val exits = LaunchTrail.exits(activity)
        val report = DiagnosticReport.format(device(activity), TesterDiagnostics.recorder.snapshot()) +
            (if (log.isEmpty()) "" else "\nLast game launch (saved on this device)\n$log\n") +
            (if (exits.isEmpty()) "" else "\nRecent app exits\n$exits\n")
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val preview = TextView(activity).apply {
            text = "Review before sharing. No automatic upload. The last game launch log is saved on this device.\n" +
                (if (allowShare) "A Copy • X Share • B Close • D-pad Scroll" else "A Copy • B Close • D-pad Scroll") + "\n\n" + report
            textSize = 13f
            setPadding(dp(18), dp(8), dp(18), dp(12))
        }
        val scroll = ScrollView(activity).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            addView(preview)
        }
        val builder = AlertDialog.Builder(activity, AppearancePreferences.dialogStyle(activity))
            .setTitle("Tester diagnostics")
            .setView(scroll)
            .setPositiveButton("Copy", null)
            .setNegativeButton("Close", null)
        if (allowShare) builder.setNeutralButton("Share", null)
        val dialog = builder.create()
        fun copy() {
            val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("PocketLauncher diagnostics", report))
            Toast.makeText(activity, "Diagnostics copied", Toast.LENGTH_SHORT).show()
        }
        fun share() {
            if (!allowShare) return
            try {
                activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, report)
                }, "Share PocketLauncher diagnostics"))
            } catch (_: android.content.ActivityNotFoundException) {
                Toast.makeText(activity, "No compatible sharing app", Toast.LENGTH_SHORT).show()
            }
        }
        dialog.setOnKeyListener { _, key, event ->
            when (key) {
                KeyEvent.KEYCODE_BUTTON_A -> {
                    if (event.action == KeyEvent.ACTION_UP) copy()
                    true
                }
                KeyEvent.KEYCODE_BUTTON_B -> {
                    if (event.action == KeyEvent.ACTION_UP) dialog.dismiss()
                    true
                }
                KeyEvent.KEYCODE_BUTTON_X -> {
                    if (allowShare && event.action == KeyEvent.ACTION_UP) share()
                    true
                }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (event.action == KeyEvent.ACTION_DOWN)
                        scroll.smoothScrollBy(0, if (key == KeyEvent.KEYCODE_DPAD_UP) -dp(90) else dp(90))
                    true
                }
                else -> false
            }
        }
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { copy() }
        if (allowShare) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { share() }
        scroll.requestFocus()
    }
}

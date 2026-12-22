package com.example.pocketlauncher.ui

import android.app.Activity
import android.app.AlertDialog
import android.view.KeyEvent
import android.widget.ScrollView
import android.widget.TextView
import com.example.pocketlauncher.BuildConfig
import com.example.pocketlauncher.theme.AppearancePreferences
import java.io.IOException

/** Legal notices and the licence texts bundled in assets/licenses. */
internal object LicencesDialog {
    private const val SOURCE = "https://github.com/SHAD0WDEM0N/PocketLauncher/tree/"

    private fun about() = "PocketLauncher ${BuildConfig.VERSION_NAME}\n" +
        "Copyright (C) 2026 Upkite Studios\n\n" +
        "PocketLauncher is free software under the GNU GPL, version 3 or later. " +
        "It comes with ABSOLUTELY NO WARRANTY. You may redistribute it under the terms of that licence.\n\n" +
        "Emulator cores and libraries keep their own licences, listed in this menu. " +
        "AndroidX and Kotlin libraries use the Apache License 2.0.\n\n" +
        "Source code for this build:\n" + SOURCE + BuildConfig.SOURCE_COMMIT

    fun show(activity: Activity) {
        val files = activity.assets.list("licenses").orEmpty().sorted()
        val titles = arrayOf("About and source code") + files.map { it.removeSuffix(".txt") }
        AlertDialog.Builder(activity, AppearancePreferences.dialogStyle(activity))
            .setTitle("Licences")
            .setItems(titles) { _, index ->
                val body = if (index == 0) about() else try {
                    activity.assets.open("licenses/" + files[index - 1]).bufferedReader().use { it.readText() }
                } catch (e: IOException) {
                    "Unable to read this licence: ${e.message}"
                }
                text(activity, titles[index], body)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun text(activity: Activity, title: String, body: String) {
        val pad = (16 * activity.resources.displayMetrics.density).toInt()
        // One view per paragraph keeps very long licence files responsive.
        val column = android.widget.LinearLayout(activity).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
            body.split("\n\n").forEach { paragraph ->
                addView(TextView(activity).apply { text = paragraph + "\n"; textSize = 13f })
            }
        }
        val scroll = ScrollView(activity).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            addView(column)
        }
        val dialog = AlertDialog.Builder(activity, AppearancePreferences.dialogStyle(activity))
            .setTitle(title)
            .setView(scroll)
            .setNegativeButton("Back") { _, _ -> show(activity) }
            .create()
        dialog.setOnKeyListener { _, key, event ->
            when (key) {
                KeyEvent.KEYCODE_BUTTON_B -> {
                    if (event.action == KeyEvent.ACTION_UP) { dialog.dismiss(); show(activity) }
                    true
                }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (event.action == KeyEvent.ACTION_DOWN)
                        scroll.smoothScrollBy(0, (if (key == KeyEvent.KEYCODE_DPAD_UP) -6 else 6) * pad)
                    true
                }
                else -> false
            }
        }
        dialog.show()
        scroll.requestFocus()
    }
}

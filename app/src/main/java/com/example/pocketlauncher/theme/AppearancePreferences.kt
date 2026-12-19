package com.example.pocketlauncher.theme

import android.content.Context
import com.example.pocketlauncher.R

/** One launcher preference, separate from all per-platform game graphics settings. */
object AppearancePreferences{
    private const val PREFS="launcher_appearance"
    private const val KEY="mode"
    fun load(context:Context)=PocketAppearance.fromStored(context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(KEY,null))
    fun save(context:Context,appearance:PocketAppearance){
        context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString(KEY,appearance.name).apply()
    }
    fun dialogStyle(context:Context)=if(load(context)==PocketAppearance.WHITE)R.style.PocketMenuDialogLight else R.style.PocketMenuDialog
}

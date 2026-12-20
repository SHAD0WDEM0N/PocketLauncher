package com.example.pocketlauncher.engine

import android.content.Context
import android.content.SharedPreferences

/** Individual saved bindings/delays override the global default; old per-system settings survive. */
class HotkeyPreferences(context:Context,system:String){
    companion object { const val GLOBAL="GLOBAL" }
    val isGlobal=system==GLOBAL
    private val global=context.getSharedPreferences("hotkeys_GLOBAL",Context.MODE_PRIVATE)
    private val prefs=if(isGlobal)global else context.getSharedPreferences("hotkeys_"+DisplayProfile.system(system),Context.MODE_PRIVATE)
    init{
        val retired=listOf("action_SAVE","action_LOAD","action_FAST","action_EXIT","action_FPS","fallback")
        if(retired.any{prefs.contains(it)}){
            val edit=prefs.edit()
            retired.forEach{edit.remove(it)}
            edit.apply()
        }
    }
    private fun readMask(p:SharedPreferences):Int?=if(p.contains("action_MENU"))runCatching{p.getInt("action_MENU",Hotkeys.DEFAULT_MENU)}.getOrNull() else null
    private fun readDelay(p:SharedPreferences):Long?=if(p.contains("delay"))runCatching{p.getLong("delay",Hotkeys.DEFAULT_DELAY)}.getOrNull() else null
    fun effective()=Hotkeys.resolveShortcut(readMask(global),readDelay(global),
        if(isGlobal)null else readMask(prefs),if(isGlobal)null else readDelay(prefs))
    fun mask()=effective().mask
    fun delay()=effective().delay
    fun hasOverride()=!isGlobal&&(prefs.contains("action_MENU")||prefs.contains("delay"))
    fun bindings():List<HotkeyBinding> = listOf(HotkeyBinding(HotkeyAction.MENU,mask())).filter{it.mask!=0}
    fun set(mask:Int):String?{
        if(!Hotkeys.valid(mask))return "Choose up to three buttons; opposite directions are not allowed."
        prefs.edit().putInt("action_MENU",mask).apply()
        return null
    }
    fun setDelay(value:Long){if(value in Hotkeys.delays)prefs.edit().putLong("delay",value).apply()}
    // Reset only shortcut fields, never unrelated data. For a system this means inherit the global profile.
    fun reset(){prefs.edit().remove("action_MENU").remove("delay").apply()}
}

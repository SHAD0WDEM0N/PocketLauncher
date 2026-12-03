package com.example.pocketlauncher.engine

import android.content.Context

/** Keep the existing menu binding and delay; retire all other legacy shortcuts. */
class HotkeyPreferences(context:Context,system:String){
    private val prefs=context.getSharedPreferences("hotkeys_"+DisplayProfile.system(system),Context.MODE_PRIVATE)
    init{
        val retired=listOf("action_SAVE","action_LOAD","action_FAST","action_EXIT","action_FPS","fallback")
        if(retired.any{prefs.contains(it)}){
            val edit=prefs.edit()
            retired.forEach{edit.remove(it)}
            edit.apply()
        }
    }
    fun mask()=prefs.getInt("action_MENU",Hotkeys.DEFAULT_MENU).let{if(Hotkeys.valid(it))it else Hotkeys.DEFAULT_MENU}
    fun delay()=prefs.getLong("delay",Hotkeys.DEFAULT_DELAY).takeIf{it in Hotkeys.delays}?:Hotkeys.DEFAULT_DELAY
    fun bindings():List<HotkeyBinding> = listOf(HotkeyBinding(HotkeyAction.MENU,mask())).filter{it.mask!=0}
    fun set(mask:Int):String?{
        if(!Hotkeys.valid(mask))return "Choose up to three buttons; opposite directions are not allowed."
        prefs.edit().putInt("action_MENU",mask).apply()
        return null
    }
    fun setDelay(value:Long){if(value in Hotkeys.delays)prefs.edit().putLong("delay",value).apply()}
    fun reset(){prefs.edit().clear().apply()}
}

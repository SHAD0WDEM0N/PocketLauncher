package com.example.pocketlauncher.engine

import android.content.Context

class HotkeyPreferences(context:Context,system:String){
    private val prefs=context.getSharedPreferences("hotkeys_"+DisplayProfile.system(system),Context.MODE_PRIVATE)
    fun mask(action:HotkeyAction)=prefs.getInt("action_"+action.name,Hotkeys.default(action)).let{if(Hotkeys.valid(it))it else Hotkeys.default(action)}
    fun delay()=prefs.getLong("delay",Hotkeys.DEFAULT_DELAY).takeIf{it in Hotkeys.delays}?:Hotkeys.DEFAULT_DELAY
    fun fallback()=prefs.getBoolean("fallback",false)
    fun bindings():List<HotkeyBinding> = HotkeyAction.entries.map{HotkeyBinding(it,mask(it))}.filter{it.mask!=0}+
        if(fallback()&&HotkeyAction.entries.none{mask(it)==Hotkeys.FALLBACK})listOf(HotkeyBinding(HotkeyAction.MENU,Hotkeys.FALLBACK)) else emptyList()
    fun set(action:HotkeyAction,mask:Int):String?{
        if(!Hotkeys.valid(mask))return "Choose up to three buttons; opposite directions are not allowed."
        if(mask!=0&&HotkeyAction.entries.any{it!=action&&mask(it)==mask})return "That combination is already assigned."
        if(mask==Hotkeys.FALLBACK&&fallback()&&action!=HotkeyAction.MENU)return "Disable the fallback first."
        prefs.edit().putInt("action_"+action.name,mask).apply()
        return null
    }
    fun setDelay(value:Long){if(value in Hotkeys.delays)prefs.edit().putLong("delay",value).apply()}
    fun toggleFallback():String?{
        if(!fallback()&&HotkeyAction.entries.any{it!=HotkeyAction.MENU&&mask(it)==Hotkeys.FALLBACK})return "The fallback combination is already assigned."
        prefs.edit().putBoolean("fallback",!fallback()).apply();return null
    }
    fun reset(){prefs.edit().clear().apply()}
}

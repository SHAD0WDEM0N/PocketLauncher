package com.example.pocketlauncher.quick

import android.content.Context

/** Records only apps successfully launched from PocketLauncher. Never reads another app's usage data. */
class NativeUsageStore(context:Context){
    private val preferences=context.applicationContext.getSharedPreferences("native_launch_history",Context.MODE_PRIVATE)
    fun snapshot():Map<String,NativeUsage> = preferences.all.mapNotNull{(key,value)->
        (value as? String)?.let{NativeUsage.decode(it)}?.let{key to it}
    }.toMap()
    fun record(id:String,now:Long=System.currentTimeMillis()):NativeUsage{
        val previous=NativeUsage.decode(preferences.getString(id,"").orEmpty())?:NativeUsage()
        val next=previous.record(now)
        preferences.edit().putString(id,next.encode()).apply()
        return next
    }
}

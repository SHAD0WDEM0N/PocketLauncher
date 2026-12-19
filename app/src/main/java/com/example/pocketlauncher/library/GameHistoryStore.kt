package com.example.pocketlauncher.library

import android.content.Context

/** Sparse, private history independent of the rescan/scraper snapshot. */
class GameHistoryStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("game_history",Context.MODE_PRIVATE)
    companion object{private val lock=Any()}
    fun snapshot():Map<String,GameHistory> = synchronized(lock){
        prefs.all.mapNotNull{(key,value)->
            val record=(value as? String)?.let{GameHistory.decode(it)}
            if(record!=null && GameHistory.key(key.substringBefore(':'),key.substringAfter(':',""))==key)key to record else null
        }.toMap()
    }
    private fun get(key:String)=GameHistory.decode(prefs.getString(key,"").orEmpty())?:GameHistory()
    private fun put(key:String,record:GameHistory){
        val editor=prefs.edit()
        if(record==GameHistory())editor.remove(key) else editor.putString(key,record.encode())
        editor.apply()
    }
    fun restoreMissing(records:Map<String,GameHistory>):Int=synchronized(lock){
        val editor=prefs.edit()
        var count=0
        for((key,record) in records){
            if(GameHistory.key(key.substringBefore(':'),key.substringAfter(':',""))!=key||record==GameHistory()||prefs.contains(key))continue
            editor.putString(key,record.encode());count++
        }
        editor.apply()
        count
    }
    fun setFavourite(key:String,favourite:Boolean)=synchronized(lock){
        require(GameHistory.key(key.substringBefore(':'),key.substringAfter(':',""))==key)
        put(key,get(key).copy(favourite=favourite))
    }
    fun addPlay(key:String,started:Long,deltaMillis:Long)=synchronized(lock){
        require(GameHistory.key(key.substringBefore(':'),key.substringAfter(':',""))==key)
        put(key,GameHistory.addPlay(get(key),started,deltaMillis))
    }
}

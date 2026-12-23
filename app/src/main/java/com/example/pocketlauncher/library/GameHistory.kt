package com.example.pocketlauncher.library

import java.util.Locale

/** Collection identity is independent of title, artwork, folder URI, and scraper matches. */
data class GameHistory(val favourite:Boolean=false,val lastPlayed:Long=0L,val playMillis:Long=0L){
    fun encode()="${if(favourite)1 else 0}|$lastPlayed|$playMillis"
    companion object{
        private val platforms=setOf("GB","GBC","GBA","NES","SNES","MD","SMS","GG","PS1","PSP","DC","N64","GC","PCE","NGPC","WS","NDS","SAT")
        private val shaPattern=Regex("[0-9a-f]{40}")
        fun decode(value:String):GameHistory?{
            val parts=value.split('|')
            if(parts.size!=3||parts[0] !in listOf("0","1"))return null
            val last=parts[1].toLongOrNull()?.takeIf{it>=0}?:return null
            val time=parts[2].toLongOrNull()?.takeIf{it>=0}?:return null
            return GameHistory(parts[0]=="1",last,time)
        }
        fun key(system:String,sha:String):String?{
            val platform=system.uppercase(Locale.ROOT)
            val hash=sha.lowercase(Locale.ROOT)
            return if(platform in platforms && hash.matches(shaPattern)) "$platform:$hash" else null
        }
        fun addPlay(previous:GameHistory,started:Long,deltaMillis:Long):GameHistory{
            val delta=deltaMillis.coerceIn(0L,Long.MAX_VALUE-previous.playMillis)
            return previous.copy(lastPlayed=maxOf(previous.lastPlayed,started.coerceAtLeast(0)),playMillis=previous.playMillis+delta)
        }
        fun label(millis:Long,played:Boolean=millis>0):String{
            val minutes=millis.coerceAtLeast(0)/60000
            return when{
                !played->"Not played"
                minutes==0L->"<1 min played"
                minutes<60->"$minutes min played"
                else->"${minutes/60}h ${minutes%60}m played"
            }
        }
    }
}

/** Monotonic real-time accounting. A pause or stall must never charge background time. */
class PlaytimeClock {
    private var previous:Long?=null
    private var nanos=0L
    fun frame(now:Long){
        previous?.let{last->
            val elapsed=now-last
            // Normal steps (even at low FPS) count; discard suspension or long stalled core work.
            if(elapsed in 0L..2_000_000_000L)nanos+=elapsed
        }
        previous=now
    }
    fun pause(){previous=null}
    fun pendingMillis()=nanos/1_000_000L
    fun committed(millis:Long){nanos-=millis.coerceIn(0L,pendingMillis())*1_000_000L}
}

package com.example.pocketlauncher.quick

import com.example.pocketlauncher.apps.AndroidApp
import com.example.pocketlauncher.apps.AppPreferences
import com.example.pocketlauncher.engine.CoreRegistry
import com.example.pocketlauncher.engine.CoreSpec
import com.example.pocketlauncher.engine.PspStateEnvelope
import com.example.pocketlauncher.library.GameHistory
import com.example.pocketlauncher.ui.home.SampleGame
import com.example.pocketlauncher.ui.home.SampleSystem
import java.io.File
import java.util.Locale

enum class QuickCategory(val title:String) {
    RECENT("Recently played"), SEARCH("Search")
}
enum class QuickSort(val title:String) {
    DEFAULT("Recommended"), AZ("A–Z"), RECENT("Recently played"), MOST_USED("Most played / opened")
}

/** Local-only launch history. Native app playtime is not available without usage access. */
data class NativeUsage(val lastOpened:Long=0L,val launches:Long=0L){
    fun record(now:Long)=NativeUsage(maxOf(lastOpened,now.coerceAtLeast(0)),if(launches==Long.MAX_VALUE)launches else launches+1)
    fun encode()="$lastOpened|$launches"
    companion object{
        fun decode(value:String):NativeUsage?{
            val split=value.split('|')
            if(split.size!=2)return null
            val time=split[0].toLongOrNull()?.takeIf{it>=0}?:return null
            val count=split[1].toLongOrNull()?.takeIf{it>=0}?:return null
            return NativeUsage(time,count)
        }
    }
}

/** Resume from a complete manual or dedicated automatic state in the installed core namespace. */
data class ResumeSlot(val slot:Int,val modifiedAt:Long)
object ResumeIndex {
    private val sha=Regex("[0-9a-f]{40}")
    const val MAX_STATE_BYTES=16L*1024*1024
    const val AUTO_SLOT=11
    fun validSlot(slot:Int)=slot in 1..AUTO_SLOT
    fun fileName(slot:Int):String{
        require(validSlot(slot))
        return if(slot==AUTO_SLOT)"resume.state" else "slot-$slot.state"
    }
    fun maxFileBytes(core:CoreSpec)=if(core==CoreSpec.PPSSPP)PspStateEnvelope.MAX_FILE_BYTES else if(core==CoreSpec.FLYCAST)64L*1024*1024 else if(core==CoreSpec.MUPEN64)32L*1024*1024 else MAX_STATE_BYTES
    fun key(core:CoreSpec,hash:String):String?{
        val normalized=hash.lowercase(Locale.ROOT)
        return if(normalized.matches(sha))"${core.stateNamespace}/$normalized" else null
    }
    fun scan(root:File):Map<String,ResumeSlot>{
        val result=mutableMapOf<String,ResumeSlot>()
        for(core in CoreSpec.entries){
            // N64 manual in-game states only until device-tested cold resume.
            if(core==CoreSpec.MUPEN64)continue
            val namespace=File(root,core.stateNamespace)
            for(dir in namespace.listFiles().orEmpty()){
                if(!dir.isDirectory||!dir.name.matches(sha))continue
                val candidates=(1..AUTO_SLOT).mapNotNull{slot->
                    val base=File(dir,fileName(slot))
                    val backup=File(dir,fileName(slot)+".bak")
                    // AtomicFile restores the backup in preference to an incomplete base.
                    val effective=if(backup.isFile)backup else base
                    if(effective.isFile&&effective.length() in 1..maxFileBytes(core)&&
                        (core!=CoreSpec.PPSSPP||PspStateEnvelope.validHeader(effective,dir.name)))
                        ResumeSlot(slot,effective.lastModified()) else null
                }
                candidates.maxWithOrNull(compareBy<ResumeSlot>{it.modifiedAt}.thenBy{it.slot})?.let{
                    result["${core.stateNamespace}/${dir.name}"]=it
                }
            }
        }
        return result
    }
}

sealed interface QuickEntry{
    val id:String
    val title:String
    val favourite:Boolean
    val lastUsed:Long
    data class Retro(val key:String,val system:SampleSystem,val game:SampleGame,val history:GameHistory,val resume:ResumeSlot?):QuickEntry{
        override val id="game:$key"
        override val title get()=game.title
        override val favourite get()=history.favourite
        override val lastUsed get()=history.lastPlayed
    }
    data class Native(val app:AndroidApp,val usage:NativeUsage,override val favourite:Boolean,val isGame:Boolean):QuickEntry{
        override val id="app:${app.id}"
        override val title get()=app.label
        override val lastUsed get()=usage.lastOpened
    }
}

sealed interface QuickAction{
    data object Refresh:QuickAction
    data object Search:QuickAction
    data class Play(val system:String,val sha:String,val resume:ResumeSlot?):QuickAction
}

object QuickLibrary{
    const val MAX_RECENT=5
    fun collect(systems:List<SampleSystem>,history:Map<String,GameHistory>,apps:List<AndroidApp>,
                preferences:AppPreferences,usage:Map<String,NativeUsage>,states:Map<String,ResumeSlot>):List<QuickEntry>{
        val entries=buildList<QuickEntry>{
            for(system in systems)for(game in system.games){
                val key=GameHistory.key(system.shortName,game.sha1)?:continue
                val stateKey=CoreRegistry.forSystem(system.shortName)?.let{ResumeIndex.key(it,game.sha1)}
                add(QuickEntry.Retro(key,system,game,history[key]?:GameHistory(),stateKey?.let{states[it]}))
            }
            for(app in apps)if(app.id !in preferences.hidden){
                add(QuickEntry.Native(app,usage[app.id]?:NativeUsage(),app.id in preferences.favourites,preferences.isGame(app)))
            }
        }
        return entries.distinctBy{it.id}
    }
    fun filter(entries:List<QuickEntry>,category:QuickCategory,query:String,sort:QuickSort):List<QuickEntry>{
        val words=query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter{it.isNotBlank()}
        val visible=entries.filter{entry->
            when(category){
                QuickCategory.RECENT->when(entry){
                    is QuickEntry.Retro->entry.lastUsed>0||entry.resume!=null
                    is QuickEntry.Native->entry.isGame&&entry.lastUsed>0
                }
                QuickCategory.SEARCH->{
                    val extra=when(entry){
                        is QuickEntry.Retro->entry.system.name+" "+entry.system.shortName+" "+entry.game.fileName
                        is QuickEntry.Native->entry.app.packageName+" "+if(entry.isGame)"Android game" else "Android app"
                    }
                    val text=(entry.title+" "+extra).lowercase(Locale.ROOT)
                    words.all{text.contains(it)}
                }
            }
        }
        val az=compareBy<QuickEntry>{it.title.lowercase(Locale.ROOT)}.thenBy{it.id}
        val recent=compareByDescending<QuickEntry>{maxOf(it.lastUsed,(it as? QuickEntry.Retro)?.resume?.modifiedAt?:0L)}.then(az)
        // Limit the collection by recency before any other ordering. SEARCH still spans everything.
        if(category==QuickCategory.RECENT)return visible.sortedWith(recent).take(MAX_RECENT)
        val order=when(sort){
            QuickSort.AZ->az
            QuickSort.RECENT->recent
            // Playtime and launch counts are different units: rank within each type, never compare them directly.
            QuickSort.MOST_USED->compareBy<QuickEntry>{if(it is QuickEntry.Retro)0 else 1}
                .thenByDescending{when(it){is QuickEntry.Retro->it.history.playMillis;is QuickEntry.Native->it.usage.launches}}
                .then(az)
            QuickSort.DEFAULT->when(category){
                QuickCategory.RECENT->recent
                QuickCategory.SEARCH->az
            }
        }
        return visible.sortedWith(order)
    }
    fun selected(entries:List<QuickEntry>,id:String?)=entries.firstOrNull{it.id==id}?:entries.firstOrNull()
    fun move(entries:List<QuickEntry>,id:String?,delta:Int):String?{
        if(entries.isEmpty())return null
        val index=entries.indexOfFirst{it.id==id}.coerceAtLeast(0)
        return entries[(index+delta).coerceIn(0,entries.lastIndex)].id
    }
}

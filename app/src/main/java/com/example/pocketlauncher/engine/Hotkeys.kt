package com.example.pocketlauncher.engine

/** Libretro pad bits, using physical D-pad only for hotkey directions. */
enum class HotkeyAction(val label:String){
    MENU("Quick access menu")
}
object Hotkeys {
    const val DEFAULT_MENU=12 // Start (8) + Select (4)
    const val DEFAULT_DELAY=250L
    val buttons=listOf("B","Y","Select","Start","D-pad Up","D-pad Down","D-pad Left","D-pad Right","A","X","L1","R1","L2","R2","L3","R3")
    val delays=listOf(250L,500L,750L,1000L,1500L,2000L)
    fun label(mask:Int)=if(mask==0)"Unassigned" else if(mask==DEFAULT_MENU)"Start + Select" else buttons.indices.filter{mask and (1 shl it)!=0}.sortedWith(compareBy{if(it in 4..7)0 else 1}).joinToString(" + "){buttons[it]}
    fun resolveShortcut(globalMask:Int?,globalDelay:Long?,systemMask:Int?,systemDelay:Long?):MenuShortcut {
        val mask=systemMask?.takeIf{valid(it)}?:globalMask?.takeIf{valid(it)}?:DEFAULT_MENU
        val delay=systemDelay?.takeIf{it in delays}?:globalDelay?.takeIf{it in delays}?:DEFAULT_DELAY
        return MenuShortcut(mask,delay)
    }
    fun default(action:HotkeyAction)=if(action==HotkeyAction.MENU)DEFAULT_MENU else 0
    fun valid(mask:Int)=mask in 0..65535 && Integer.bitCount(mask)<=3 &&
        mask and 0xC0!=0xC0 && mask and 0x30!=0x30
}
data class MenuShortcut(val mask:Int,val delay:Long)
data class HotkeyBinding(val action:HotkeyAction,val mask:Int)
data class HotkeyHit(val action:HotkeyAction,val device:Int,val mask:Int)

/** Monotonic time, exact physical chords, one device, one fire until all chord keys release. */
class HotkeyTracker {
    private val keys=mutableMapOf<Pair<Int,Int>,Int>()
    private val hats=mutableMapOf<Int,Int>()
    private var candidate:HotkeyHit?=null
    private var since=0L
    private var latched:HotkeyHit?=null
    fun key(device:Int,code:Int,bit:Int,down:Boolean){
        val id=device to code
        if(down&&bit!=0)keys[id]=bit else keys.remove(id)
    }
    fun hat(device:Int,mask:Int){if(mask==0)hats.remove(device) else hats[device]=mask}
    private fun physical():Map<Int,Int>{
        val result=hats.toMutableMap()
        keys.forEach{(key,bit)->result[key.first]=(result[key.first]?:0) or bit}
        return result
    }
    fun held()=keys.isNotEmpty()||hats.isNotEmpty()
    fun suppression():Int=latched?.mask?:0
    fun update(now:Long,bindings:List<HotkeyBinding>,delay:Long,enabled:Boolean=true):HotkeyHit?{
        val physical=physical()
        latched?.let{
            if(((physical[it.device]?:0) and it.mask)!=0)return null
            latched=null
        }
        if(!enabled){candidate=null;return null}
        val next=physical.entries.sortedBy{it.key}.firstNotNullOfOrNull{(device,mask)->
            bindings.firstOrNull{it.mask!=0&&it.mask==mask}?.let{HotkeyHit(it.action,device,mask)}
        }
        if(next==null){candidate=null;return null}
        if(candidate!=next){candidate=next;since=now;return null}
        if(now-since<delay)return null
        latched=next;candidate=null;return next
    }
    fun cancelCandidate(){candidate=null}
    fun clear(){keys.clear();hats.clear();candidate=null;latched=null}
}

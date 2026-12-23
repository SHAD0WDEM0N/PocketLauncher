package com.example.pocketlauncher.engine

/** Immutable physical-button to core-input map. Only gameplay uses it, never launcher or menu input. */
class SystemButtonMapping private constructor(private val targets:List<Int>){
    fun target(physical:Int):Int=targets[physical]
    fun apply(mask:Int):Int{
        var result=0
        for(i in targets.indices)if(mask and (1 shl i)!=0&&targets[i]>=0)result=result or (1 shl targets[i])
        if(result and 0xC0==0xC0)result=result and 0xC0.inv()
        if(result and 0x30==0x30)result=result and 0x30.inv()
        return result
    }
    /** One-to-one assignments: moving to an occupied target swaps the old bindings. */
    fun assign(physical:Int,target:Int):SystemButtonMapping{
        require(physical in 0..15&&target in -1..15)
        val next=targets.toMutableList()
        if(target>=0){
            val other=next.indexOf(target)
            if(other>=0&&other!=physical)next[other]=next[physical]
        }
        next[physical]=target
        return SystemButtonMapping(next.toList())
    }
    /** Preserve proportional Dreamcast triggers, including when their destinations are swapped. */
    fun triggerValues(left:Int,right:Int,suppressed:Int):IntArray{
        val result=IntArray(2)
        for(source in 12..13){
            val dest=target(source)
            if(dest in 12..13&&suppressed and (1 shl source)==0)
                result[dest-12]=(if(source==12)left else right).coerceIn(0,32767)
        }
        return result
    }
    fun encode()=targets.joinToString(",")
    companion object {
        val physicalOrder=listOf(8,0,9,1,4,5,6,7,10,11,12,13,3,2,14,15)
        private val names=listOf("B","Y","Select","Start","Up","Down","Left","Right","A","X","L1","R1","L2","R2","L3","R3")
        fun physicalLabel(id:Int)=names[id]
        fun availableTargets(system:String):List<Int>{
            val ids=when(system){
                "GB","GBC"->setOf(0,2,3,4,5,6,7,8)
                "GBA"->setOf(0,2,3,4,5,6,7,8,10,11)
                "NES","SNES","MD","PSP","PCE"->(0..11).toSet()
                "NDS"->(0..11).toSet()+NdsScreens.LAYOUT_TARGET+NdsScreens.SWAP_TARGET
                "NGPC"->setOf(0,3,4,5,6,7,8)
                // Select turns the screen; the shoulders and triggers are the second set of directions.
                "WS"->setOf(0,2,3,4,5,6,7,8,10,11,12,13)
                "SMS","GG"->setOf(0,2,3,4,5,6,7,8)
                "DC","N64"->(0..13).toSet()
                // Six face buttons (A B C, X Y Z) and two shoulders; there is no Select.
                "SAT"->setOf(0,1,3,4,5,6,7,8,9,10,11,12,13)
                // GameCube has no left shoulder or Select; L2/R2 are its analogue triggers.
                "GC"->setOf(0,1,3,4,5,6,7,8,9,11,12,13)
                else->(0..15).toSet()
            }
            return physicalOrder.filter{it in ids}
        }
        fun targetLabel(system:String,id:Int):String{
            if(id<0)return "Unassigned"
            if(id !in availableTargets(system))return names[id]+" (unused)"
            return when(system){
                // Flycast maps RetroPad B/Y to DC A/X and RetroPad A/X to DC B/Y.
                "DC"->when(id){0->"A";1->"X";8->"B";9->"Y";12->"L trigger";13->"R trigger";10->"C (extra)";11->"Z (extra)";2->"D (extra)";14,15->names[id]+" (unused)";else->names[id]}
                "N64"->when(id){0->"A";1->"B";8->"C-Down";9->"C-Up";10->"C-Left";11->"C-Right";12->"Z";13->"R";2->"L";else->names[id]}
                "GC"->when(id){11->"Z";12->"L trigger";13->"R trigger";else->names[id]}
                "PS1","PSP"->when(id){0->"Cross";1->"Square";8->"Circle";9->"Triangle";else->names[id]}
                "SMS","GG"->when(id){0->"Button 1";8->"Button 2";2->"Reset";else->names[id]}
                "SAT"->when(id){0->"A";8->"B";10->"C";1->"X";9->"Y";11->"Z";12->"L";13->"R";else->names[id]}
                "NDS"->when(id){NdsScreens.LAYOUT_TARGET->"Change layout";NdsScreens.SWAP_TARGET->"Swap screens";else->names[id]}
                "NES"->when(id){9->"Turbo A";1->"Turbo B";else->names[id]}
                "PCE"->when(id){8->"I";0->"II";1->"III";9->"IV";10->"V";11->"VI";3->"Run";else->names[id]}
                "NGPC"->when(id){0->"A";8->"B";3->"Option";else->names[id]}
                "WS"->when(id){8->"A";0->"B";2->"Rotate screen";10->"Y left";11->"Y right";12->"Y down";13->"Y up";else->names[id]}
                "MD"->when(id){0->"A";8->"B";1->"X";9->"Y";10->"Z";11->"C";2->"Mode";else->names[id]}
                else->names[id]
            }
        }
        fun defaultPreset(system:String)=if(system=="DC")3 else 0
        fun fromPreset(preset:Int)=SystemButtonMapping((0..15).map {
            Integer.numberOfTrailingZeros(ControllerProfile.remap(1 shl it,preset.coerceIn(0,3)))
        })
        fun default(system:String)=if(system=="N64")
            SystemButtonMapping(listOf(1,8,10,3,4,5,6,7,0,9,2,13,12,11,-1,-1))
            else if(system=="GC")
            SystemButtonMapping(listOf(0,1,-1,3,4,5,6,7,8,9,-1,11,12,13,-1,-1))
            else fromPreset(defaultPreset(system))
        fun decode(value:String?):SystemButtonMapping?{
            val parts=value?.split(',')?:return null
            if(parts.size!=16)return null
            val ids=parts.map{it.toIntOrNull()?:return null}
            if(ids.any{it !in -1..15}||ids.filter{it>=0}.distinct().size!=ids.count{it>=0})return null
            return SystemButtonMapping(ids)
        }
        fun load(system:String,stored:String?,legacyPreset:Int?)=
            decode(stored)?:if(system=="N64"||system=="GC")default(system) else fromPreset(legacyPreset?.takeIf{it in 0..3}?:defaultPreset(system))
        fun triggerMask(left:Int,right:Int)=
            (if(left>=16384)1 shl 12 else 0) or (if(right>=16384)1 shl 13 else 0)
    }
}

package com.example.pocketlauncher.engine

/** Each physical source owns its held bits; neutral motion cannot clear a held key. */
class GameplayInput {
    private val keys=mutableMapOf<Pair<Int,Int>,Int>()
    private val motion=mutableMapOf<Int,Int>()
    @Synchronized fun key(device:Int,code:Int,bit:Int,down:Boolean){
        val id=device to code
        if(down)keys[id]=bit else keys.remove(id)
    }
    @Synchronized fun axes(device:Int,hat:Int,stick:Int){
        val mask=if(hat!=0)hat else stick
        if(mask==0)motion.remove(device) else motion[device]=mask
    }
    @Synchronized fun mask():Int {
        var result=0
        keys.values.forEach{result=result or it};motion.values.forEach{result=result or it}
        // Opposite directions are neutral rather than unpredictable.
        if(result and 0xC0==0xC0)result=result and 0xC0.inv()
        if(result and 0x30==0x30)result=result and 0x30.inv()
        return result
    }
    @Synchronized fun clear(){keys.clear();motion.clear()}
}

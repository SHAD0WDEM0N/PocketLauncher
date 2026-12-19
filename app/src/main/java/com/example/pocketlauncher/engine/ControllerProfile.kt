package com.example.pocketlauncher.engine

/** Per-platform face button presets. Physical quick-menu chords remain unchanged. */
object ControllerProfile {
    val labels=listOf("Standard", "Swap A / B", "Swap X / Y", "Swap both pairs")
    fun remap(mask:Int,preset:Int):Int{
        var result=mask
        fun swap(a:Int,b:Int){
            val x=result and a
            val y=result and b
            result=result and (a or b).inv()
            if(x!=0)result=result or b
            if(y!=0)result=result or a
        }
        if(preset and 1 != 0)swap(1 shl 8,1)
        if(preset and 2 != 0)swap(1 shl 9,1 shl 1)
        return result
    }
}

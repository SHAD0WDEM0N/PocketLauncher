package com.example.pocketlauncher.engine

import java.util.Locale

object DisplayProfile {
    // Original aspect ratio; intentionally do not inherit legacy global stretch/filter values.
    const val DEFAULT_SCALE=1
    fun system(value:String?):String=when(value?.uppercase(Locale.ROOT)){
        "GB"->"GB";"GBC"->"GBC";"GBA"->"GBA";"NES"->"NES";"SNES"->"SNES";"MD"->"MD";"SMS"->"SMS";"GG"->"GG";"PS1"->"PS1";"PSP"->"PSP";"DC"->"DC";"N64"->"N64";"GC"->"GC";"PCE"->"PCE";"NGPC"->"NGPC";"WS"->"WS";"NDS"->"NDS";"SAT"->"SAT";else->"OTHER"
    }
    fun preferenceName(system:String?)="gameplay_display_platform_"+system(system).lowercase(Locale.ROOT)
}

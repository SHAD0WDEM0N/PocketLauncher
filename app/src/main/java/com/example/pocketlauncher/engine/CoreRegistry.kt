package com.example.pocketlauncher.engine

/** Explicit allowlist: a library selection is never an arbitrary native library path. */
enum class CoreSpec(val id:String,val stateNamespace:String,val fileBacked:Boolean){
    MGBA("mgba","mgba-26b7884",false),
    FCEUMM("fceumm","fceumm-fb919fb",true),
    SNES9X("snes9x","snes9x-af870e0",false);
}

object CoreRegistry {
    fun forSystem(system:String?):CoreSpec?=when(DisplayProfile.system(system)){
        "GB","GBC","GBA"->CoreSpec.MGBA
        "NES"->CoreSpec.FCEUMM
        "SNES"->CoreSpec.SNES9X
        else->null
    }
    val systems=listOf("GB","GBC","GBA","NES","SNES")
    val names=listOf("Game Boy","Game Boy Color","Game Boy Advance","NES","Super Nintendo")
}

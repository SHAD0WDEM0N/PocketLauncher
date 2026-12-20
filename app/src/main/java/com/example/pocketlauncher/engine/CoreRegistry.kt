package com.example.pocketlauncher.engine

/** Explicit allowlist: a library selection is never an arbitrary native library path. */
enum class CoreSpec(val id:String,val stateNamespace:String,val fileBacked:Boolean){
    MGBA("mgba","mgba-26b7884",false),
    FCEUMM("fceumm","fceumm-fb919fb",true),
    SNES9X("snes9x","snes9x-af870e0",false),
    GENESIS("genesis","genesis-51348f6",true),
    PCSX("pcsx","pcsx-e18c574",true),
    PPSSPP("ppsspp","ppsspp-e49c0bd",true);
}

object CoreRegistry {
    fun forSystem(system:String?):CoreSpec?=when(DisplayProfile.system(system)){
        "GB","GBC","GBA"->CoreSpec.MGBA
        "NES"->CoreSpec.FCEUMM
        "SNES"->CoreSpec.SNES9X
        "MD","SMS","GG"->CoreSpec.GENESIS
        "PS1"->CoreSpec.PCSX
        "PSP"->CoreSpec.PPSSPP
        else->null
    }
    /** Canonical file suffixes keep the full-path core in the correct console mode. */
    fun stagedExtension(system:String?,fileName:String?):String=when(DisplayProfile.system(system)){
        "NES"->"nes"
        "MD"->fileName.orEmpty().substringAfterLast('.',"").lowercase(java.util.Locale.ROOT)
            .takeIf{it in setOf("md","gen","bin","smd")} ?: "md"
        "SMS"->"sms"
        "GG"->"gg"
        else->throw IllegalArgumentException("Not a file-backed platform")
    }
    val systems=listOf("GB","GBC","GBA","NES","SNES","MD","SMS","GG","PS1","PSP")
    val names=listOf("Game Boy","Game Boy Color","Game Boy Advance","NES","Super Nintendo","Mega Drive","Master System","Game Gear","PlayStation","PlayStation Portable")
}

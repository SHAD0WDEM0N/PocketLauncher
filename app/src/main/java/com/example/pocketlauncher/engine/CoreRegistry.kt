package com.example.pocketlauncher.engine

/** Explicit allowlist: a library selection is never an arbitrary native library path. */
enum class CoreSpec(val id:String,val stateNamespace:String,val fileBacked:Boolean){
    MGBA("mgba","mgba-26b7884",false),
    FCEUMM("fceumm","fceumm-fb919fb",true),
    BSNES("bsnesmercury","bsnesmercury-79d7f9d-p1",false),
    BLASTEM("blastem","blastem-b910633",true),
    GEARSYSTEM("gearsystem","gearsystem-6827473",true),
    PCSX("pcsx","pcsx-e18c574",true),
    PPSSPP("ppsspp","ppsspp-e49c0bd",true),
    FLYCAST("flycast","flycast-ec8e714-dc1",true),
    MUPEN64("mupen64","mupen64-8623e49-gles3",false),
    DOLPHIN("dolphin","dolphin-e322f66-gc",true),
    BEETLE_PCE("beetlepce","beetlepce-2e08e70",true),
    BEETLE_NGP("beetlengp","beetlengp-a50d5ac",true),
    BEETLE_WSWAN("beetlewswan","beetlewswan-4b01295",false),
    MELONDS("melondsds","melondsds-f394adb",false),
    YABASANSHIRO("yabasanshiro","yabasanshiro-848ad36",false);
}

object CoreRegistry {
    fun forSystem(system:String?):CoreSpec?=when(DisplayProfile.system(system)){
        "GB","GBC","GBA"->CoreSpec.MGBA
        "NES"->CoreSpec.FCEUMM
        "SNES"->CoreSpec.BSNES
        "MD"->CoreSpec.BLASTEM
        "SMS","GG"->CoreSpec.GEARSYSTEM
        "PS1"->CoreSpec.PCSX
        "PSP"->CoreSpec.PPSSPP
        "DC"->CoreSpec.FLYCAST
        "N64"->CoreSpec.MUPEN64
        "GC"->CoreSpec.DOLPHIN
        "PCE"->CoreSpec.BEETLE_PCE
        "NGPC"->CoreSpec.BEETLE_NGP
        "WS"->CoreSpec.BEETLE_WSWAN
        "NDS"->CoreSpec.MELONDS
        "SAT"->CoreSpec.YABASANSHIRO
        else->null
    }
    /** Canonical file suffixes keep the full-path core in the correct console mode. */
    fun stagedExtension(system:String?,fileName:String?):String=when(DisplayProfile.system(system)){
        "NES"->"nes"
        "MD"->fileName.orEmpty().substringAfterLast('.',"").lowercase(java.util.Locale.ROOT)
            .takeIf{it in setOf("md","gen","bin","smd")} ?: "md"
        "SMS"->"sms"
        "GG"->"gg"
        "PCE"->"pce"
        "NGPC"->if(fileName.orEmpty().endsWith(".ngp",true))"ngp" else "ngc"
        else->throw IllegalArgumentException("Not a file-backed platform")
    }
    /** Replacement cores must not interpret or overwrite legacy battery/RTC bytes. */
    fun batteryNamespace(spec:CoreSpec):String?=when(spec){
        CoreSpec.BSNES,CoreSpec.BLASTEM,CoreSpec.GEARSYSTEM,CoreSpec.MUPEN64,
        CoreSpec.BEETLE_PCE,CoreSpec.BEETLE_NGP,CoreSpec.BEETLE_WSWAN,CoreSpec.MELONDS,CoreSpec.YABASANSHIRO->spec.stateNamespace
        else->null
    }
    val systems=listOf("GB","GBC","GBA","NES","SNES","MD","SMS","GG","PS1","PSP","DC","N64","GC","PCE","NGPC","WS","NDS","SAT")
    val names=listOf("Game Boy","Game Boy Color","Game Boy Advance","NES","Super Nintendo","Mega Drive","Master System","Game Gear","PlayStation","PlayStation Portable","Dreamcast","Nintendo 64","GameCube","PC Engine","Neo Geo Pocket","WonderSwan","Nintendo DS","Sega Saturn")
}

package com.example.pocketlauncher.library

/** Saturn discs share .cue and .chd with PlayStation, so the folder or the disc header decides. */
object SaturnFormats {
    private val folders=setOf("saturn","sat","sega saturn","sega - saturn","segasaturn")
    private const val MAGIC="SEGA SEGASATURN "
    fun inSaturnFolder(path:String)=path.substringBeforeLast('/',"").split('/').any {
        it.trim().lowercase(java.util.Locale.ROOT) in folders
    }
    /** The first bytes of a data track: a cooked sector starts with the ID, a raw one after its 16 byte header. */
    fun isHeader(bytes:ByteArray)=listOf(0,16).any{offset->
        bytes.size>=offset+MAGIC.length&&String(bytes,offset,MAGIC.length,Charsets.US_ASCII)==MAGIC
    }
}

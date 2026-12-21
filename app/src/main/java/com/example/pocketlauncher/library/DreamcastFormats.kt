package com.example.pocketlauncher.library

/** CHD is shared with PlayStation: only explicit Dreamcast folders classify CHD as Dreamcast. */
object DreamcastFormats {
    val extensions=setOf("gdi","cdi","raw")
    private val folders=setOf("dc","dreamcast","sega dreamcast","sega - dreamcast")
    fun inDreamcastFolder(path:String)=path.substringBeforeLast('/',"").split('/').any {
        it.trim().lowercase(java.util.Locale.ROOT) in folders
    }
    fun isEntry(forced:String?,path:String):Boolean {
        if(forced!=null&&forced!="DC")return false
        return when(DiscLayout.extension(path)) {
            "gdi","cdi"->true
            "chd"->forced=="DC"||inDreamcastFolder(path)
            else->false
        }
    }
}

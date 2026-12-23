package com.example.pocketlauncher.library

import java.text.Normalizer
import java.util.Locale

object ScraperMatching {
    fun clean(name:String):String {
        var text=name.replace(Regex("""(?i)\.(gb|gbc|gba|nes|sfc|smc|md|gen|bin|smd|sms|gg|cue|gdi|cdi|chd|pbp|m3u|iso|cso|z64|v64|n64|gcm|rvz|wia|ciso|pce|ngp|ngc|ws|wsc|nds)$"""),"")
            .replace(Regex("""\s*\([^()]*\)|\s*\[[^\[\]]*\]""")," ").replace('_',' ').trim()
        val article=Regex("""(?i)^(.+), (The|A|An)$""").matchEntire(text)
        if(article!=null)text=article.groupValues[2]+" "+article.groupValues[1]
        return text.replace(Regex("""\s+""")," ").trim()
    }
    fun normalized(name:String)=Normalizer.normalize(clean(name),Normalizer.Form.NFKD)
        .replace(Regex("""\p{M}"""),"").lowercase(Locale.ROOT).replace("&","and")
        .replace(Regex("""[^\p{L}\p{N}]"""),"")
    fun platform(system:String)=when(system){"GB"->4;"GBC"->41;"GBA"->5;"NES"->7;"SNES"->6;"MD"->18;"SMS"->35;"GG"->20;"PS1"->10;"PSP"->13;"DC"->16;"N64"->3;"GC"->2;"PCE"->34;"NGPC"->4923;"WS"->4926;"NDS"->8;"SAT"->17;else->0}
}

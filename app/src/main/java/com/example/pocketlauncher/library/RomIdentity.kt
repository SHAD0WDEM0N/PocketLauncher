package com.example.pocketlauncher.library

import java.util.Locale

data class RomHeader(val system: String, val title: String)
object RomIdentity {
    private fun u(bytes: ByteArray, i: Int) = bytes[i].toInt() and 255
    private fun title(bytes: ByteArray, start: Int, end: Int) =
        (start until end).map { u(bytes,it) }.takeWhile { it in 32..126 }.map { it.toChar() }.joinToString("").trim()

    fun read(name: String, bytes: ByteArray): RomHeader? {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if(extension !in setOf("gb","gbc","gba")) return null
        if(extension=="gba") {
            if(bytes.size<192 || u(bytes,0xb2)!=0x96 || u(bytes,4)!=0x24 || u(bytes,5)!=0xff || u(bytes,6)!=0xae || u(bytes,7)!=0x51) return null
            return RomHeader("GBA",title(bytes,0xa0,0xac))
        }
        if(bytes.size<0x150 || u(bytes,0x104)!=0xce || u(bytes,0x105)!=0xed || u(bytes,0x106)!=0x66 || u(bytes,0x107)!=0x66) return null
        val flag=u(bytes,0x143)
        val color=flag==0x80 || flag==0xc0
        if(extension=="gbc" && !color) return null
        return RomHeader(if(extension=="gbc" || flag==0xc0) "GBC" else "GB",title(bytes,0x134,if(color) 0x13f else 0x144))
    }
    fun displayName(name: String) = name.substringBeforeLast('.').replace(Regex("""\s+\([^()]*\)"""), "").trim().ifBlank { name }
}
data class DatRecord(val name:String="", val sha1:String="",val crc:String="",val region:String="",val language:String="",val extra:String="")
object LibretroDat {
    private val blocks=Regex("""(?ms)^game\s*\(\s*(.*?)^\)""")
    fun parse(source:String, field:String=""): List<DatRecord> {
        fun quoted(block:String,key:String)=Regex("""(?m)^\s*"""+Regex.escape(key)+"""\s+"([^"]*)"""").find(block)?.groupValues?.get(1).orEmpty()
        fun hash(block:String,key:String,len:Int)=Regex("""\b"""+key+"""\s+([A-Fa-f0-9]{"""+len+"""})\b""").find(block)?.groupValues?.get(1)?.uppercase(Locale.ROOT).orEmpty()
        return blocks.findAll(source).map { m ->
            val b=m.groupValues[1]
            DatRecord(quoted(b,"name"),hash(b,"sha1",40),hash(b,"crc",8),quoted(b,"region"),quoted(b,"language"),if(field.isEmpty()) "" else quoted(b,field))
        }.toList()
    }
}

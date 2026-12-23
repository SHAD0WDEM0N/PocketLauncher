package com.example.pocketlauncher.library

import java.util.Locale

data class RomHeader(val system: String, val title: String)
object RomIdentity {
    private fun u(bytes: ByteArray, i: Int) = bytes[i].toInt() and 255
    private fun title(bytes: ByteArray, start: Int, end: Int) =
        (start until end).map { u(bytes,it) }.takeWhile { it in 32..126 }.map { it.toChar() }.joinToString("").trim()

    private val segaExtensions=setOf("md","gen","bin","smd","sms","gg")
    private val handheldExtensions=setOf("pce","ngp","ngc","ws","wsc","nds")
    val extensions=setOf("gb","gbc","gba","nes","sfc","smc")+segaExtensions+handheldExtensions
    fun headerBytes(name:String):Int=when(name.substringAfterLast('.',"").lowercase(Locale.ROOT)){
        "sfc","smc"->0x10240
        in segaExtensions->0x8240
        "pce"->0x2000
        "nds"->0x200
        "ws","wsc"->0x10000
        else->0x150
    }
    fun maxBytes(system:String):Long=when(system){"MD","SMS","GG","WS"->16L*1024*1024;"PCE","NGPC"->8L*1024*1024;"NDS"->512L*1024*1024;else->64L*1024*1024}
    private fun has(bytes:ByteArray,offset:Int,magic:String)=offset>=0 &&
        offset+magic.length<=bytes.size && magic.indices.all{u(bytes,offset+it)==magic[it].code}

    private fun sega(extension:String,bytes:ByteArray):RomHeader? {
        // 8-bit handheld and console share formats, but the explicit extension selects hardware.
        if(extension=="sms"||extension=="gg")
            return if(bytes.size>=0x2000)RomHeader(if(extension=="sms")"SMS" else "GG","") else null
        if(bytes.size<0x200)return null
        // Cartridge-only phase. Do not import disc images or recognizable 32X ROMs.
        if(has(bytes,0,"SEGADISCSYSTEM")||has(bytes,0x100,"SEGA 32X"))return null
        if(has(bytes,0x100,"SEGA")){
            val headerTitle=title(bytes,0x150,0x180)
            return RomHeader("MD",headerTitle)
        }
        if(has(bytes,0x100,"ESAGM GE ARDVI E")||has(bytes,0x100,"ESAGG NESESI"))
            return RomHeader("MD","")
        // SMD contains a 512-byte copier header followed by interleaved 16 KiB blocks.
        if(bytes.size>=0x4200){
            fun decoded(index:Int)=u(bytes,512+(if(index%2==0)0x2000 else 0)+index/2)
            if("SEGA 32X".indices.all{decoded(0x100+it)=="SEGA 32X"[it].code})return null
            if("SEGA".indices.all{decoded(0x100+it)=="SEGA"[it].code})
                return RomHeader("MD","")
        }
        // Bare .bin files are ambiguous (BIOS, disc tracks etc.), not automatically Mega Drive ROMs.
        if(extension=="bin"||extension=="smd")return null
        // Explicit cartridge extension permits headerless homebrew; core performs final validation.
        return RomHeader("MD","")
    }
    /** Folder overrides are explicit; reinterpret only compatible cartridge suffixes, never optical descriptors. */
    fun manualFileName(name:String,system:String):String?{
        val ext=name.substringAfterLast('.',"").lowercase(Locale.ROOT)
        val target=when(system){
            "GB","GBC"->if(ext in setOf("gb","gbc","bin"))"gb" else null
            "GBA"->if(ext in setOf("gba","bin"))"gba" else null
            "NES"->if(ext in setOf("nes","bin"))"nes" else null
            "SNES"->if(ext in setOf("sfc","smc","bin"))"sfc" else null
            "MD"->if(ext in setOf("md","gen","smd","bin"))(if(ext=="bin")"md" else ext) else null
            "SMS"->if(ext in setOf("sms","gg","bin"))"sms" else null
            "GG"->if(ext in setOf("sms","gg","bin"))"gg" else null
            "PCE"->if(ext in setOf("pce","bin"))"pce" else null
            "NDS"->if(ext=="nds")ext else null
            "NGPC"->when(ext){"ngp","ngc"->ext;"bin"->"ngc";else->null}
            "WS"->when(ext){"ws","wsc"->ext;"bin"->"wsc";else->null}
            else->null
        }?:return null
        return name.substringBeforeLast('.')+"."+target
    }
    fun readManual(name:String,bytes:ByteArray,system:String):RomHeader?{
        val probe=manualFileName(name,system)?:return null
        val header=read(probe,bytes)?:return null
        return header.copy(system=system)
    }

    fun read(name: String, bytes: ByteArray): RomHeader? {
        val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if(extension !in extensions) return null
        if(extension in segaExtensions)return sega(extension,bytes)
        // HuCard and WonderSwan images carry no leading magic; the extension and size decide.
        if(extension=="nds"){
            if(bytes.size<0x200)return null
            // Retail cartridges carry the logo checksum; homebrew is accepted on a sane program offset.
            val logo=(bytes[0x15C].toInt() and 255)==0x56&&(bytes[0x15D].toInt() and 255)==0xCF
            val arm9=(0..3).sumOf{(bytes[0x20+it].toInt() and 255).toLong() shl (8*it)}
            if(!logo&&arm9 !in 0x200L..0x8000L)return null
            return RomHeader("NDS",title(bytes,0,12))
        }
        if(extension=="pce")return if(bytes.size>=0x2000)RomHeader("PCE","") else null
        if(extension=="ws"||extension=="wsc")return if(bytes.size>=0x10000)RomHeader("WS","") else null
        if(extension=="ngp"||extension=="ngc"){
            if(bytes.size<0x40||!(0..20).any{has(bytes,it,"SNK")})return null
            return RomHeader("NGPC",title(bytes,0x24,0x30))
        }
        if(extension=="nes"){
            if(bytes.size<16 || u(bytes,0)!=0x4e || u(bytes,1)!=0x45 || u(bytes,2)!=0x53 || u(bytes,3)!=0x1a)return null
            return RomHeader("NES","")
        }
        if(extension in setOf("sfc","smc")){
            // SNES ROMs have no single magic. Prefer plausible LoROM/HiROM headers;
            // allow headerless/homebrew images by extension + minimum size, with final core validation.
            if(bytes.size<0x8000)return null
            for(offset in listOf(0,512))for(base in listOf(0x7fc0,0xffc0)){
                val h=base+offset
                if(h+64<=bytes.size && u(bytes,h+0x15) in setOf(0x20,0x21,0x22,0x23,0x25,0x30,0x31,0x32,0x35) && u(bytes,h+0x3d)>=0x80){
                    val t=title(bytes,h,h+21)
                    if(t.isNotBlank())return RomHeader("SNES",t)
                }
            }
            return RomHeader("SNES","")
        }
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
data class DatRecord(val name:String="", val sha1:String="",val crc:String="",val region:String="",val language:String="",val extra:String="",val serial:String="")
object LibretroDat {
    private val shaPattern=Regex("""\bsha1\s+([A-Fa-f0-9]{40})\b""",RegexOption.IGNORE_CASE)
    private val crcPattern=Regex("""\bcrc\s+([A-Fa-f0-9]{8})\b""",RegexOption.IGNORE_CASE)
    private val serialPattern=Regex("""\bserial\s+"([^"]+)"""",RegexOption.IGNORE_CASE)
    private fun quoted(line:String)=line.substringAfter('"',"").substringBeforeLast('"',"")
    /** Single-pass line parsing: no regex over the entire multi-megabyte catalog. */
    fun parse(source:String,field:String=""):List<DatRecord>{
        val records=ArrayList<DatRecord>()
        var inGame=false
        var name="";var sha="";var crc="";var region="";var language="";var extra="";var serial=""
        for(raw in source.lineSequence()){
            val line=raw.trim()
            if(!inGame){
                if(line.startsWith("game")&&line.substringAfter("game").trim()=="("){
                    inGame=true;name="";sha="";crc="";region="";language="";extra="";serial=""
                }
                continue
            }
            if(line==")"){
                if(name.isNotBlank())records.add(DatRecord(name,sha,crc,region,language,extra,serial))
                inGame=false
                continue
            }
            val token=line.takeWhile{!it.isWhitespace()&&it!='('}
            when(token){
                "name"->name=quoted(line)
                "region"->region=quoted(line)
                "language"->language=quoted(line)
                "serial"->serial=quoted(line)
                else->if(field.isNotBlank()&&token==field)extra=quoted(line)
            }
            if(token=="rom"||token=="sha1"||token=="crc"){
                if(serial.isBlank()&&token=="rom")serial=serialPattern.find(line)?.groupValues?.get(1).orEmpty()
                if(sha.isBlank())sha=shaPattern.find(line)?.groupValues?.get(1)?.uppercase(Locale.ROOT).orEmpty()
                if(crc.isBlank())crc=crcPattern.find(line)?.groupValues?.get(1)?.uppercase(Locale.ROOT).orEmpty()
            }
        }
        return records
    }
}

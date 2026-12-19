package com.example.pocketlauncher.library

import java.io.IOException
import java.util.Locale

/** A validated launch plan. Source paths are library-relative; staged names are generated, never user paths. */
data class DiscSource(val path:String,val uri:String,val size:Long)
data class DiscMember(val source:DiscSource,val name:String,val text:String?=null)
data class DiscPlan(val entry:String,val members:List<DiscMember>)

object DiscLayout {
    val entryExtensions=setOf("cue","chd","pbp","m3u")
    val trackExtensions=setOf("bin","img")
    val extensions=entryExtensions+trackExtensions+setOf("sbi")
    const val MAX_MEMBERS=128
    const val MAX_DISCS=16
    const val MAX_DESCRIPTOR=128*1024
    const val MAX_BYTES=16L*1024*1024*1024
    fun extension(path:String)=path.substringAfterLast('.',"").lowercase(Locale.ROOT)
    private val fileLine=Regex("""^\s*FILE\s+(?:"([^"]+)"|(\S+))\s+BINARY\s*$""",RegexOption.IGNORE_CASE)
    private val filePrefix=Regex("""^\s*FILE\b.*""",RegexOption.IGNORE_CASE)
    private val trackLine=Regex("""^\s*TRACK\s+\d+\s+.+""",RegexOption.IGNORE_CASE)

    /** No absolute paths, parent traversal, URLs, or control characters in references. */
    fun resolve(parent:String,reference:String):String{
        val ref=reference.trim().replace('\\','/')
        if(ref.isBlank()||ref.startsWith('/')||ref.contains(':')||ref.any{it.code<32}||ref.split('/').any{it==".."||it.isBlank()})
            throw IOException("Unsafe disc reference: "+reference.take(80))
        return listOf(parent,ref.split('/').filter{it!="."}.joinToString("/")).filter{it.isNotEmpty()}.joinToString("/")
    }

    fun index(sources:List<DiscSource>)=sources.groupBy{it.path.lowercase(Locale.ROOT)}
    fun plan(entry:DiscSource,sources:List<DiscSource>,read:(DiscSource)->String):DiscPlan=plan(entry,index(sources),read)
    fun plan(entry:DiscSource,index:Map<String,List<DiscSource>>,read:(DiscSource)->String):DiscPlan{
        val members=linkedMapOf<String,DiscMember>()
        fun lookup(path:String):DiscSource=index[path.lowercase(Locale.ROOT)]?.singleOrNull()
            ?:throw IOException("Missing or ambiguous disc file: "+path.takeLast(100))
        fun put(source:DiscSource,name:String,text:String?=null){
            if(members.size>=MAX_MEMBERS && source.path !in members)throw IOException("Too many disc files")
            members[source.path]=DiscMember(source,name,text)
        }
        fun name(source:DiscSource)="f${members.size}.${extension(source.path)}"
        fun addTrack(source:DiscSource):String{
            members[source.path]?.let{return it.name}
            if(extension(source.path) !in trackExtensions)throw IOException("CUE requires BIN or IMG tracks")
            val dest=name(source);put(source,dest);return dest
        }
        fun sidecar(source:DiscSource,dest:String){
            val path=source.path.substringBeforeLast('.')+".sbi"
            val found=index[path.lowercase(Locale.ROOT)]?.singleOrNull()?:return
            if(found.path !in members)put(found,dest.substringBeforeLast('.')+".sbi")
        }
        fun addDisc(source:DiscSource):String{
            members[source.path]?.let{return it.name}
            val ext=extension(source.path)
            if(ext !in setOf("cue","chd","pbp"))throw IOException("Unsupported playlist disc: "+source.path.takeLast(100))
            val dest=name(source)
            put(source,dest)
            if(ext=="cue"){
                val parent=source.path.substringBeforeLast('/',"")
                var files=0;var tracks=0
                val normalized=read(source).removePrefix("\uFEFF").lineSequence().map{line->
                    val match=fileLine.matchEntire(line)
                    if(match!=null){
                        files++
                        val ref=match.groupValues[1].ifBlank{match.groupValues[2]}
                        val target=addTrack(lookup(resolve(parent,ref)))
                        "FILE \"$target\" BINARY"
                    }else{
                        if(filePrefix.matches(line))throw IOException("Only BINARY CUE files are supported")
                        if(trackLine.matches(line))tracks++
                        line
                    }
                }.joinToString("\n")
                if(files==0||tracks==0)throw IOException("CUE contains no tracks")
                put(source,dest,normalized+"\n")
            }
            sidecar(source,dest)
            return dest
        }
        val launch=if(extension(entry.path)=="m3u"){
            val dest=name(entry);put(entry,dest)
            val parent=entry.path.substringBeforeLast('/',"")
            val discs=read(entry).removePrefix("\uFEFF").lineSequence().map{it.trim()}.filter{it.isNotEmpty()&&!it.startsWith('#')}.toList()
            if(discs.isEmpty()||discs.size>MAX_DISCS)throw IOException("Playlist must contain 1–$MAX_DISCS discs")
            val names=discs.map{addDisc(lookup(resolve(parent,it)))}
            put(entry,dest,names.joinToString("\n",postfix="\n"));dest
        }else addDisc(entry)
        val result=DiscPlan(launch,members.values.toList())
        if(result.members.filter{it.text==null}.sumOf{it.source.size.coerceAtLeast(0)}>MAX_BYTES)throw IOException("Disc collection exceeds staging limit")
        return result
    }
}

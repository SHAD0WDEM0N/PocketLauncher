package com.example.pocketlauncher.library

import android.content.Context
import android.net.Uri
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Locale

/** File-backed disc copying: bounded, cancellable and never writes into the user's ROM tree. */
object DiscStorage {
    private val safeName=Regex("""f\d{1,3}\.(cue|m3u|bin|img|chd|pbp|sbi|gdi|cdi|raw)""")
    fun encode(plan:DiscPlan):JSONObject=JSONObject().put("entry",plan.entry).put("members",JSONArray().apply{
        plan.members.forEach{m->put(JSONObject().put("path",m.source.path).put("uri",m.source.uri).put("size",m.source.size)
            .put("name",m.name).apply{if(m.text!=null)put("text",m.text)})}
    })
    fun decode(json:JSONObject):DiscPlan{
        val a=json.getJSONArray("members")
        if(a.length() !in 1..DiscLayout.MAX_MEMBERS)throw IOException("Invalid disc plan")
        val plan=DiscPlan(json.getString("entry"),(0 until a.length()).map{i->
            val m=a.getJSONObject(i)
            DiscMember(DiscSource(m.getString("path"),m.getString("uri"),m.optLong("size",-1)),m.getString("name"),if(m.has("text"))m.getString("text") else null)
        })
        validate(plan);return plan
    }
    private fun validate(plan:DiscPlan){
        if(plan.members.size !in 1..DiscLayout.MAX_MEMBERS||
            plan.members.map{it.name}.distinct().size!=plan.members.size||
            plan.members.none{it.name==plan.entry}||
            plan.members.any{!safeName.matches(it.name)||Uri.parse(it.source.uri).scheme!="content"||
                (it.text?.length?:0)>DiscLayout.MAX_DESCRIPTOR*2})throw IOException("Invalid disc layout; rescan the library")
        if(plan.members.any{DiscLayout.extension(it.name)=="cdi"}){
            val member=plan.members.singleOrNull()?:throw IOException("CDI must be a single disc image")
            if(member.name!=plan.entry||member.name!="f0.cdi"||member.text!=null||
                DiscLayout.extension(member.source.path)!="cdi")throw IOException("Invalid CDI layout; rescan the library")
            CdiLayout.plan(member.source)
        }
    }
    fun descriptor(context:Context,source:DiscSource,limit:Int=DiscLayout.MAX_DESCRIPTOR):String{
        val input=context.contentResolver.openInputStream(Uri.parse(source.uri))?:throw IOException("Cannot open disc descriptor")
        return input.use{
            val out=ByteArrayOutputStream();val b=ByteArray(8192)
            while(true){val n=it.read(b);if(n<0)break;if(n==0)continue
                if(out.size()+n>limit)throw IOException("Disc descriptor too large")
                out.write(b,0,n)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }
    /** A regular seekable file lets us verify CDI without reading or copying the disc.
     * Streaming document providers defer this check until their compatibility copy is complete. */
    private fun inspectCdi(context:Context,source:DiscSource){
        val descriptor=context.contentResolver.openFileDescriptor(Uri.parse(source.uri),"r")
            ?:throw IOException("Cannot open CDI image")
        descriptor.use{fd->
            try{
                val stat=Os.fstat(fd.fileDescriptor)
                if(!OsConstants.S_ISREG(stat.st_mode))return
                val length=stat.st_size
                if(source.size>=0&&source.size!=length)throw IOException("CDI changed; rescan library")
                if(length<CdiLayout.FOOTER_BYTES||length>DiscLayout.MAX_BYTES)throw IOException("Invalid CDI size")
                val footer=ByteArray(CdiLayout.FOOTER_BYTES)
                var read=0
                while(read<footer.size){
                    val n=Os.pread(fd.fileDescriptor,footer,read,footer.size-read,length-footer.size+read)
                    if(n<=0)throw IOException("Truncated CDI footer")
                    read+=n
                }
                CdiLayout.validateFooter(footer,length)
            }catch(e:ErrnoException){
                if(e.errno!=OsConstants.ESPIPE)throw IOException("Cannot inspect CDI image",e)
            }
        }
    }
    private fun inspectCopiedCdi(file:File){
        RandomAccessFile(file,"r").use{input->
            val length=input.length()
            if(length<CdiLayout.FOOTER_BYTES)throw IOException("Invalid CDI size")
            val footer=ByteArray(CdiLayout.FOOTER_BYTES)
            input.seek(length-footer.size)
            input.readFully(footer)
            CdiLayout.validateFooter(footer,length)
        }
    }
    /** A sampled identity, not a Redump SHA1. Names, sizes, descriptors and initial data are included. */
    fun identity(context:Context,plan:DiscPlan,cancel:()->Unit):String{
        val digest=MessageDigest.getInstance("SHA-1")
        plan.members.forEach{member->
            cancel()
            digest.update((member.name+"\u0000"+member.source.path.substringAfterLast('/').lowercase(Locale.ROOT)+"\u0000"+member.source.size+"\u0000").toByteArray())
            if(member.text!=null)digest.update(member.text.toByteArray())
            else {
                if(DiscLayout.extension(member.name)=="cdi")inspectCdi(context,member.source)
                val input=context.contentResolver.openInputStream(Uri.parse(member.source.uri))?:throw IOException("Missing disc file")
                input.use{val b=ByteArray(65536);var n=0
                    while(n<b.size){cancel();val read=it.read(b,n,b.size-n);if(read<0)break;if(read==0)continue;n+=read}
                    if(n==0)throw IOException("Empty disc file")
                    val ext=DiscLayout.extension(member.name)
                    if(ext=="chd"&&(n<8||String(b,0,8,Charsets.US_ASCII)!="MComprHD"))throw IOException("Invalid CHD")
                    if(ext=="pbp"){
                        if(n<40||b[0]!=0.toByte()||String(b,1,3,Charsets.US_ASCII)!="PBP")throw IOException("Invalid PBP")
                        // PSP homebrew also uses PBP. Only accept a PS1 PSAR header.
                        var offset=0L
                        for(i in 0..3)offset=offset or ((b[36+i].toLong() and 255L) shl (8*i))
                        if(offset<40||offset>64L*1024*1024)throw IOException("Invalid PS1 PBP offset")
                        val signature=ByteArray(10)
                        val copied=if(offset<n)minOf(n-offset.toInt(),10) else 0
                        if(copied>0)b.copyInto(signature,0,offset.toInt(),offset.toInt()+copied)
                        var skip=(offset-n).coerceAtLeast(0)
                        while(skip>0){cancel();val count=it.skip(skip);if(count>0)skip-=count else if(it.read()<0)throw IOException("Truncated PBP") else skip--}
                        var read=copied
                        while(read<signature.size){val count=it.read(signature,read,signature.size-read);if(count<0)throw IOException("Truncated PBP");read+=count}
                        if(String(signature,Charsets.US_ASCII) !in setOf("PSISOIMG00","PSTITLEIMG"))throw IOException("Not a PlayStation PBP")
                    }
                    digest.update(b,0,n)
                }
            }
        }
        return digest.digest().joinToString(""){"%02X".format(Locale.ROOT,it.toInt() and 255)}
    }
    /** Stage only tiny validated descriptors. Content files remain on the selected storage volume. */
    fun direct(context:Context,plan:DiscPlan,root:File,session:DirectDiscSession,stopped:()->Boolean):File?{
        validate(plan)
        for(m in plan.members){
            if(stopped())throw IOException("Cancelled")
            val target=File(root,m.name)
            if(m.text!=null)target.writeText(m.text)
            else if(!session.add(context,Uri.parse(m.source.uri),target,m.source.size))return null
        }
        return File(root,plan.entry)
    }
    fun stage(context:Context,plan:DiscPlan,root:File,stopped:()->Boolean,progress:(String)->Unit):File{
        validate(plan)
        val needed=plan.members.filter{it.text==null}.sumOf{it.source.size.coerceAtLeast(0)}
        if(needed>DiscLayout.MAX_BYTES||needed>root.usableSpace)throw IOException("Insufficient internal storage to prepare this disc")
        var total=0L
        plan.members.forEachIndexed{i,m->
            if(stopped())throw IOException("Cancelled")
            val target=File(root,m.name)
            progress("Preparing disc ${i+1}/${plan.members.size}\n${m.source.path.substringAfterLast('/')}")
            if(m.text!=null)target.writeText(m.text)
            else{
                val source=context.contentResolver.openInputStream(Uri.parse(m.source.uri))?:throw IOException("Cannot open disc member")
                source.use{input->target.outputStream().use{output->
                    val buffer=ByteArray(256*1024);var copied=0L;var next=0L
                    while(true){
                        if(stopped())throw IOException("Cancelled")
                        val n=input.read(buffer);if(n<0)break;if(n==0)continue
                        copied+=n;total+=n
                        if(total>DiscLayout.MAX_BYTES)throw IOException("Disc staging size limit exceeded")
                        output.write(buffer,0,n)
                        if(copied>=next){progress("Preparing disc ${i+1}/${plan.members.size}\n${copied/1048576} MB copied");next=copied+16L*1024*1024}
                    }
                    if(copied==0L||(m.source.size>=0&&copied!=m.source.size))throw IOException("Disc changed; rescan the library")
                }}
                if(DiscLayout.extension(m.name)=="cdi")inspectCopiedCdi(target)
            }
        }
        return File(root,plan.entry)
    }
}

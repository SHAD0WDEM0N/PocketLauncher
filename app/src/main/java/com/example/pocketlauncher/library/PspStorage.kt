package com.example.pocketlauncher.library

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

object PspStorage {
    private fun read(channel:FileChannel,offset:Long,count:Int):ByteArray?{
        if(offset<0||count<=0)return null
        return try{
            val buffer=ByteBuffer.allocate(count)
            var pos=offset
            while(buffer.hasRemaining()){
                val n=channel.read(buffer,pos);if(n<=0)return null
                pos+=n
            }
            buffer.array()
        }catch(_:IOException){null}
    }
    data class Identification(val hash:String,val metadata:PspImage.Metadata)
    fun identify(context:Context,uri:Uri,extension:String):String?=inspect(context,uri,extension,false)?.hash
    fun inspect(context:Context,uri:Uri,extension:String,withMetadata:Boolean=true):Identification?{
        if(uri.scheme!="content"||extension !in PspImage.extensions)return null
        val descriptor=context.contentResolver.openFileDescriptor(uri,"r")?:return null
        android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use{input->
            val channel=input.channel
            val size=try{channel.size()}catch(_:IOException){return null}
            val reader={offset:Long,count:Int->read(channel,offset,count)}
            if(!PspImage.isPsp(extension,size,reader))return null
            return Identification(PspImage.identity(size,reader),if(withMetadata)PspImage.metadata(extension,size,reader) else PspImage.Metadata())
        }
    }
    fun stage(context:Context,uri:Uri,extension:String,expected:String,root:File,stopped:()->Boolean,progress:(String)->Unit):File{
        if(uri.scheme!="content"||extension !in PspImage.extensions||!expected.matches(Regex("[0-9a-fA-F]{40}")))throw IOException("Invalid PSP library entry")
        val target=File(root,"game.$extension")
        val source=context.contentResolver.openFileDescriptor(uri,"r")?:throw IOException("Cannot open PSP image")
        val size=source.statSize
        if(size>0&&(size>PspImage.MAX_BYTES||size>root.usableSpace)){source.close();throw IOException("Insufficient space to prepare PSP image")}
        android.os.ParcelFileDescriptor.AutoCloseInputStream(source).use{input->target.outputStream().use{output->
            val buffer=ByteArray(256*1024);var copied=0L;var next=0L
            while(true){
                if(stopped())throw IOException("Cancelled")
                val n=input.read(buffer);if(n<0)break;if(n==0)continue
                copied+=n
                if(copied>PspImage.MAX_BYTES)throw IOException("PSP image exceeds size limit")
                output.write(buffer,0,n)
                if(copied>=next){progress("Preparing PSP image\n${copied/1048576} MB copied");next=copied+16L*1024*1024}
            }
            if(copied==0L||(size>=0&&size!=copied))throw IOException("PSP image changed; rescan library")
        }}
        RandomAccessFile(target,"r").use{file->
            val reader={offset:Long,count:Int->read(file.channel,offset,count)}
            if(stopped())throw IOException("Cancelled")
            if(!PspImage.isPsp(extension,file.length(),reader)||!PspImage.identity(file.length(),reader).equals(expected,true))
                throw IOException("PSP image changed; rescan library")
        }
        return target
    }
}

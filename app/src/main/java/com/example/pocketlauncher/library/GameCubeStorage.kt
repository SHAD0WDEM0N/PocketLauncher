package com.example.pocketlauncher.library

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.IOException

object GameCubeStorage {
    data class Identification(val hash:String,val disc:GameCubeImage.Disc,val size:Long)
    fun inspect(context:Context,uri:Uri,extension:String):Identification?{
        if(uri.scheme!="content"||extension !in GameCubeImage.extensions)return null
        val descriptor=context.contentResolver.openFileDescriptor(uri,"r")?:return null
        val size=descriptor.statSize
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use{input->
            if(size<=0||size>GameCubeImage.MAX_BYTES)return null
            val header=ByteArray(minOf(size,GameCubeImage.HEADER_BYTES.toLong()).toInt())
            var read=0
            while(read<header.size){val n=input.read(header,read,header.size-read);if(n<0)return null;read+=n}
            val disc=GameCubeImage.parse(extension,header)?:return null
            return Identification(GameCubeImage.identity(size,header),disc,size)
        }
    }
    /** Compatibility copy for storage providers that cannot give a seekable file. */
    fun stage(context:Context,uri:Uri,extension:String,expected:String,root:File,stopped:()->Boolean,progress:(String)->Unit):File{
        val info=inspect(context,uri,extension)
        if(info==null||!info.hash.equals(expected,true))throw IOException("GameCube disc changed; rescan library")
        if(info.size>root.usableSpace)throw IOException("Insufficient space to prepare GameCube disc")
        val target=File(root,"game.$extension")
        val source=context.contentResolver.openInputStream(uri)?:throw IOException("Cannot open GameCube disc")
        source.use{input->target.outputStream().use{output->
            val buffer=ByteArray(256*1024);var copied=0L;var next=0L
            while(true){
                if(stopped())throw IOException("Cancelled")
                val n=input.read(buffer);if(n<0)break;if(n==0)continue
                copied+=n
                if(copied>info.size)throw IOException("GameCube disc changed; rescan library")
                output.write(buffer,0,n)
                if(copied>=next){progress("Preparing GameCube disc\n${copied/1048576} MB copied");next=copied+64L*1024*1024}
            }
            if(copied!=info.size)throw IOException("GameCube disc changed; rescan library")
        }}
        return target
    }
}

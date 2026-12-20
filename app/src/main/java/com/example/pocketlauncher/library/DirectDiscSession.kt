package com.example.pocketlauncher.library

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import java.io.Closeable
import java.io.File
import java.io.IOException

/** File descriptors, not ROM copies. The native VFS keeps one independent cursor per open. */
class DirectDiscSession : Closeable {
    private val descriptors=linkedMapOf<String,ParcelFileDescriptor>()
    fun add(context:Context,uri:Uri,alias:File,expectedSize:Long=-1):Boolean {
        if(uri.scheme!="content")throw IOException("Invalid disc URI; rescan library")
        val fd=context.contentResolver.openFileDescriptor(uri,"r")?:throw IOException("Disc unavailable; rescan library")
        var owned=false
        try{
            val stat=try{Os.fstat(fd.fileDescriptor)}catch(_:android.system.ErrnoException){return false}
            if(!OsConstants.S_ISREG(stat.st_mode)||stat.st_size<=0)return false
            if(expectedSize>=0&&stat.st_size!=expectedSize)throw IOException("Disc changed; rescan library")
            try{Os.lseek(fd.fileDescriptor,0,OsConstants.SEEK_SET)}catch(_:android.system.ErrnoException){return false}
            if(!alias.createNewFile())throw IOException("Cannot create disc alias")
            descriptors[alias.absolutePath]=fd
            owned=true
            return true
        }finally{if(!owned)fd.close()}
    }
    val paths get()=descriptors.keys.toTypedArray()
    val fds get()=descriptors.values.map{it.fd}.toIntArray()
    override fun close(){
        descriptors.values.forEach{runCatching{it.close()}}
        descriptors.clear()
    }
}

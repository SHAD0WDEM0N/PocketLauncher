package com.example.pocketlauncher.engine

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/**
 * Private format for states produced by the pinned PSP core on this installation.
 * Reject wrong content, truncated files, unexpected lengths and corruption before
 * passing a payload to PPSSPP's pointer-based deserializer. Not a portable format.
 */
object PspStateEnvelope {
    private val magic="PLPSPST1".toByteArray(Charsets.US_ASCII)
    const val MAX_PAYLOAD_BYTES=128*1024*1024
    const val HEADER_BYTES=8+40+4+32
    const val MAX_FILE_BYTES=128L*1024*1024+HEADER_BYTES
    private val hashPattern=Regex("[0-9a-f]{40}")
    private data class Header(val size:Int,val digest:ByteArray)
    private fun header(input:DataInputStream,hash:String,length:Long):Header {
        if(!hashPattern.matches(hash)||length !in (HEADER_BYTES+1).toLong()..MAX_FILE_BYTES)
            throw IOException("Invalid PSP state size or identity")
        val actualMagic=ByteArray(magic.size).also{input.readFully(it)}
        if(!actualMagic.contentEquals(magic))throw IOException("Unsupported PSP state format")
        val actualHash=ByteArray(40).also{input.readFully(it)}.toString(Charsets.US_ASCII)
        if(actualHash!=hash)throw IOException("State belongs to a different game")
        val size=input.readInt()
        if(size !in 1..MAX_PAYLOAD_BYTES||length!=HEADER_BYTES.toLong()+size)
            throw IOException("Truncated or invalid PSP state")
        return Header(size,ByteArray(32).also{input.readFully(it)})
    }
    fun write(output:OutputStream,hash:String,payload:ByteArray){
        if(!hashPattern.matches(hash)||payload.size !in 1..MAX_PAYLOAD_BYTES)throw IOException("Invalid PSP state")
        val stream=DataOutputStream(output)
        stream.write(magic);stream.write(hash.toByteArray(Charsets.US_ASCII))
        stream.writeInt(payload.size)
        stream.write(MessageDigest.getInstance("SHA-256").digest(payload))
        stream.write(payload);stream.flush()
    }
    fun read(input:InputStream,hash:String,length:Long):ByteArray {
        val stream=DataInputStream(input)
        val h=header(stream,hash,length)
        val bytes=ByteArray(h.size)
        stream.readFully(bytes)
        if(stream.read()!=-1||!MessageDigest.isEqual(h.digest,MessageDigest.getInstance("SHA-256").digest(bytes)))
            throw IOException("PSP state checksum failed")
        return bytes
    }
    // Fast index scan: check the header and exact on-disk size; full checksum on load.
    fun validHeader(file:File,hash:String):Boolean=try{
        file.inputStream().use{header(DataInputStream(it),hash,file.length())}
        true
    }catch(_:IOException){false}
}

package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.engine.CoreSpec
import com.example.pocketlauncher.engine.PspStateEnvelope
import com.example.pocketlauncher.quick.ResumeIndex
import com.example.pocketlauncher.quick.ResumeSlot
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files

class PspStateEnvelopeTest {
    private val hash="a".repeat(40)
    private fun encode(bytes:ByteArray)=ByteArrayOutputStream().also{PspStateEnvelope.write(it,hash,bytes)}.toByteArray()
    private fun rejected(bytes:ByteArray,expected:String=hash){
        try{
            PspStateEnvelope.read(ByteArrayInputStream(bytes),expected,bytes.size.toLong())
            fail("Invalid state accepted")
        }catch(_:IOException){}
    }
    @Test fun roundTripAndCorruption(){
        val payload=ByteArray(1024){(it%251).toByte()}
        val encoded=encode(payload)
        assertEquals(PspStateEnvelope.HEADER_BYTES+payload.size,encoded.size)
        assertArrayEquals(payload,PspStateEnvelope.read(ByteArrayInputStream(encoded),hash,encoded.size.toLong()))
        rejected(encoded,"b".repeat(40))
        rejected(encoded.copyOf(encoded.size-1))
        rejected(encoded+byteArrayOf(0))
        rejected(encoded.copyOf().apply{this[lastIndex]=99.toByte()})
        rejected(byteArrayOf(1,2,3))
    }
    @Test fun largerPspStatesDoNotIncreaseOtherLimits(){
        assertEquals(16L*1024*1024,ResumeIndex.maxFileBytes(CoreSpec.MGBA))
        assertEquals(128L*1024*1024+PspStateEnvelope.HEADER_BYTES,ResumeIndex.maxFileBytes(CoreSpec.PPSSPP))
    }
    @Test fun indexRequiresPspEnvelopeAndSupportsDedicatedAutoSlot(){
        val root=Files.createTempDirectory("pocket-psp-state").toFile()
        try{
            val key=ResumeIndex.key(CoreSpec.PPSSPP,hash)!!
            val dir=File(root,key).apply{mkdirs()}
            val manual=File(dir,ResumeIndex.fileName(1)).apply{writeBytes(encode(byteArrayOf(1)));setLastModified(1000)}
            val auto=File(dir,ResumeIndex.fileName(ResumeIndex.AUTO_SLOT)).apply{writeBytes(encode(byteArrayOf(2)));setLastModified(2000)}
            File(dir,ResumeIndex.fileName(9)).apply{writeBytes(byteArrayOf(9));setLastModified(3000)}
            assertEquals(ResumeSlot(ResumeIndex.AUTO_SLOT,auto.lastModified()),ResumeIndex.scan(root)[key])
            auto.delete()
            assertEquals(ResumeSlot(1,manual.lastModified()),ResumeIndex.scan(root)[key])
        }finally{root.deleteRecursively()}
    }
}

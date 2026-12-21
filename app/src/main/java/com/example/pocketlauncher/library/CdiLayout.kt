package com.example.pocketlauncher.library

import java.io.IOException

/** DiscJuggler CDI uses a single image; the last 8 bytes locate its session table.
 * Inspect only the container footer, not every track. Flycast validates the actual session data. */
object CdiLayout {
    const val FOOTER_BYTES=8
    private const val MIN_BYTES=10L // session count plus footer

    fun plan(source:DiscSource):DiscPlan{
        if(DiscLayout.extension(source.path)!="cdi")throw IOException("Expected Dreamcast CDI image")
        if(source.size>=0&&(source.size<MIN_BYTES||source.size>DiscLayout.MAX_BYTES))throw IOException("Invalid CDI size")
        return DiscPlan("f0.cdi",listOf(DiscMember(source,"f0.cdi")))
    }

    fun validateFooter(footer:ByteArray,length:Long){
        if(length<MIN_BYTES||length>DiscLayout.MAX_BYTES||footer.size!=FOOTER_BYTES)throw IOException("Invalid CDI size")
        fun littleEndian(offset:Int):Long{
            var value=0L
            for(i in 0..3)value=value or ((footer[offset+i].toLong() and 255L) shl (8*i))
            return value
        }
        val version=littleEndian(0)
        val offset=littleEndian(4)
        if(version !in setOf(0x80000004L,0x80000005L,0x80000006L)||offset==0L)throw IOException("Invalid DiscJuggler CDI footer")
        // CDI v2/v3 store an absolute offset; v3.5 stores a distance from EOF.
        val header=if(version==0x80000006L)length-offset else offset
        if(header<0||header>length-MIN_BYTES)throw IOException("CDI session table outside image")
    }
}

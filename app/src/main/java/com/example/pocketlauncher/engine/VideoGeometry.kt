package com.example.pocketlauncher.engine

import kotlin.math.floor

data class VideoSize(val width:Float,val height:Float)
object VideoGeometry {
    /** Shared destination geometry for both renderers. */
    fun size(screenW:Int,screenH:Int,frameW:Int,frameH:Int,mode:Int,aspect:Float=0f):VideoSize {
        require(screenW>0&&screenH>0&&frameW>0&&frameH>0)
        // Stretch is the actual drawable, independent of the game's aspect or device shape.
        if(mode==0)return VideoSize(screenW.toFloat(),screenH.toFloat())
        // Console cores can report non-square pixels; integer mode intentionally uses raw pixels.
        val logicalW=if(mode!=3&&aspect.isFinite()&&aspect in .25f..4f)frameH*aspect else frameW.toFloat()
        val sx=screenW.toFloat()/logicalW;val sy=screenH.toFloat()/frameH
        val fit=minOf(sx,sy)
        val scale=when(mode){2->maxOf(sx,sy);3->floor(fit).takeIf{it>=1f}?:fit;else->fit}
        return VideoSize(logicalW*scale,frameH*scale)
    }
    // RGBA byte order in a native-order little-endian IntBuffer (ARM64).
    fun rgbaWord(argb:Int):Int=(argb and 0xFF00FF00.toInt()) or ((argb and 0x00FF0000) ushr 16) or ((argb and 0xFF) shl 16)
    fun validFrame(frame:IntArray):Boolean{
        if(frame.size<3)return false
        val w=frame[0];val h=frame[1]
        return w in 1..1024&&h in 1..1024&&frame.size==w*h+2
    }
}
data class VideoOptions(val scale:Int=DisplayProfile.DEFAULT_SCALE,val effect:Int=0,val smooth:Boolean=false,val intensity:Int=100,val aspect:Float=0f)
object VideoEffects {
    // The first four IDs retain the previous saved preferences.
    val labels=listOf("None","LCD grid","Scanlines","DMG green","GBA LCD colour","RGB subpixels","CRT curvature")
}

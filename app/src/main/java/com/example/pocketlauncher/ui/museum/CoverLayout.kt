package com.example.pocketlauncher.ui.museum

import kotlin.math.max

data class CoverPlacement(val left:Float,val top:Float,val right:Float,val bottom:Float)
object CoverLayout {
    const val WIDTH = 470
    const val HEIGHT = 560
    const val BANNER = 40
    /** Uniform scale, centred, clipped by the caller to the printable area. */
    fun fill(sourceWidth:Int,sourceHeight:Int,width:Float,height:Float,top:Float=0f):CoverPlacement {
        require(sourceWidth>0 && sourceHeight>0 && width>0f && height>0f)
        val scale=max(width/sourceWidth,height/sourceHeight)
        val w=sourceWidth*scale
        val h=sourceHeight*scale
        val x=(width-w)/2f
        val y=top+(height-h)/2f
        return CoverPlacement(x,y,x+w,y+h)
    }
}

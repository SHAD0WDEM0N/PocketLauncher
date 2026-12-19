package com.example.pocketlauncher.engine

import com.example.pocketlauncher.input.PocketButton

object RetroInput {
    // Libretro's numbering is B,Y,SELECT,START,UP,DOWN,LEFT,RIGHT,A,X,L,R.
    fun bit(button:PocketButton):Int=when(button){
        PocketButton.B->1 shl 0;PocketButton.Y->1 shl 1;PocketButton.SELECT->1 shl 2
        PocketButton.START->1 shl 3;PocketButton.UP->1 shl 4;PocketButton.DOWN->1 shl 5
        PocketButton.LEFT->1 shl 6;PocketButton.RIGHT->1 shl 7;PocketButton.A->1 shl 8
        PocketButton.X->1 shl 9;PocketButton.L1->1 shl 10;PocketButton.R1->1 shl 11
        PocketButton.L2->1 shl 12;PocketButton.R2->1 shl 13;PocketButton.MENU->0
    }
    fun analog(value:Float):Int=if(!value.isFinite()||kotlin.math.abs(value)<.15f)0
        else (value.coerceIn(-1f,1f)*32767f).toInt()
    fun axes(x:Float,y:Float):Int =
        (if(x<-.55f)bit(PocketButton.LEFT) else if(x>.55f)bit(PocketButton.RIGHT) else 0) or
        (if(y<-.55f)bit(PocketButton.UP) else if(y>.55f)bit(PocketButton.DOWN) else 0)
}

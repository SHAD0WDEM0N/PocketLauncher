package com.example.pocketlauncher.ui.museum

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class InspectionPose(val yaw:Float,val pitch:Float,val sway:Float,val bob:Float)

/** One continuous cycle; always front-facing, with movement relative to canvas size. */
object InspectionMotion {
    const val CYCLE_MS=5600
    fun pose(phase:Float):InspectionPose {
        val angle=(phase*2.0*PI).toFloat()
        val side=sin(angle)
        val rise=cos(angle)
        return InspectionPose(yaw=12f*side,pitch=5f+2f*rise,sway=.012f*side,bob=.012f*rise)
    }
}

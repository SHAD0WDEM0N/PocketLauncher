package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.ui.museum.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class InspectionMotionTest {
    @Test fun motionIsGentleAndAlwaysShowsTheFront(){
        val front=Vec3(0f,0f,1f)
        for(i in 0..1000){
            val pose=InspectionMotion.pose(i/1000f)
            assertTrue(abs(pose.yaw)<=12.001f)
            assertTrue(pose.pitch in 2.999f..7.001f)
            assertTrue(abs(pose.sway)<=.01201f)
            assertTrue(abs(pose.bob)<=.01201f)
            assertTrue(front.rotated(pose.yaw,pose.pitch).z>.96f)
        }
        assertTrue(InspectionMotion.pose(.25f).yaw>0f)
        assertTrue(InspectionMotion.pose(.75f).yaw<0f)
        assertTrue(InspectionMotion.pose(.0f).bob>0f)
        assertTrue(InspectionMotion.pose(.5f).bob<0f)
    }
    @Test fun continuousLoopWithoutJump(){
        val start=InspectionMotion.pose(0f)
        val end=InspectionMotion.pose(1f)
        assertEquals(start.yaw,end.yaw,.0001f)
        assertEquals(start.pitch,end.pitch,.0001f)
        assertEquals(start.sway,end.sway,.0001f)
        assertEquals(start.bob,end.bob,.0001f)
    }
}

package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.engine.ControllerProfile
import com.example.pocketlauncher.engine.DisplayProfile
import com.example.pocketlauncher.engine.SystemButtonMapping
import org.junit.Assert.*
import org.junit.Test

class SystemButtonMappingTest {
    @Test fun n64DefaultsMatchPrintedLabelsAndExposeAllCButtons(){
        val map=SystemButtonMapping.load("N64",null,null)
        assertEquals("A",SystemButtonMapping.targetLabel("N64",map.target(8)))
        assertEquals("B",SystemButtonMapping.targetLabel("N64",map.target(0)))
        assertEquals("Z",SystemButtonMapping.targetLabel("N64",map.target(12)))
        val labels=(0..15).map{SystemButtonMapping.targetLabel("N64",map.target(it))}
        assertTrue(labels.containsAll(listOf("C-Up","C-Down","C-Left","C-Right","L","R")))
        assertEquals(map.encode(),SystemButtonMapping.load("N64",map.encode(),null).encode())
        assertEquals(1 shl 0,map.apply(1 shl 8))
        assertEquals(1 shl 1,map.apply(1 shl 0))
    }

    @Test fun dreamcastDefaultsMatchPrintedLabels(){
        val dc=SystemButtonMapping.load("DC",null,null)
        for(id in listOf(8,0,9,1))
            assertEquals(SystemButtonMapping.physicalLabel(id),SystemButtonMapping.targetLabel("DC",dc.target(id)))
        assertEquals(1,dc.apply(1 shl 8))
        assertEquals(1 shl 8,dc.apply(1))
        assertEquals(1 shl 3,dc.apply(1 shl 3))
    }
    @Test fun legacyPresetsRemainIdenticalForEverySingleButton(){
        for(preset in 0..3)for(id in 0..15){
            val map=SystemButtonMapping.load("DC",null,preset)
            assertEquals(ControllerProfile.remap(1 shl id,preset),map.apply(1 shl id))
        }
    }
    @Test fun changingOccupiedDestinationSwapsBothBindingsAndPersists(){
        val original=SystemButtonMapping.load("GBA",null,null)
        val remapped=original.assign(8,0)
        assertEquals(0,remapped.target(8))
        assertEquals(8,remapped.target(0))
        assertEquals(8,original.target(8))
        assertEquals(remapped.encode(),SystemButtonMapping.load("GBA",remapped.encode(),null).encode())
        assertNotEquals(remapped.encode(),SystemButtonMapping.load("SNES",null,null).encode())
        assertNotEquals(DisplayProfile.preferenceName("GBA"),DisplayProfile.preferenceName("SNES"))
        assertEquals(0,remapped.assign(8,-1).apply(1 shl 8))
    }
    @Test fun invalidSavedMapsFallBackAndOpposingRemappedDirectionsNeutralize(){
        assertNull(SystemButtonMapping.decode("1,2"))
        assertNull(SystemButtonMapping.decode(List(16){"0"}.joinToString(",")))
        assertNull(SystemButtonMapping.decode((0..14).joinToString(",")+",99"))
        val map=SystemButtonMapping.fromPreset(0).assign(8,6).assign(0,7)
        assertEquals(0,map.apply((1 shl 8) or 1))
        assertEquals(SystemButtonMapping.fromPreset(0).encode(),SystemButtonMapping.load("PS1","bad",0).encode())
    }
    @Test fun dreamcastAnalogueTriggersFollowPhysicalAssignments(){
        val map=SystemButtonMapping.fromPreset(3).assign(12,13)
        assertArrayEquals(intArrayOf(7000,21000),map.triggerValues(21000,7000,0))
        assertArrayEquals(intArrayOf(7000,0),map.triggerValues(21000,7000,1 shl 12))
        assertArrayEquals(intArrayOf(0,7000),SystemButtonMapping.fromPreset(3).assign(12,0).triggerValues(21000,7000,0))
        assertEquals(1 shl 12,SystemButtonMapping.triggerMask(21000,1000))
    }
    @Test fun gameCubeDefaultsToRightShoulderZAndAnalogueTriggers(){
        val map=SystemButtonMapping.load("GC",null,null)
        assertEquals("Z",SystemButtonMapping.targetLabel("GC",map.target(11)))
        assertEquals("L trigger",SystemButtonMapping.targetLabel("GC",map.target(12)))
        assertEquals("R trigger",SystemButtonMapping.targetLabel("GC",map.target(13)))
        assertEquals(map.encode(),SystemButtonMapping.load("GC",map.encode(),null).encode())
    }
}

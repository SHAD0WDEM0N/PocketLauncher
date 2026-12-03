package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.engine.DisplayProfile
import org.junit.Assert.*
import org.junit.Test
class DisplayProfileTest {
    @Test fun independentPlatforms(){
        val systems=listOf("GB","GBC","GBA")
        assertEquals(3,systems.map{DisplayProfile.preferenceName(it)}.toSet().size)
        assertEquals(DisplayProfile.preferenceName("GBA"),DisplayProfile.preferenceName("gba"))
        assertEquals(1,DisplayProfile.DEFAULT_SCALE)
        assertEquals("OTHER",DisplayProfile.system(null))
    }
}

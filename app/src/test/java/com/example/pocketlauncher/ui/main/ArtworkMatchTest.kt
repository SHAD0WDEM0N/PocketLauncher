package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.library.ArtworkMatch
import com.example.pocketlauncher.ui.museum.MuseumMeshes
import org.junit.Assert.*
import org.junit.Test
class ArtworkMatchTest{
    @Test fun exactAndRegional(){
        val names=listOf("Example (USA).png","Example (Japan).png","Example 2 (USA).png")
        assertEquals(names[0],ArtworkMatch.choose(names,"Example (USA).gba","","Example","USA"))
        assertEquals(names[1],ArtworkMatch.choose(names,"Example.gba","","Example","Japan"))
        assertNull(ArtworkMatch.choose(names,"Example.gba","","Example",""))
        assertNull(ArtworkMatch.choose(names,"Unrelated.gba","","Unrelated",""))
    }
    @Test fun adaptiveShape(){
        assertEquals(1f,MuseumMeshes.collectorCase(1f).width,.001f)
        assertEquals(1.4f,MuseumMeshes.collectorCase(1.4f).width,.001f)
    }
}
